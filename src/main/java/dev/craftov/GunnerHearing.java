package dev.craftov;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

final class GunnerHearing {
    private static final int WALL_LOSS = 7;
    private static final int COMBAT_PRIORITY_TICKS = 24;
    private static final int REDIRECT_TICKS = 24;

    enum Sound {
        CROUCH(12, 60, 28),
        WALK(30, 125, 50),
        SPRINT(48, 180, 65),
        LAND(38, 150, 58),
        EAT(26, 140, 55),
        DRINK(22, 130, 52),
        DRAW(22, 100, 48),
        RELOAD(36, 175, 68);

        final int range;
        final int memory;
        final int alert;

        Sound(int range, int memory, int alert) {
            this.range = range;
            this.memory = memory;
            this.alert = alert;
        }

        double rangeFor(int gunshotHearing) {
            return range * (1 + (gunshotHearing - 49) / 100.0);
        }

        boolean investigates(double strength) {
            return strength >= (this == CROUCH || this == DRAW ? 8 : 4);
        }
    }

    record Contact(UUID source, Vec3 point, boolean investigate, double strength, int heardAt, int expiresAt) {
        boolean active(int tick) {
            return tick < expiresAt;
        }

        boolean replaceableBy(UUID nextSource, double nextStrength, int tick) {
            return !active(tick) || source.equals(nextSource) || tick - heardAt >= REDIRECT_TICKS
                    || nextStrength >= strength + 6;
        }

        boolean canFollow(int tick, boolean trackingCombat, int lastCombatAt) {
            return active(tick) && (!trackingCombat
                    || (heardAt > lastCombatAt && tick - lastCombatAt >= COMBAT_PRIORITY_TICKS));
        }
    }

    static int firstConsumptionSoundTick(int itemDuration, int startingTicks) {
        // The item plays its first use sound after 7/32 of its base duration, on a multiple of four.
        int eligible = itemDuration - itemDuration * 7 / 32 - 1;
        return Math.max(1, Math.min(eligible, startingTicks) / 4 * 4);
    }

    static double strength(BlockGetter level, Vec3 origin, Vec3 listener, double range) {
        double remaining = range - listener.subtract(origin).multiply(1, 1.5, 1).length();
        if (remaining < 0) return remaining;
        // Charge for each solid block the sound crosses. Openings carry sound without this loss.
        var budget = new double[] {remaining};
        return BlockGetter.traverseBlocks(origin, listener, level, (world, pos) -> {
            if (world instanceof ServerLevel server && !server.hasChunkAt(pos)) return -1.0;
            var state = world.getBlockState(pos);
            if (!state.isAir() && state.getCollisionShape(world, pos).clip(origin, listener, pos) != null) {
                budget[0] -= WALL_LOSS;
                if (budget[0] < 0) return budget[0];
            }
            return null;
        }, world -> budget[0]);
    }

    static final class Footsteps {
        private Vec3 previous;
        private int lastTick;
        private boolean grounded;
        private double distance;
        private double airborneHigh;

        Sound sample(Vec3 point, int tick, boolean onGround, boolean crouching, boolean sprinting) {
            Vec3 from = previous;
            boolean wasGrounded = grounded;
            boolean consecutive = lastTick + 1 == tick;
            previous = point;
            lastTick = tick;
            grounded = onGround;
            if (from == null || !consecutive || from.distanceToSqr(point) > 3 * 3) {
                distance = 0;
                airborneHigh = point.y;
                return null;
            }
            if (!onGround) {
                distance = 0;
                airborneHigh = wasGrounded ? Math.max(from.y, point.y) : Math.max(airborneHigh, point.y);
                return null;
            }
            if (!wasGrounded) return airborneHigh - point.y >= 1.1 ? Sound.LAND : null;
            distance += point.subtract(from).horizontalDistance();
            boolean running = sprinting && !crouching;
            if (distance < (running ? 2.1 : 1.65)) return null;
            distance = 0;
            if (running) return Sound.SPRINT;
            return crouching ? Sound.CROUCH : Sound.WALK;
        }
    }

    private GunnerHearing() {}
}
