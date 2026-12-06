package dev.craftov.mixin;

import earth.terrarium.heracles.client.ui.quests.AbstractQuestsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = AbstractQuestsScreen.class, remap = false)
abstract class QuestGroupSidebarMixin {
    @Redirect(method = "initSidebar", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
    private MutableComponent craftov$localizedHeading(String heading) {
        return Component.translatable("quest.craftov.groups");
    }
}
