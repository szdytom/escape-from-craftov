package dev.craftov.mixin;

import dev.craftov.QuestBook;
import earth.terrarium.heracles.api.quests.QuestDisplay;
import earth.terrarium.heracles.client.ui.quest.DescriptionQuestScreen;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = DescriptionQuestScreen.class, remap = false)
abstract class QuestOverviewMixin {
    @Redirect(method = "initContent", at = @At(value = "INVOKE",
            target = "Learth/terrarium/heracles/api/quests/QuestDisplay;description()Ljava/util/List;"))
    private List<String> craftov$localizedOverview(QuestDisplay display) {
        var screen = (DescriptionQuestScreen) (Object) this;
        return QuestBook.overview(screen.content().id(), display);
    }
}
