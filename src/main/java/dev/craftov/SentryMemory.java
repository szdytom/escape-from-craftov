package dev.craftov;

import net.minecraft.world.phys.Vec3;

final class SentryMemory<T> {
    private final int windowTicks;
    private T target;
    private Vec3 position;
    private Vec3 aim;
    private long lastSeen = Long.MIN_VALUE;

    SentryMemory(int windowTicks) {
        this.windowTicks = windowTicks;
    }

    void seen(T target, Vec3 position, Vec3 aim, long now) {
        this.target = target;
        this.position = position;
        this.aim = aim;
        this.lastSeen = now;
    }

    void clear() {
        target = null;
        position = null;
        aim = null;
        lastSeen = Long.MIN_VALUE;
    }

    boolean active(long now) {
        return target != null && now - lastSeen <= windowTicks;
    }

    boolean matches(T other) {
        return target == other;
    }

    T target() {
        return target;
    }

    Vec3 position() {
        return position;
    }

    Vec3 aim() {
        return aim;
    }

    long lastSeen() {
        return lastSeen;
    }

    int windowTicks() {
        return windowTicks;
    }
}
