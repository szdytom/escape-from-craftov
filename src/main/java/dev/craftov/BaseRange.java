package dev.craftov;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.entity.TargetMinecart;
import com.tacz.guns.resource.modifier.custom.ExplosionModifier;
import com.tacz.guns.resource.pojo.data.gun.ExplosionData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class BaseRange {
    private static final String CART = "craftov_range_cart";
    private static final String PRACTICE_BULLET = "craftov_practice_bullet";
    private static BlockPos clientOrigin;

    private BaseRange() {}

    record Sync(BlockPos origin) implements CustomPacketPayload {
        private static final Type<Sync> TYPE = new Type<>(Craftov.id("base_range"));

        @Override
        public Type<Sync> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(Sync.TYPE, BlockPos.STREAM_CODEC.map(Sync::new, Sync::origin),
                (payload, context) -> clientOrigin = payload.origin());
    }

    static void sync(ServerPlayer player, RaidConfig.Base base) {
        if (BaseLayout.redesigned(base) && player.connection.hasChannel(Sync.TYPE)) {
            PacketDistributor.sendToPlayer(player, new Sync(base.origin()));
        }
    }

    static void clearClient() { clientOrigin = null; }

    public static boolean practicing(LivingEntity shooter) {
        if (shooter instanceof ServerPlayer player) return Craftov.isPracticing(player);
        return shooter instanceof Player player && player.level().isClientSide() && eligible(player, clientOrigin);
    }

    static boolean eligible(Player player, BlockPos origin) {
        return player.isAlive() && !player.isSpectator() && inside(player.level(), player.blockPosition(), origin);
    }

    private static boolean inside(Level level, BlockPos pos, BlockPos origin) {
        if (origin == null || level.dimension() != Level.OVERWORLD) return false;
        int x = pos.getX() - origin.getX(), y = pos.getY() - origin.getY(), z = pos.getZ() - origin.getZ();
        return x >= 29 && x <= 39 && y >= 1 && y <= 6 && z >= 1 && z <= 23;
    }

    static boolean explosive(LivingEntity shooter, ItemStack gun) {
        var cache = IGunOperator.fromLivingEntity(shooter).getCacheProperty();
        ExplosionData modified = cache == null ? null : cache.getCache(ExplosionModifier.ID);
        if (modified != null && modified.isExplode()) return true;
        var item = IGun.getIGunOrNull(gun);
        return item != null && TimelessAPI.getCommonGunIndex(item.getGunId(gun))
                .map(index -> index.getBulletData().getExplosionData())
                .filter(ExplosionData::isExplode).isPresent();
    }

    static void markPracticeBullet(EntityKineticBullet bullet) {
        bullet.getPersistentData().putBoolean(PRACTICE_BULLET, true);
    }

    public static boolean practiceBullet(EntityKineticBullet bullet) {
        return bullet.getPersistentData().getBoolean(PRACTICE_BULLET);
    }

    public static boolean practiceTarget(net.minecraft.world.entity.Entity entity) {
        return entity instanceof TargetMinecart && entity.getTags().contains(CART);
    }

    static void containBullet(EntityTickEvent.Pre event, RaidConfig.Base base) {
        if (event.getEntity() instanceof EntityKineticBullet bullet && !bullet.level().isClientSide()
                && practiceBullet(bullet) && !inside(bullet.level(), bullet.blockPosition(), base.origin())) {
            bullet.discard();
        }
    }

    static void restartCart(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof TargetMinecart cart) || cart.level().isClientSide()
                || !practiceTarget(cart) || !cart.isOnRails()
                || cart.getDeltaMovement().horizontalDistanceSqr() > 0.0001) return;
        var rail = cart.level().getBlockState(cart.blockPosition());
        if (rail.is(Blocks.POWERED_RAIL) && rail.getValue(PoweredRailBlock.POWERED)
                && rail.getValue(PoweredRailBlock.SHAPE) == RailShape.EAST_WEST) {
            // The vanilla rail starts a stopped cart at a bumper, but not in the middle of the track.
            cart.setDeltaMovement(0.02, 0, 0);
        }
    }
}
