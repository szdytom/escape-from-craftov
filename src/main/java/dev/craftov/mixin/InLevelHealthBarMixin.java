package dev.craftov.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fuzs.healthbars.config.ClientConfig;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "fuzs.healthbars.client.handler.InLevelRenderingHandler", remap = false)
abstract class InLevelHealthBarMixin {
    @WrapOperation(method = "onRenderNameTag", at = @At(value = "INVOKE", target =
            "Lfuzs/healthbars/config/ClientConfig;isEntityAllowed(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private static boolean craftov$onlyPlayers(ClientConfig config, LivingEntity target, Operation<Boolean> original) {
        return target instanceof Player && original.call(config, target);
    }
}
