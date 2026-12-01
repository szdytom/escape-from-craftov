package dev.craftovweight;

import net.minecraft.server.level.ServerPlayer;

public final class WeightHunger {
    private double exhaustionPerBlock;

    static void update(ServerPlayer player, double rate) {
        player.getData(WeightContent.HUNGER).exhaustionPerBlock = rate;
    }

    public static void onMove(ServerPlayer player, double x, double y, double z) {
        if (!WeightMovement.appliesTo(player) || player.isPassenger() || player.getAbilities().flying
                || player.isFallFlying()) return;
        double rate = player.getData(WeightContent.HUNGER).exhaustionPerBlock;
        if (rate == 0) return;
        double vertical = player.isInWater() ? y : player.onClimbable() ? Math.max(0, y) : 0;
        double distance = Math.sqrt(x * x + vertical * vertical + z * z);
        if (distance >= 0.01) player.causeFoodExhaustion((float) (rate * distance));
    }
}
