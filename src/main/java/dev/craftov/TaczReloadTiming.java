package dev.craftov;

import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.event.common.GunReloadEvent;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import net.minecraft.world.entity.player.Player;

public interface TaczReloadTiming {
    double craftov$reloadTimeMultiplier();

    void craftov$setReloadTimeMultiplier(double multiplier);

    static double multiplier(ShooterDataHolder data) {
        return ((TaczReloadTiming) data).craftov$reloadTimeMultiplier();
    }

    static void capture(GunReloadEvent event) {
        if (event.getEntity() instanceof Player player) {
            var data = IGunOperator.fromLivingEntity(player).getDataHolder();
            ((TaczReloadTiming) data).craftov$setReloadTimeMultiplier(Ornaments.reloadTimeMultiplier(player));
        }
    }
}
