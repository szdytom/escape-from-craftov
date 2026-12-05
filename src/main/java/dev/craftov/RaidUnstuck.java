package dev.craftov;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

record RaidUnstuck() implements CustomPacketPayload {
    static final Type<RaidUnstuck> TYPE = new Type<>(Craftov.id("unstuck"));
    static final RaidUnstuck REQUEST = new RaidUnstuck();
    private static final StreamCodec<RegistryFriendlyByteBuf, RaidUnstuck> CODEC = StreamCodec.unit(REQUEST);
    private static final String READY_AT = "craftov_unstuck_ready_at";
    private static final long COOLDOWN_MILLIS = 30_000;
    private static final int RANGE = 8;

    static void register(RegisterPayloadHandlersEvent event, RaidServer game) {
        event.registrar("1").optional().playToServer(TYPE, CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player) game.unstuck(player);
        });
    }

    @Override
    public Type<RaidUnstuck> type() {
        return TYPE;
    }

    static void teleport(ServerPlayer player, Predicate<BlockPos> insideRaid) {
        var data = player.getPersistentData();
        var persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        long now = System.currentTimeMillis();
        long remaining = persisted.getLong(READY_AT) - now;
        if (remaining > 0) {
            player.displayClientMessage(Component.translatable("message.craftov.unstuck_cooldown",
                    Math.ceilDiv(remaining, 1_000)), true);
            return;
        }
        persisted.putLong(READY_AT, now + COOLDOWN_MILLIS);
        data.put(Player.PERSISTED_NBT_TAG, persisted);

        var target = findLanding(player, insideRaid);
        if (target == null) {
            player.displayClientMessage(Component.translatable("message.craftov.unstuck_no_landing"), true);
            return;
        }
        var origin = player.position();
        var level = player.serverLevel();
        player.stopRiding();
        player.teleportTo(target.x, target.y, target.z);
        player.resetFallDistance();
        player.resetCurrentImpulseContext();
        level.broadcastEntityEvent(player, (byte) 46);
        level.gameEvent(GameEvent.TELEPORT, origin, GameEvent.Context.of(player));
        level.playSound(null, target.x, target.y, target.z, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 1, 1);
    }

    private static Vec3 findLanding(ServerPlayer player, Predicate<BlockPos> insideRaid) {
        var origin = player.blockPosition();
        var level = player.serverLevel();
        var columns = new ArrayList<BlockPos>();
        for (var column : BlockPos.betweenClosed(origin.offset(-RANGE, 0, -RANGE), origin.offset(RANGE, 0, RANGE))) {
            if (!column.equals(origin) && column.distSqr(origin) <= RANGE * RANGE
                    && level.hasChunkAt(column)) columns.add(column.immutable());
        }
        Util.shuffle(columns, player.getRandom());

        // Search above the floor of the crater first, so a landing in the same pit cannot win.
        for (int dy = 2; dy <= RANGE; dy++) {
            var landing = findLandingAtHeight(player, columns, dy, insideRaid);
            if (landing != null) return landing;
        }
        for (int dy = 1; dy >= -RANGE; dy--) {
            var landing = findLandingAtHeight(player, columns, dy, insideRaid);
            if (landing != null) return landing;
        }
        return null;
    }

    private static Vec3 findLandingAtHeight(ServerPlayer player, List<BlockPos> columns, int dy,
                                            Predicate<BlockPos> insideRaid) {
        for (var column : columns) {
            var feet = column.offset(0, dy, 0);
            if (canLand(player, feet, insideRaid)) return Vec3.atBottomCenterOf(feet);
        }
        return null;
    }

    private static boolean canLand(ServerPlayer player, BlockPos feet, Predicate<BlockPos> insideRaid) {
        var level = player.serverLevel();
        var below = feet.below();
        var head = feet.above();
        if (level.isOutsideBuildHeight(below) || level.isOutsideBuildHeight(head)
                || !level.getBlockState(feet).isAir() || !level.getBlockState(head).isAir()) return false;
        var floor = level.getBlockState(below);
        if (floor.is(Blocks.MAGMA_BLOCK) || !floor.isFaceSturdy(level, below, Direction.UP)
                || !insideRaid.test(feet)) return false;
        var bounds = player.getDimensions(Pose.STANDING).makeBoundingBox(Vec3.atBottomCenterOf(feet));
        return level.getWorldBorder().isWithinBounds(bounds) && level.noCollision(player, bounds)
                && !level.containsAnyLiquid(bounds);
    }
}
