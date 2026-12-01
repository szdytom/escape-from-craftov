package dev.craftov.mixin;

import dev.craftov.Craftov;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BrewingStandBlockEntity.class)
abstract class BrewingStandMixin {
    @Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
    private static void craftov$requireManufacturingMenu(Level level, BlockPos pos, BlockState state,
                                                       BrewingStandBlockEntity stand, CallbackInfo callback) {
        if (Craftov.managesManufacturing(level.getServer())) callback.cancel();
    }
}
