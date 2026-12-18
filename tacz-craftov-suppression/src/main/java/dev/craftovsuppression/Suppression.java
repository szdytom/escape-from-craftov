package dev.craftovsuppression;

import com.mojang.logging.LogUtils;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(Suppression.ID)
public final class Suppression {
    public static final String ID = "tacz_craftov_suppression";
    static final int DEFAULT_INTENSITY = 127;
    static final int MAX_INTENSITY = 255;
    static final Logger LOGGER = LogUtils.getLogger();
    public static final double DEFAULT_RADIUS = 1.5;
    private static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(Registries.ATTRIBUTE, ID);
    static final DeferredHolder<Attribute, Attribute> VISUAL_REDUCTION =
            ATTRIBUTES.register("visual_reduction", () -> new RangedAttribute(
                    "attribute.name.tacz_craftov_suppression.visual_reduction", 0.0, 0.0, 1.0).setSyncable(true));
    private static final Map<ServerPlayer, Float> PENDING = new HashMap<>();
    private static final GameRules.Key<GameRules.IntegerValue> INTENSITY = GameRules.register(
            "craftovSuppressionIntensity", GameRules.Category.PLAYER,
            GameRules.IntegerValue.create(DEFAULT_INTENSITY, 0, MAX_INTENSITY, Suppression::intensityChanged));

    public Suppression(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SuppressionConfig.SERVER);
        container.registerConfig(ModConfig.Type.CLIENT, SuppressionConfig.CLIENT);
        ATTRIBUTES.register(modBus);
        modBus.addListener((EntityAttributeModificationEvent event) -> event.add(EntityType.PLAYER, VISUAL_REDUCTION));
        IncomingFire.register(modBus);
        modBus.addListener(SuppressionProtocol::register);
        modBus.addListener(Suppression::registerPayload);
        NeoForge.EVENT_BUS.addListener(Suppression::flush);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> PENDING.clear());
    }

    public static double nearMissRadius() {
        return SuppressionConfig.SERVER.isLoaded() ? SuppressionConfig.RADIUS.get() : DEFAULT_RADIUS;
    }

    private static void registerPayload(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("2").optional();
        registrar.playToClient(Impulse.TYPE, Impulse.CODEC,
                (impulse, context) -> SuppressionClient.receive(impulse.strength(), impulse.intensity()));
        registrar.playToClient(IncomingFire.Cue.TYPE, IncomingFire.Cue.CODEC,
                (cue, context) -> IncomingFireHud.receive(cue));
        registrar.playToClient(IncomingFire.DirectionState.TYPE, IncomingFire.DirectionState.CODEC,
                (state, context) -> DirectionConfusionClient.receiveState(state));
    }

    @Nullable
    public static Set<UUID> sample(EntityKineticBullet bullet, Vec3 start, Vec3 end,
                                   @Nullable Entity hit, @Nullable Set<UUID> signaled) {
        if (!(bullet.level() instanceof ServerLevel level)
                || !SuppressionConfig.SERVER.isLoaded() || !SuppressionConfig.ENABLED.get()
                || start.equals(end)) return signaled;

        boolean suppress = level.getGameRules().getInt(INTENSITY) > 0;
        float incomingYaw = IncomingFire.incomingYaw(end.subtract(start));
        double radius = nearMissRadius();
        var bounds = new AABB(start, end).inflate(radius);
        for (var player : level.getEntitiesOfClass(ServerPlayer.class, bounds)) {
            if (player == hit || signaled != null && signaled.contains(player.getUUID())) continue;
            boolean showSuppression = suppress && canReceive(player);
            boolean showDirection = Float.isFinite(incomingYaw) && player != bullet.getOwner()
                    && IncomingFire.canReceive(player);
            if (!showSuppression && !showDirection) continue;
            Vec3 eye = player.getEyePosition();
            Vec3 nearest = NearMiss.passingPoint(start, end, eye, player.getBoundingBox(), radius);
            if (nearest == null || level.clip(new ClipContext(eye, nearest,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;

            float strength = (float) (1.0 - eye.distanceTo(nearest) / radius);
            if (showSuppression) PENDING.merge(player, strength, Math::max);
            if (showDirection) IncomingFire.nearMiss(player, bullet, incomingYaw, strength);
            if (signaled == null) signaled = new HashSet<>();
            signaled.add(player.getUUID());
        }
        return signaled;
    }

    public static void sampleArrow(AbstractArrow arrow, Vec3 start, Vec3 end) {
        if (!(arrow.level() instanceof ServerLevel level)
                || !SuppressionConfig.SERVER.isLoaded() || !SuppressionConfig.ENABLED.get()
                || start.equals(end)) return;
        float incomingYaw = IncomingFire.incomingYaw(end.subtract(start));
        if (!Float.isFinite(incomingYaw)) return;
        double radius = nearMissRadius();
        var bounds = new AABB(start, end).inflate(radius);
        var owner = arrow.getOwner();
        for (var player : level.getEntitiesOfClass(ServerPlayer.class, bounds)) {
            if (player == owner || !IncomingFire.canReceive(player)) continue;
            Vec3 eye = player.getEyePosition();
            Vec3 nearest = NearMiss.passingPoint(start, end, eye, player.getBoundingBox(), radius);
            if (nearest == null || level.clip(new ClipContext(eye, nearest,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
            float strength = (float) (1.0 - eye.distanceTo(nearest) / radius);
            IncomingFire.nearMiss(player, arrow, incomingYaw, strength);
        }
    }

    static void onBulletHit(ServerPlayer player) {
        if (SuppressionConfig.SERVER.isLoaded() && SuppressionConfig.ENABLED.get()
                && player.serverLevel().getGameRules().getInt(INTENSITY) > 0 && canReceive(player)) {
            PENDING.put(player, 1.0f);
        }
    }

    private static boolean canReceive(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && player.connection.hasChannel(Impulse.TYPE);
    }

    private static void flush(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        // Multiple rounds in a tick share a packet carrying the strongest impulse.
        int intensity = Mth.clamp(event.getServer().getGameRules().getInt(INTENSITY), 0, MAX_INTENSITY);
        PENDING.forEach((player, strength) -> {
            if (intensity > 0 && canReceive(player)) {
                PacketDistributor.sendToPlayer(player, new Impulse(strength, intensity));
            }
        });
        PENDING.clear();
    }

    private static void intensityChanged(MinecraftServer server, GameRules.IntegerValue rule) {
        int intensity = Mth.clamp(rule.get(), 0, MAX_INTENSITY);
        if (intensity == 0) PENDING.clear();
        var update = new Impulse(0.0f, intensity);
        for (var player : server.getPlayerList().getPlayers()) {
            if (player.connection.hasChannel(Impulse.TYPE)) PacketDistributor.sendToPlayer(player, update);
        }
    }

    record Impulse(float strength, int intensity) implements CustomPacketPayload {
        static final Type<Impulse> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ID, "impulse"));
        static final StreamCodec<RegistryFriendlyByteBuf, Impulse> CODEC =
                StreamCodec.composite(ByteBufCodecs.FLOAT, Impulse::strength,
                        ByteBufCodecs.VAR_INT, Impulse::intensity, Impulse::new);

        @Override
        public Type<Impulse> type() {
            return TYPE;
        }
    }
}
