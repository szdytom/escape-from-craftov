package dev.craftov.mixin;

import dev.craftov.QuestBook;
import earth.terrarium.heracles.client.ui.quests.GroupEntry;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = GroupEntry.class, remap = false)
abstract class QuestGroupEntryMixin {
    @Redirect(method = "renderWidget", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Font;width(Ljava/lang/String;)I"))
    private int craftov$localizedWidth(Font font, String group) {
        return font.width(QuestBook.groupTitle(group));
    }

    @Redirect(method = "renderWidget", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"),
            require = 2)
    private MutableComponent craftov$localizedGroup(String group) {
        return QuestBook.groupTitle(group);
    }
}
