package dev.craftovsuppression;

import com.tacz.guns.entity.EntityKineticBullet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class IncomingFire {
    private static final int MAX_SOURCES = 32;
    private static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(Registries.ATTRIBUTE, Suppression.ID);
    public static final DeferredHolder<Attribute, Attribute> DIRECTION_HINT =
            ATTRIBUTES.register("direction_hint", () -> new RangedAttribute(
                    "attribute.name.tacz_craftov_suppression.direction_hint", 1.0, 0.0, 1.0));
    static final GameRules.Key<GameRules.BooleanValue> DIRECTION_CONFUSION = GameRules.register(
            "craftovDirectionConfusion", GameRules.Category.PLAYER,
            GameRules.BooleanValue.create(true, (server, rule) -> rulesChanged()));
    static final GameRules.Key<GameRules.IntegerValue> DIRECTION_CONFUSION_ANGLE = GameRules.register(
            "craftovDirectionConfusionAngle", GameRules.Category.PLAYER,
            GameRules.IntegerValue.create(DirectionConfusion.DEFAULT_ANGLE, 0, DirectionConfusion.MAX_ANGLE,
                    (server, rule) -> rulesChanged()));
    static final GameRules.Key<GameRules.IntegerValue> DIRECTION_CONFUSION_RECOVERY = GameRules.register(
            "craftovDirectionConfusionRecovery", GameRules.Category.PLAYER,
            GameRules.IntegerValue.create(DirectionConfusion.DEFAULT_RECOVERY_TICKS, 0,
                    DirectionConfusion.MAX_RECOVERY_TICKS, (server, rule) -> rulesChanged()));

    private static final Map<ServerPlayer, Shot> HITS = new HashMap<>();
    private static final Map<ServerPlayer, Shot> NEAR_MISSES = new HashMap<>();
    private static final Map<UUID, PlayerState> STATES = new HashMap<>();
    private static final Set<UUID> SYNCED = new HashSet<>();
    private static final Map<UUID, Boolean> SENT_CONFUSED = new HashMap<>();
    private static boolean rulesReady;
    private static boolean confusionEnabled;
    private static int confusionAngle;
    private static int confusionRecovery;

    static void register(IEventBus modBus) {
        ATTRIBUTES.register(modBus);
        modBus.addListener((EntityAttributeModificationEvent event) -> event.add(EntityType.PLAYER, DIRECTION_HINT));
        NeoForge.EVENT_BUS.addListener(IncomingFire::onDamage);
        NeoForge.EVENT_BUS.addListener(IncomingFire::onServerTick);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> clearAll());
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) forget(player.getUUID());
        });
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
                || source.is(DamageTypeTags.IS_EXPLOSION)) return;
        Entity direct = source.getDirectEntity();
        if (!(direct instanceof EntityKineticBullet) && !(direct instanceof AbstractArrow)) return;

        float damage = event.getNewDamage() + event.getReduction(DamageContainer.Reduction.ABSORPTION);
        if (damage <= 0.0f) return;

        if (direct instanceof EntityKineticBullet) Suppression.onBulletHit(player);
        if (!canReceive(player)) return;
        float yaw = incomingYaw(direct.getDeltaMovement());
        if (!Float.isFinite(yaw)) return;
        long tick = player.serverLevel().getGameTime();
        recordSource(player, direct, yaw, tick);
        keepStrongest(HITS, player, new Shot(direct.getId(), yaw, damage));
    }

    static void nearMiss(ServerPlayer player, Entity projectile, float yaw, float strength) {
        if (!canReceive(player) || !Float.isFinite(yaw) || !Float.isFinite(strength) || strength <= 0.0f) return;
        long tick = player.serverLevel().getGameTime();
        recordSource(player, projectile, yaw, tick);
        keepStrongest(NEAR_MISSES, player, new Shot(projectile.getId(), yaw, strength));
    }

    private static void recordSource(ServerPlayer player, Entity projectile, float yaw, long tick) {
        if (!player.serverLevel().getGameRules().getBoolean(DIRECTION_CONFUSION)) return;
        Entity owner = projectile instanceof Projectile owned ? owned.getOwner() : null;
        UUID sourceId = owner != null ? owner.getUUID() : projectile.getUUID();
        PlayerState state = STATES.computeIfAbsent(player.getUUID(), id -> new PlayerState(player.level().dimension()));
        var dimension = player.level().dimension();
        if (!state.dimension.equals(dimension)) {
            state.dimension = dimension;
            state.sources.clear();
            state.lastConflictTick = -1;
        }
        pruneSources(state, tick);
        state.sources.put(sourceId, new Source(DirectionConfusion.wrapDegrees(yaw), tick));
        if (state.sources.size() > MAX_SOURCES) removeOldest(state);
    }

    private static void removeOldest(PlayerState state) {
        UUID oldest = null;
        long oldestTick = Long.MAX_VALUE;
        for (var entry : state.sources.entrySet()) {
            if (entry.getValue().lastTick() < oldestTick) {
                oldestTick = entry.getValue().lastTick();
                oldest = entry.getKey();
            }
        }
        if (oldest != null) state.sources.remove(oldest);
    }

    private static void pruneSources(PlayerState state, long tick) {
        state.sources.entrySet().removeIf(entry -> {
            long age = tick - entry.getValue().lastTick();
            return age < 0 || age >= DirectionConfusion.SOURCE_MEMORY_TICKS;
        });
    }

    private static void keepStrongest(Map<ServerPlayer, Shot> shots, ServerPlayer player, Shot shot) {
        shots.merge(player, shot, (first, second) -> second.strength > first.strength ? second : first);
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        updateRulesAndStates(event.getServer());
        flush();
    }

    private static void updateRulesAndStates(MinecraftServer server) {
        var rules = server.getGameRules();
        boolean enabled = rules.getBoolean(DIRECTION_CONFUSION);
        int angle = Math.max(0, Math.min(DirectionConfusion.MAX_ANGLE, rules.getInt(DIRECTION_CONFUSION_ANGLE)));
        int recovery = Math.max(0,
                Math.min(DirectionConfusion.MAX_RECOVERY_TICKS, rules.getInt(DIRECTION_CONFUSION_RECOVERY)));
        boolean settingsChanged = rulesReady
                && (enabled != confusionEnabled || angle != confusionAngle || recovery != confusionRecovery);
        if (!rulesReady || settingsChanged) {
            if (settingsChanged) STATES.clear();
            SYNCED.clear();
            SENT_CONFUSED.clear();
            confusionEnabled = enabled;
            confusionAngle = angle;
            confusionRecovery = recovery;
            rulesReady = true;
        }

        long tick = server.overworld().getGameTime();
        for (var player : server.getPlayerList().getPlayers()) {
            UUID id = player.getUUID();
            PlayerState state = STATES.get(id);
            boolean confused = false;
            if (state != null) {
                if (!canReceive(player) || !state.dimension.equals(player.level().dimension())) {
                    STATES.remove(id);
                } else {
                    pruneSources(state, tick);
                    boolean conflict = confusionEnabled
                            && DirectionConfusion.hasConflict(state.sources, tick, confusionAngle);
                    if (conflict) state.lastConflictTick = tick;
                    confused = DirectionConfusion.isConfused(confusionEnabled, conflict, state.lastConflictTick,
                            tick, confusionRecovery);
                    if (state.sources.isEmpty() && !confused) STATES.remove(id);
                }
            }

            boolean canSend = player.isAlive() && !player.isSpectator()
                    && player.connection.hasChannel(DirectionState.TYPE);
            if (canSend) {
                boolean sent = SENT_CONFUSED.getOrDefault(id, false);
                if (!SYNCED.contains(id) || sent != confused) {
                    PacketDistributor.sendToPlayer(player,
                            new DirectionState(confusionEnabled, confusionAngle, confusionRecovery, confused));
                    SYNCED.add(id);
                    SENT_CONFUSED.put(id, confused);
                }
            }
        }
        STATES.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        SYNCED.removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        SENT_CONFUSED.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
    }

    private static void rulesChanged() {
        STATES.clear();
        SYNCED.clear();
        SENT_CONFUSED.clear();
        rulesReady = false;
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
        HITS.clear();
        NEAR_MISSES.clear();
    }

    private static void forget(UUID id) {
        STATES.remove(id);
        SYNCED.remove(id);
        SENT_CONFUSED.remove(id);
        HITS.keySet().removeIf(player -> player.getUUID().equals(id));
        NEAR_MISSES.keySet().removeIf(player -> player.getUUID().equals(id));
    }

    private static void clearAll() {
        HITS.clear();
        NEAR_MISSES.clear();
        STATES.clear();
        SYNCED.clear();
        SENT_CONFUSED.clear();
        rulesReady = false;
    }

    private record Shot(int bulletId, float yaw, float strength) {}

    private record Source(float yaw, long lastTick) implements DirectionConfusion.Source {}

    private static final class PlayerState {
        private ResourceKey<Level> dimension;
        private final Map<UUID, Source> sources = new HashMap<>();
        private long lastConflictTick = -1;

        private PlayerState(ResourceKey<Level> dimension) {
            this.dimension = dimension;
        }
    }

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

    record DirectionState(boolean enabled, int angle, int recovery, boolean confused)
            implements CustomPacketPayload {
        static final Type<DirectionState> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(Suppression.ID, "direction_state"));
        static final StreamCodec<RegistryFriendlyByteBuf, DirectionState> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, DirectionState::enabled,
                ByteBufCodecs.VAR_INT, DirectionState::angle,
                ByteBufCodecs.VAR_INT, DirectionState::recovery,
                ByteBufCodecs.BOOL, DirectionState::confused,
                DirectionState::new);

        @Override
        public Type<DirectionState> type() {
            return TYPE;
        }
    }

    private IncomingFire() {}
}
