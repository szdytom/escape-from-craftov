package dev.craftov;

import com.tacz.guns.api.GunProperties;
import com.tacz.guns.api.event.common.AttachmentPropertyEvent;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.resource.modifier.AttachmentPropertyManager;
import com.tacz.guns.resource.pojo.data.gun.InaccuracyType;
import java.util.EnumMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import top.theillusivec4.curios.api.event.CurioChangeEvent;

final class OrnamentGuns {
    private static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(Registries.ATTRIBUTE, Craftov.ID);
    private static final DeferredHolder<Attribute, Attribute> SPREAD_REDUCTION =
            ATTRIBUTES.register("spread_training_reduction", () -> new RangedAttribute(
                    "attribute.name.craftov.spread_training_reduction", 0, 0, 1).setSyncable(true));
    private static final ResourceLocation SPREAD_TRAINING = Craftov.id("training_spread");

    record Bonuses(int aim, int spread, int range, int aimedSpread, float spreadTraining) {}

    static void register(IEventBus modBus) {
        ATTRIBUTES.register(modBus);
        modBus.addListener((EntityAttributeModificationEvent event) -> event.add(EntityType.PLAYER, SPREAD_REDUCTION));
    }

    static Bonuses bonuses(Player player) {
        return new Bonuses(
                Ornaments.value(player, Ornaments.Effect.AIM),
                Ornaments.value(player, Ornaments.Effect.SPREAD),
                Ornaments.value(player, Ornaments.Effect.RANGE),
                Ornaments.aimedValue(player, Ornaments.Effect.SPREAD),
                (float) player.getAttributeValue(SPREAD_REDUCTION));
    }

    static void setSpreadTraining(Player player, int level) {
        var reduction = player.getAttribute(SPREAD_REDUCTION);
        double previous = reduction.getValue();
        if (level > 0) {
            reduction.addOrUpdateTransientModifier(new AttributeModifier(
                    SPREAD_TRAINING, 0.06 * level, AttributeModifier.Operation.ADD_VALUE));
        } else {
            reduction.removeModifier(SPREAD_TRAINING);
        }
        if (previous != reduction.getValue()) refresh(player);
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
        if (bonuses.spread > 0 || bonuses.spreadTraining > 0 || worn) {
            var source = cache.getCache(GunProperties.INACCURACY);
            if (source != null) {
                var adjusted = new EnumMap<InaccuracyType, Float>(InaccuracyType.class);
                source.forEach((type, spread) -> {
                    adjusted.put(type, spread * spreadMultiplier(type == InaccuracyType.AIM,
                            bonuses.spread, bonuses.aimedSpread, bonuses.spreadTraining, worn));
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

    static float spreadMultiplier(boolean aiming, int ornamentPercent, int aimedPercent,
                                 float trainingReduction, boolean worn) {
        float training = 1 - (aiming ? trainingReduction / 2 : trainingReduction);
        float ornament = aiming ? 1 - aimedPercent / 100F : 1 - ornamentPercent / 100F;
        int wearPenalty = aiming ? GunDurability.AIM_SPREAD_PENALTY : GunDurability.HIP_SPREAD_PENALTY;
        return training * ornament * (worn ? 1 + wearPenalty / 100F : 1);
    }

    static void headshot(EntityHurtByGunEvent.Pre event) {
        if (event.getLogicalSide() != LogicalSide.SERVER || !event.isHeadShot()
                || !(event.getAttacker() instanceof Player player) || !(event.getHurtEntity() instanceof YardGunner)
                || !RaidDestination.isArena(player.level().dimension())) return;
        int value = Ornaments.value(player, Ornaments.Effect.HEADSHOT);
        if (value > 0) event.setHeadshotMultiplier(event.getHeadshotMultiplier() * (1 + value / 100F));
    }
}
