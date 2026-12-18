package dev.craftovsuppression;

import com.tacz.guns.client.sound.EntityTrackingGunSoundInstance;
import com.tacz.guns.client.sound.GunSoundInstance;
import dev.craftovsuppression.mixin.EntityTrackingGunSoundAccessor;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class SpatialAudioFocus {
    static final float LATERAL_SCALE = 0.4f;
    static final double MIN_DISTANCE = 6.0;
    private static final double MIN_DISTANCE_SQUARED = MIN_DISTANCE * MIN_DISTANCE;
    private static final double MIN_HORIZONTAL_SQUARED = 1.0e-10;
    private static final Set<ResourceLocation> PROJECTILE_SOUNDS = Set.of(
            ResourceLocation.withDefaultNamespace("item.crossbow.shoot"),
            ResourceLocation.withDefaultNamespace("entity.arrow.shoot"),
            ResourceLocation.withDefaultNamespace("item.crossbow.hit"),
            ResourceLocation.withDefaultNamespace("entity.arrow.hit"));
    private static boolean staticFocusActive;

    public static double x(SoundInstance sound) {
        return coordinate(sound, 0);
    }

    public static double y(SoundInstance sound) {
        return coordinate(sound, 1);
    }

    public static double z(SoundInstance sound) {
        return coordinate(sound, 2);
    }

    private static double coordinate(SoundInstance sound, int axis) {
        double raw = axis == 0 ? sound.getX() : axis == 1 ? sound.getY() : sound.getZ();
        float strength = DirectionConfusionClient.spatialStrength();
        if (strength <= 0.0f) return raw;
        Minecraft client = Minecraft.getInstance();
        var camera = client.gameRenderer.getMainCamera();
        if (!camera.isInitialized()) return raw;
        Vec3 source = new Vec3(sound.getX(), sound.getY(), sound.getZ());
        Vec3 listener = camera.getPosition();
        if (!isEligible(sound, client, source, listener)) return raw;
        var look = camera.getLookVector();
        Vec3 transformed = spatialize(source, listener, new Vec3(look.x, look.y, look.z), strength);
        return axis == 0 ? transformed.x : axis == 1 ? transformed.y : transformed.z;
    }

    public static void updateStatic(Map<SoundInstance, ChannelAccess.ChannelHandle> active) {
        float strength = DirectionConfusionClient.spatialStrength();
        if (strength <= 0.0f && !staticFocusActive) return;
        Minecraft client = Minecraft.getInstance();
        var camera = client.gameRenderer.getMainCamera();
        if (!camera.isInitialized()) {
            staticFocusActive = false;
            return;
        }
        Vec3 listener = camera.getPosition();
        var look = camera.getLookVector();
        Vec3 forward = new Vec3(look.x, look.y, look.z);
        boolean any = false;
        for (var entry : active.entrySet()) {
            SoundInstance sound = entry.getKey();
            if (sound instanceof TickableSoundInstance) continue;
            ChannelAccess.ChannelHandle handle = entry.getValue();
            if (handle.isStopped()) continue;
            Vec3 source = new Vec3(sound.getX(), sound.getY(), sound.getZ());
            if (!isEligible(sound, client, source, listener)) continue;
            Vec3 position = strength > 0.0f ? spatialize(source, listener, forward, strength) : source;
            handle.execute(channel -> channel.setSelfPosition(position));
            if (strength > 0.0f) any = true;
        }
        staticFocusActive = any;
    }

    public static void reset() {
        staticFocusActive = false;
    }

    static boolean isEligible(SoundInstance sound, Minecraft client, Vec3 source, Vec3 listener) {
        if (sound.isRelative() || !isCombatSource(sound.getSource())) return false;
        if (source.distanceToSqr(listener) <= MIN_DISTANCE_SQUARED) return false;
        if (sound instanceof GunSoundInstance gun) {
            if (!(sound instanceof EntityTrackingGunSoundInstance)) return false;
            if (!isTaczGunfire(gun.getRegistryName())) return false;
            var ref = ((EntityTrackingGunSoundAccessor) (Object) sound).craftovSuppression$entityRef();
            Entity owner = ref == null ? null : ref.get();
            if (owner == null || owner == client.player) return false;
            return client.player == null || !owner.getUUID().equals(client.player.getUUID());
        }
        return isProjectileSound(sound.getLocation());
    }

    static boolean isCombatSource(SoundSource source) {
        return source == SoundSource.PLAYERS || source == SoundSource.HOSTILE || source == SoundSource.NEUTRAL;
    }

    static boolean isTaczGunfire(ResourceLocation location) {
        if (location == null) return false;
        String path = location.getPath();
        return path.endsWith("_shoot_3p") || path.endsWith("_silence_3p")
                || path.endsWith("_shoot") || path.endsWith("_silence");
    }

    static boolean isProjectileSound(ResourceLocation location) {
        return location != null && PROJECTILE_SOUNDS.contains(location);
    }

    static Vec3 spatialize(Vec3 source, Vec3 listener, Vec3 look, float strength) {
        float amount = Math.max(0.0f, Math.min(1.0f, strength));
        if (amount <= 0.0f || !Float.isFinite(amount) || source == null || listener == null || look == null) return source;
        double forwardX = look.x;
        double forwardZ = look.z;
        double horizontalLook = forwardX * forwardX + forwardZ * forwardZ;
        if (horizontalLook < MIN_HORIZONTAL_SQUARED) return source;
        double invLook = 1.0 / Math.sqrt(horizontalLook);
        forwardX *= invLook;
        forwardZ *= invLook;
        double rightX = -forwardZ;
        double rightZ = forwardX;

        double deltaX = source.x - listener.x;
        double deltaZ = source.z - listener.z;
        double horizontalSquared = deltaX * deltaX + deltaZ * deltaZ;
        if (horizontalSquared < MIN_HORIZONTAL_SQUARED) return source;
        double lateral = deltaX * rightX + deltaZ * rightZ;
        double front = deltaX * forwardX + deltaZ * forwardZ;
        double scale = 1.0 - (1.0 - LATERAL_SCALE) * amount;
        double newLateral = lateral * scale;
        double remaining = Math.sqrt(Math.max(0.0, horizontalSquared - newLateral * newLateral));
        double newFront = front < 0.0 ? -remaining : remaining;
        double newX = rightX * newLateral + forwardX * newFront;
        double newZ = rightZ * newLateral + forwardZ * newFront;
        return new Vec3(listener.x + newX, source.y, listener.z + newZ);
    }

    private SpatialAudioFocus() {}
}
