package dev.craftov.mixin;

import dev.craftov.Craftov;
import earth.terrarium.heracles.common.utils.ModUtils;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ModUtils.class, remap = false)
abstract class QuestStatusesMixin {
    @Inject(method = "getQuests", at = @At("RETURN"))
    private static void craftov$applyStatuses(ServerPlayer player,
                                              CallbackInfoReturnable<Map<String, ModUtils.QuestStatus>> result) {
        Craftov.applyQuestStatuses(player, result.getReturnValue());
    }
}
