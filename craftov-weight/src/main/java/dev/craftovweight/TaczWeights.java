package dev.craftovweight;

import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.GunProperties;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.resource.modifier.AttachmentPropertyManager;
import com.tacz.guns.resource.pojo.data.attachment.AttachmentData;
import com.tacz.guns.resource.pojo.data.attachment.Modifier;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.util.AttachmentDataUtils;
import java.util.ArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

final class TaczWeights {
    private static final AttachmentType[] ATTACHMENT_TYPES = AttachmentType.values();

    static long unitGrams(WeightRules rules, ItemStack stack, long itemGrams) {
        return switch (stack.getItem()) {
            case IGun gun -> gunGrams(rules, stack, gun);
            case IAmmo round -> rules.ammo().grams(round.getAmmoId(stack));
            case IAttachment attachment -> attachmentGrams(rules.attachments(), attachment.getAttachmentId(stack));
            case IAmmoBox box -> itemGrams + (long) Math.max(0, box.getAmmoCount(stack))
                    * rules.ammo().grams(box.getAmmoId(stack));
            default -> itemGrams;
        };
    }

    private static long gunGrams(WeightRules rules, ItemStack stack, IGun gun) {
        var id = gun.getGunId(stack);
        var index = TimelessAPI.getCommonGunIndex(id);
        if (index.isEmpty()) {
            long grams = rules.guns().grams(id);
            for (var type : ATTACHMENT_TYPES) {
                if (type == AttachmentType.NONE) continue;
                var attachment = gun.getAttachmentId(stack, type);
                if (!DefaultAssets.isEmptyAttachmentId(attachment)) {
                    grams += attachmentGrams(rules.attachments(), attachment);
                }
            }
            return grams;
        }

        var data = index.get().getGunData();
        Integer baseOverride = rules.guns().byId().get(id);
        double kilograms = baseOverride == null && rules.attachments().byId().isEmpty()
                ? AttachmentDataUtils.getWightWithAttachment(stack, data)
                : gunWeightWithOverrides(rules.attachments(), stack, gun, data, baseOverride);
        long grams = grams(kilograms, rules.guns().grams(id));
        long rounds = Math.max(0, gun.getCurrentAmmoCount(stack)) + (gun.hasBulletInBarrel(stack) ? 1L : 0L);
        return grams + rounds * rules.ammo().grams(data.getAmmoId());
    }

    private static double gunWeightWithOverrides(WeightRules.Weights attachments, ItemStack stack, IGun gun,
                                                 GunData gunData, Integer baseOverride) {
        double base = baseOverride == null ? gunData.getWeight() : baseOverride / 1000.0;
        var modifiers = new ArrayList<Modifier>();
        for (var type : ATTACHMENT_TYPES) {
            if (type == AttachmentType.NONE) continue;
            var id = gun.getAttachmentId(stack, type);
            if (DefaultAssets.isEmptyAttachmentId(id)) continue;

            Integer override = attachments.byId().get(id);
            if (override != null) {
                modifiers.add(addend(override / 1000.0));
                continue;
            }
            var attachment = gunData.getExclusiveAttachments().get(id);
            if (attachment == null) attachment = attachmentData(id);
            if (attachment != null) {
                var modifier = weightModifier(attachment);
                modifiers.add(modifier == null ? addend(attachment.getWeight()) : modifier);
            }
        }
        return AttachmentPropertyManager.eval(modifiers, base);
    }

    private static int attachmentGrams(WeightRules.Weights weights, ResourceLocation id) {
        int fallback = weights.grams(id);
        if (weights.byId().containsKey(id)) return fallback;
        var attachment = attachmentData(id);
        if (attachment == null) return fallback;
        double weight = attachment.getWeight();
        if (weight > 0) return grams(weight, fallback);
        var modifier = weightModifier(attachment);
        return modifier != null && modifier.getAddend() > 0 ? grams(modifier.getAddend(), fallback) : fallback;
    }

    private static AttachmentData attachmentData(ResourceLocation id) {
        return TimelessAPI.getCommonAttachmentIndex(id).map(index -> index.getData()).orElse(null);
    }

    private static Modifier weightModifier(AttachmentData attachment) {
        var property = attachment.getModifier().get(GunProperties.WEIGHT.name());
        return property != null && property.getValue() instanceof Modifier modifier ? modifier : null;
    }

    private static Modifier addend(double kilograms) {
        var modifier = new Modifier();
        modifier.setAddend(kilograms);
        return modifier;
    }

    private static int grams(double kilograms, int fallback) {
        if (!Double.isFinite(kilograms)) return fallback;
        return (int) Math.clamp(Math.round(kilograms * 1000.0), 0, Integer.MAX_VALUE);
    }
}
