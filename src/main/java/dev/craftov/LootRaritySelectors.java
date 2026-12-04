package dev.craftov;

import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import dev.craftovrarity.RarityOverrider;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;

final class LootRaritySelectors {
    private LootRaritySelectors() {}

    static void register() {
        RarityOverrider.registerSelector(Craftov.id("gun"), stack ->
                stack.getItem() instanceof IGun gun ? gun.getGunId(stack) : null);
        RarityOverrider.registerSelector(Craftov.id("ammo"), stack ->
                stack.getItem() instanceof IAmmo ammo ? ammo.getAmmoId(stack) : null);
        RarityOverrider.registerSelector(Craftov.id("attachment"), stack ->
                stack.getItem() instanceof IAttachment attachment ? attachment.getAttachmentId(stack) : null);
        RarityOverrider.registerSelector(Craftov.id("potion"), stack -> {
            if (!stack.is(Items.POTION) && !stack.is(Items.SPLASH_POTION) && !stack.is(Items.LINGERING_POTION)) {
                return null;
            }
            return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).potion()
                    .flatMap(Holder::unwrapKey).map(key -> key.location()).orElse(null);
        });
        RarityOverrider.registerSelector(Craftov.id("recipe_book"), stack -> {
            if (!(stack.getItem() instanceof ManufacturingBook)) return null;
            var recipes = stack.get(DataComponents.RECIPES);
            return recipes != null && recipes.size() == 1 ? recipes.getFirst() : null;
        });
        RarityOverrider.registerSelector(Craftov.id("ornament"), Ornaments::rarityVariant);
        var taskItem = Craftov.id("field_document");
        RarityOverrider.registerSelector(Craftov.id("task_item"), stack ->
                FieldOperations.isDocument(stack) ? taskItem : null);
    }
}
