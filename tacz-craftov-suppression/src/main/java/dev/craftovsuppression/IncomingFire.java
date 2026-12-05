package dev.craftovsuppression;

import com.tacz.guns.entity.EntityKineticBullet;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class IncomingFire {
    private static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(Registries.ATTRIBUTE, Suppression.ID);
    public static final DeferredHolder<Attribute, Attribute> DIRECTION_HINT =
            ATTRIBUTES.register("direction_hint", () -> new RangedAttribute(
                    "attribute.name.tacz_craftov_suppression.direction_hint", 1.0, 0.0, 1.0));

    private static final Map<ServerPlayer, Shot> HITS = new HashMap<>();
    private static final Map<ServerPlayer, Shot> NEAR_MISSES = new HashMap<>();

    static void register(IEventBus modBus) {
        ATTRIBUTES.register(modBus);
        modBus.addListener((EntityAttributeModificationEvent event) -> event.add(EntityType.PLAYER, DIRECTION_HINT));
        NeoForge.EVENT_BUS.addListener(IncomingFire::onDamage);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> flush());
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> clear());
    }

    static boolean canReceive(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && player.connection.hasChannel(Cue.TYPE)
                && player.getAttributeValue(DIRECTION_HINT) > 0.0;
    }

    static float incomingYaw(Vec3 travel) {
        if (travel.horizontalDistanceSqr() < 1.0e-8) return Float.NaN;
        // World yaw points back along the flight path. Minecraft yaw zero faces +Z.
        return (float) Math.toDegrees(Math.atan2(travel.x, -travel.z));
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        var source = event.getSource();
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(source.getDirectEntity() instanceof EntityKineticBullet bullet)
                || source.is(DamageTypeTags.IS_EXPLOSION)) return;

        float damage = event.getNewDamage() + event.getReduction(DamageContainer.Reduction.ABSORPTION);
        if (damage <= 0.0f) return;

        Suppression.onBulletHit(player);
        if (!canReceive(player)) return;
        float yaw = incomingYaw(bullet.getDeltaMovement());
        if (Float.isFinite(yaw)) keepStrongest(HITS, player, new Shot(bullet.getId(), yaw, damage));
    }

    static void nearMiss(ServerPlayer player, EntityKineticBullet bullet, float yaw, float strength) {
        keepStrongest(NEAR_MISSES, player, new Shot(bullet.getId(), yaw, strength));
    }

    private static void keepStrongest(Map<ServerPlayer, Shot> shots, ServerPlayer player, Shot shot) {
        shots.merge(player, shot, (first, second) -> second.strength > first.strength ? second : first);
    }

    private static void flush() {
        HITS.forEach((player, shot) -> {
            if (canReceive(player)) PacketDistributor.sendToPlayer(player, new Cue(shot.yaw, 1.0f, true));
        });
        NEAR_MISSES.forEach((player, shot) -> {
            Shot hit = HITS.get(player);
            if ((hit == null || hit.bulletId != shot.bulletId) && canReceive(player)) {
                PacketDistributor.sendToPlayer(player, new Cue(shot.yaw, shot.strength, false));
            }
        });
        clear();
    }

    private static void clear() {
        HITS.clear();
        NEAR_MISSES.clear();
    }

    private record Shot(int bulletId, float yaw, float strength) {}

    record Cue(float yaw, float strength, boolean hit) implements CustomPacketPayload {
        static final Type<Cue> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Suppression.ID, "direction"));
        static final StreamCodec<RegistryFriendlyByteBuf, Cue> CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, Cue::yaw, ByteBufCodecs.FLOAT, Cue::strength,
                ByteBufCodecs.BOOL, Cue::hit, Cue::new);

        @Override
        public Type<Cue> type() {
            return TYPE;
        }
    }

    private IncomingFire() {}
}
