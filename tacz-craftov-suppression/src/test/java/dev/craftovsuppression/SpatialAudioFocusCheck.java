package dev.craftovsuppression;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

public final class SpatialAudioFocusCheck {
    private static final Vec3 LISTENER = new Vec3(0.0, 0.0, 0.0);
    private static final Vec3 LOOK = new Vec3(0.0, 0.0, 1.0);

    public static void main(String[] args) {
        testSpatialize();
        testEnvelope();
        testClassification();
    }

    private static void testSpatialize() {
        Vec3 source = new Vec3(4.0, 1.0, 0.0);
        require(SpatialAudioFocus.spatialize(source, LISTENER, LOOK, 0.0f).equals(source),
                "Zero strength must leave the source unchanged");
        Vec3 full = SpatialAudioFocus.spatialize(source, LISTENER, LOOK, 1.0f);
        require(Math.abs(lateral(full) + 1.6) < 1.0e-6, "Full strength must keep 40% of the lateral offset");
        require(Math.abs(full.y - source.y) < 1.0e-6, "Vertical position must be preserved");
        require(Math.abs(full.distanceTo(LISTENER) - source.distanceTo(LISTENER)) < 1.0e-6,
                "Full strength must preserve source distance");
        require(Math.signum(full.x) == Math.signum(source.x), "Left/right side must not invert");
        require(full.z > 0.0, "A side source must resolve deterministically to the front");

        Vec3 half = SpatialAudioFocus.spatialize(source, LISTENER, LOOK, 0.5f);
        require(Math.abs(lateral(half) + 2.8) < 1.0e-6, "Half strength must keep 70% of the lateral offset");
        require(Math.abs(half.distanceTo(LISTENER) - source.distanceTo(LISTENER)) < 1.0e-6,
                "Partial strength must preserve source distance");

        Vec3 behind = new Vec3(4.0, 0.0, -6.0);
        Vec3 behindFull = SpatialAudioFocus.spatialize(behind, LISTENER, LOOK, 1.0f);
        require(behindFull.z < 0.0, "Behind sources must remain behind");
        require(Math.abs(behindFull.distanceTo(LISTENER) - behind.distanceTo(LISTENER)) < 1.0e-6,
                "Behind sources must preserve distance");
        Vec3 behindAgain = SpatialAudioFocus.spatialize(behind, LISTENER, LOOK, 1.0f);
        require(behindFull.equals(behindAgain), "Spatialization must be deterministic");

        Vec3 vertical = new Vec3(0.0, 10.0, 0.0);
        require(SpatialAudioFocus.spatialize(vertical, LISTENER, LOOK, 1.0f).equals(vertical),
                "Sources without horizontal separation must be unchanged");
        Vec3 tiltedLook = new Vec3(0.0, 1.0, 0.0);
        require(SpatialAudioFocus.spatialize(source, LISTENER, tiltedLook, 1.0f).equals(source),
                "Vertical look must not produce lateral warping");
    }

    private static void testEnvelope() {
        require(SpatialAudioEnvelope.step(0.0f, true, 0L) == 0.0f, "Zero elapsed time must not jump");
        require(Math.abs(SpatialAudioEnvelope.step(0.0f, true, 75L) - 0.5f) < 1.0e-6,
                "Fade in must reach half strength at half duration");
        require(SpatialAudioEnvelope.step(0.5f, true, 75L) == 1.0f, "Fade in must finish after 150 ms");
        require(Math.abs(SpatialAudioEnvelope.step(1.0f, false, 300L) - 0.5f) < 1.0e-6,
                "Recovery must keep half strength at half duration");
        require(SpatialAudioEnvelope.step(0.5f, false, 300L) == 0.0f, "Recovery must finish after 600 ms");
        require(SpatialAudioEnvelope.step(0.5f, true, 1_000L) == 1.0f, "Long fades must clamp to full strength");
        require(SpatialAudioEnvelope.step(0.5f, false, -5L) == 0.5f, "Negative elapsed time must not change state");
    }

    private static void testClassification() {
        require(SpatialAudioFocus.isTaczGunfire(
                        ResourceLocation.fromNamespaceAndPath("tacz", "ak47/ak47_shoot_3p")),
                "TaCZ third-person gunfire must be recognized");
        require(SpatialAudioFocus.isTaczGunfire(
                        ResourceLocation.fromNamespaceAndPath("tacz", "rpg7/rpg7_shoot")),
                "TaCZ launcher third-person gunfire must be recognized");
        require(!SpatialAudioFocus.isTaczGunfire(
                        ResourceLocation.fromNamespaceAndPath("tacz", "ak47/ak47_draw")),
                "TaCZ handling sounds must not be recognized as gunfire");
        require(SpatialAudioFocus.isProjectileSound(ResourceLocation.withDefaultNamespace("item.crossbow.shoot")),
                "Crossbow shots must be recognized");
        require(SpatialAudioFocus.isProjectileSound(ResourceLocation.withDefaultNamespace("entity.arrow.hit")),
                "Arrow impact sounds must be recognized");
        require(!SpatialAudioFocus.isProjectileSound(
                        ResourceLocation.fromNamespaceAndPath("minecraft", "block.stone.step")),
                "Footsteps must not be recognized as combat sounds");
        require(SpatialAudioFocus.isCombatSource(SoundSource.PLAYERS)
                        && SpatialAudioFocus.isCombatSource(SoundSource.HOSTILE),
                "Combat sound sources must be accepted");
        require(!SpatialAudioFocus.isCombatSource(SoundSource.MUSIC)
                        && !SpatialAudioFocus.isCombatSource(SoundSource.BLOCKS)
                        && !SpatialAudioFocus.isCombatSource(SoundSource.VOICE)
                        && !SpatialAudioFocus.isCombatSource(SoundSource.AMBIENT),
                "Non-combat sound sources must be rejected");
    }

    private static double lateral(Vec3 source) {
        Vec3 delta = source.subtract(LISTENER);
        Vec3 right = new Vec3(-LOOK.z, 0.0, LOOK.x);
        return delta.x * right.x + delta.z * right.z;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
