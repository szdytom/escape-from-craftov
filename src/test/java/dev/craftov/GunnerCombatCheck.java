package dev.craftov;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class GunnerCombatCheck {
    private static final Vec3 CORNER = new Vec3(1, 2, 3);
    private static final Vec3 NEARBY = CORNER.add(2, 0, 0);

    static void check() {
        checkSneakAttackAndReadiness();
        checkTargetSwitchAndReloadPause();
        checkFacingArc();
        checkSuppressionOffsets();
        checkFocusLimitScaling();
    }

    private static void checkSneakAttackAndReadiness() {
        var calm = new GunnerReaction<Object>();
        var first = new Object();
        for (int tick = 0; tick <= 19; tick++) {
            require(!calm.observe(first, CORNER, tick, 1.0) || tick >= 8,
                    "An unalerted first contact must still take time to confirm");
            require(!calm.aim(first, tick, 12, 1.0), "An unalerted first contact must still warm up");
        }
        require(calm.observe(first, CORNER, 20, 1.0) && calm.aim(first, 20, 12, 1.0),
                "A first sneak attack should still be possible to complete after confirm and warmup");

        var alerted = new GunnerReaction<Object>();
        alerted.raiseAlert(100, 0);
        int readyAt = -1;
        for (int tick = 0; tick <= 40; tick++) {
            alerted.observe(first, CORNER, tick, 1.0);
            if (alerted.aim(first, tick, 12, 1.0)) {
                readyAt = tick;
                break;
            }
        }
        require(readyAt >= 0 && readyAt < 20, "Hearing or an ally alert should prepare the gunner sooner");
    }

    private static void checkTargetSwitchAndReloadPause() {
        var reaction = new GunnerReaction<Object>();
        var first = new Object();
        var second = new Object();
        for (int tick = 0; tick <= 20; tick++) {
            reaction.observe(first, CORNER, tick, 1.0);
            reaction.aim(first, tick, 12, 1.0);
        }
        require(reaction.observe(second, NEARBY, 21, 1.0) && reaction.aim(second, 21, 12, 1.0),
                "Switching targets after engaging should not repeat confirmation or warmup");
        // A reload, reposition or fire-slot wait can leave the same target unseen for a while.
        var repositioned = reaction;
        require(repositioned.subject(21) == second, "The current target should remain in memory");
        reaction.forgetExpiredSight(38);
        require(repositioned.observe(second, NEARBY.add(1, 0, 0), 38, 1.0)
                        && repositioned.aim(second, 38, 12, 1.0),
                "A pause for reloading, repositioning or waiting for a slot should not repeat warmup");
        reaction.forgetExpiredSight(400);
        require(!reaction.observe(first, CORNER, 400, 1.0),
                "After a long quiet period a fresh contact should require confirmation again");
    }

    private static void checkFacingArc() {
        require(GunnerAim.canFireToward(0, 0) && GunnerAim.canFireToward(0, 89)
                        && GunnerAim.canFireToward(0, -89),
                "A gunner should be able to fire through its front facing");
        require(!GunnerAim.canFireToward(0, 91) && !GunnerAim.canFireToward(0, 180),
                "A gunner must not fire backwards");
        require(!GunnerAim.canFireToward(0, 30, 170), "Both body and head facing must allow the shot");
        float yaw = 0;
        for (int turn = 0; turn < 4; turn++) yaw = GunnerAim.approachYaw(yaw, 180, 30);
        require(GunnerAim.canFireToward(yaw, 180), "Turning should track a target behind the gunner");
        require(Math.abs(Math.abs(net.minecraft.util.Mth.wrapDegrees(yaw)) - 120) < 1.0e-4,
                "Turning should be rate limited rather than snapping instantly");
    }

    private static void checkSuppressionOffsets() {
        var eye = new Vec3(0, 1.6, 0);
        var aim = new Vec3(0, 1.2, 10);
        var target = new AABB(-0.3, 0.5, 9.7, 0.3, 1.9, 10.3);
        Vec3 centered = GunnerAim.offsetAim(eye, aim, 0.05, 0);
        require(target.clip(eye, eye.add(centered)).isPresent(),
                "Random suppression offsets must be allowed to cross the target and hit by accident");
        Vec3 wide = GunnerAim.offsetAim(eye, aim, 3.0, 0);
        require(target.clip(eye, eye.add(wide)).isEmpty(),
                "Random suppression offsets must also be able to miss or hit cover");
    }

    private static void checkFocusLimitScaling() {
        require(GunnerFireSlots.focusLimit(1) == 2 && GunnerFireSlots.focusLimit(2) == 2,
                "Solo and duo focus-fire protection must stay at two gunners");
        require(GunnerFireSlots.focusLimit(3) == 3 && GunnerFireSlots.focusLimit(4) == 3,
                "Larger squads should slightly relax the gunner focus-fire cap");
        require(GunnerFireSlots.focusLimit(5) == 4 && GunnerFireSlots.focusLimit(6) == 4,
                "Late large squads may use a fourth source but keep a cap");
        var slots = new GunnerFireSlots<Integer>(false, GunnerFireSlots.focusLimit(5));
        require(slots.claim(1, 100, gunner -> true) && slots.claim(2, 100, gunner -> true)
                        && slots.claim(3, 100, gunner -> true) && slots.claim(4, 100, gunner -> true),
                "A five-player raid should permit four simultaneous gunners on one target");
        require(!slots.claim(5, 100, gunner -> true), "Focus-fire protection must still cap the fourth extra source");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
