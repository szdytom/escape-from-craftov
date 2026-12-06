package dev.craftov.mixin;

import dev.craftov.Craftov;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.CommonHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AnvilMenu.class)
abstract class AnvilMenuMixin extends ItemCombinerMenu {
    AnvilMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access) {
        super(type, id, inventory, access);
    }

    @Shadow
    public abstract int getCost();

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void craftov$allowIronOnlyRepair(Player player, boolean hasResult, CallbackInfoReturnable<Boolean> result) {
        if (hasResult && getCost() == 0 && Craftov.isAnvilRepairResult(inputSlots.getItem(AnvilMenu.INPUT_SLOT),
                inputSlots.getItem(AnvilMenu.ADDITIONAL_SLOT), resultSlots.getItem(0))) {
            result.setReturnValue(true);
        }
    }

    @Redirect(method = "onTake", at = @At(value = "INVOKE", target =
            "Lnet/neoforged/neoforge/common/CommonHooks;onAnvilRepair(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)F"))
    private float craftov$protectBaseAnvil(Player player, ItemStack output, ItemStack left, ItemStack right) {
        float breakChance = CommonHooks.onAnvilRepair(player, output, left, right);
        return access.evaluate(Craftov::permanentAnvil, false) ? 0 : breakChance;
    }
}
