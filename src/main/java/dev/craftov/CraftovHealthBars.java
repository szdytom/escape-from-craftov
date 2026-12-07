package dev.craftov;

import com.entropy.tacz_turrets.registry.EntityTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class CraftovHealthBars {
    private CraftovHealthBars() {}

    public static BossBarColor color(LivingEntity target, BossBarColor defaultColor) {
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null || target.level() != player.level()) return defaultColor;

        var dimension = target.level().dimension();
        if (target instanceof Player teammate && teammate != player && !teammate.isSpectator()) {
            if (dimension.equals(Level.OVERWORLD) && CraftovClient.hasTradePrices()) return BossBarColor.GREEN;
            for (var marker : RaidMapClient.players(client)) {
                if (!marker.dead() && marker.player().equals(teammate.getUUID())) return BossBarColor.GREEN;
            }
        }

        if (RaidDestination.isArena(dimension) && (target.getType() == EntityTypeRegistry.SENTRY.get()
                || target instanceof Enemy || target.getType().getCategory() == MobCategory.MONSTER)) {
            return BossBarColor.RED;
        }
        return defaultColor;
    }
}
