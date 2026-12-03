package dev.craftov;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;

final class BaseTrader {
    private static final UUID ID = UUID.nameUUIDFromBytes("craftov:base_trader".getBytes(StandardCharsets.UTF_8));
    private static final String TAG = "craftov_base_trader";

    static boolean isTrader(Entity entity) {
        return entity instanceof Villager && entity.getUUID().equals(ID) && entity.getTags().contains(TAG);
    }

    static void keepAtCounter(ServerLevel level, BlockPos pos) {
        Vec3 counter = Vec3.atBottomCenterOf(pos);
        if (level.getEntity(ID) instanceof Villager existing && isTrader(existing)) {
            if (existing.distanceToSqr(counter) > 0.04 || existing.isPassenger()) {
                existing.stopRiding();
                existing.moveTo(counter.x, counter.y, counter.z, 0, 0);
                existing.setDeltaMovement(Vec3.ZERO);
            }
            return;
        }
        // A block chunk may be loaded before its entities have been read from disk.
        if (!level.areEntitiesLoaded(ChunkPos.asLong(pos))) return;
        var villager = EntityType.VILLAGER.create(level);
        if (villager == null) return;
        villager.setUUID(ID);
        villager.addTag(TAG);
        villager.setNoAi(true);
        villager.setInvulnerable(true);
        villager.setPersistenceRequired();
        villager.setCustomName(Component.translatable("shop.craftov.title"));
        villager.setCustomNameVisible(true);
        villager.moveTo(counter.x, counter.y, counter.z, 0, 0);
        level.addFreshEntity(villager);
    }

    static void updateOldCounters(ServerLevel level, RaidConfig.Base base) {
        BlockPos armory = base.stations().get(RaidConfig.Station.ARMORER);
        if (level.getBlockState(armory).is(Blocks.SMITHING_TABLE)) {
            level.setBlockAndUpdate(armory, Blocks.SPRUCE_SLAB.defaultBlockState()
                    .setValue(SlabBlock.TYPE, SlabType.TOP));
        }
        if (level.getBlockEntity(armory.above(2)) instanceof SignBlockEntity sign
                && sign.getFrontText().getMessage(1, false).getString().equals("ARMORY")) {
            level.removeBlock(armory.above(2), false);
        }
        BlockPos supply = base.stations().get(RaidConfig.Station.QUARTERMASTER);
        if (level.getBlockState(supply).is(Blocks.CARTOGRAPHY_TABLE)) {
            level.removeBlock(supply, false);
        }
        if (level.getBlockEntity(supply.above(2)) instanceof SignBlockEntity sign
                && sign.getFrontText().getMessage(1, false).getString().equals("SUPPLY")) {
            sign.updateText(front -> front.setMessage(1, Component.translatable("shop.craftov.title"))
                    .setMessage(2, Component.empty()), true);
        }
    }
}
