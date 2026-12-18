package dev.craftov;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class GunnerAim {
    // A gunner may keep turning to track a target, but shots must leave through
    // the front half-space instead of firing out of the model's back.
    static final float MAX_FIRE_YAW = 90.0F;

    static boolean canFireToward(float facingYaw, float shotYaw) {
        return Math.abs(Mth.wrapDegrees(shotYaw - facingYaw)) <= MAX_FIRE_YAW;
    }

    static boolean canFireToward(float bodyYaw, float headYaw, float shotYaw) {
        return canFireToward(bodyYaw, shotYaw) && canFireToward(headYaw, shotYaw);
    }

    static float yaw(Vec3 direction) {
        return (float) (Math.atan2(direction.z, direction.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    static float pitch(Vec3 direction) {
        return (float) (-Math.atan2(direction.y, direction.horizontalDistance()) * Mth.RAD_TO_DEG);
    }

    static float approachYaw(float current, float wanted, float maxStep) {
        return current + Mth.clamp(Mth.wrapDegrees(wanted - current), -maxStep, maxStep);
    }

    static float approachPitch(float current, float wanted, float maxStep) {
        return current + Mth.clamp(wanted - current, -maxStep, maxStep);
    }

    static Vec3 offsetAim(Vec3 eye, Vec3 aim, double lateral, double vertical) {
        Vec3 base = aim.subtract(eye);
        Vec3 horizontal = new Vec3(base.x, 0, base.z);
        Vec3 side = horizontal.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0)
                : new Vec3(-horizontal.z, 0, horizontal.x).normalize();
        return base.add(side.scale(lateral)).add(0, vertical, 0);
    }

    private GunnerAim() {}
}
