package dev.craftov;

import com.tacz.guns.api.GunProperties;
import com.tacz.guns.api.event.common.AttachmentPropertyEvent;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.resource.modifier.AttachmentPropertyManager;
import com.tacz.guns.resource.pojo.data.gun.InaccuracyType;
import java.util.EnumMap;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.LogicalSide;
import top.theillusivec4.curios.api.event.CurioChangeEvent;

final class OrnamentGuns {
    record Bonuses(int aim, int spread, int range) {}

    static Bonuses bonuses(Player player) {
        return new Bonuses(
                Ornaments.value(player, Ornaments.Effect.AIM),
                Ornaments.value(player, Ornaments.Effect.SPREAD),
                Ornaments.value(player, Ornaments.Effect.RANGE));
    }

    static void refresh(Player player) {
        AttachmentPropertyManager.postChangeEvent(player, player.getMainHandItem());
    }

    static void changed(CurioChangeEvent event) {
        if (Ornaments.SLOT.equals(event.getIdentifier()) && event.getEntity() instanceof Player player) refresh(player);
    }

    static void gunProperties(AttachmentPropertyEvent event) {
        if (!(event.getShooter() instanceof Player player)) return;
        Bonuses bonuses = bonuses(player);
        var cache = event.getCacheProperty();

        if (bonuses.aim > 0) {
            Float aimTime = cache.getCache(GunProperties.ADS_TIME);
            if (aimTime != null) cache.setCache(GunProperties.ADS_TIME, aimTime * (1 - bonuses.aim / 100F));
        }
        boolean worn = GunDurability.worn(event.getGunItem());
        if (bonuses.spread > 0 || worn) {
            var source = cache.getCache(GunProperties.INACCURACY);
            if (source != null) {
                var adjusted = new EnumMap<InaccuracyType, Float>(InaccuracyType.class);
                source.forEach((type, spread) -> {
                    boolean aiming = type == InaccuracyType.AIM;
                    float withOrnaments = aiming ? spread : spread * (1 - bonuses.spread / 100F);
                    int penalty = aiming ? GunDurability.AIM_SPREAD_PENALTY : GunDurability.HIP_SPREAD_PENALTY;
                    adjusted.put(type, worn ? withOrnaments * (1 + penalty / 100F) : withOrnaments);
                });
                cache.setCache(GunProperties.INACCURACY, adjusted);
            }
        }
        if (bonuses.range > 0) {
            Float range = cache.getCache(GunProperties.EFFECTIVE_RANGE);
            if (range == null || range <= 0 || range >= Integer.MAX_VALUE) return;
            float adjusted = range * (1 + bonuses.range / 100F);
            var damage = cache.getCache(GunProperties.DAMAGE);
            if (damage != null && damage.size() > 1) {
                float next = damage.get(1).getDistance();
                if (next > range) adjusted = Math.min(adjusted, Math.nextDown(next));
            }
            cache.setCache(GunProperties.EFFECTIVE_RANGE, adjusted);
        }
    }

    static void headshot(EntityHurtByGunEvent.Pre event) {
        if (event.getLogicalSide() != LogicalSide.SERVER || !event.isHeadShot()
                || !(event.getAttacker() instanceof Player player) || !(event.getHurtEntity() instanceof YardGunner)
                || !RaidDestination.isArena(player.level().dimension())) return;
        int value = Ornaments.value(player, Ornaments.Effect.HEADSHOT);
        if (value > 0) event.setHeadshotMultiplier(event.getHeadshotMultiplier() * (1 + value / 100F));
    }
}
