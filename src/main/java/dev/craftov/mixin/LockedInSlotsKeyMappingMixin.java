package dev.craftov.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import fuzs.puzzleslib.api.client.key.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "fuzs.lockedinslots.client.handler.NoSlotInteractionHandler", remap = false)
abstract class LockedInSlotsKeyMappingMixin {
    @Redirect(method = "<clinit>", at = @At(value = "INVOKE", target =
            "Lfuzs/puzzleslib/api/client/key/v1/KeyMappingHelper;registerUnboundKeyMapping(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/KeyMapping;"))
    private static KeyMapping craftov$lockSlotDefault(ResourceLocation id) {
        return KeyMappingHelper.registerKeyMapping(id, InputConstants.KEY_J);
    }
}
