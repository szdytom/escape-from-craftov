package dev.craftov.mixin;

import com.mojang.datafixers.util.Pair;
import dev.craftov.QuestBook;
import earth.terrarium.heracles.client.components.quests.OffsetBounds;
import earth.terrarium.heracles.client.components.quests.QuestsWidget;
import earth.terrarium.heracles.client.handlers.ClientQuests;
import earth.terrarium.heracles.common.utils.ModUtils.QuestStatus;
import java.util.List;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = QuestsWidget.class, remap = false)
abstract class QuestTreeMixin {
    @Shadow @Final private String group;

    @ModifyVariable(method = "update", at = @At("HEAD"), argsOnly = true)
    private List<Pair<ClientQuests.QuestEntry, QuestStatus>> craftov$hideLockedSides(
            List<Pair<ClientQuests.QuestEntry, QuestStatus>> quests) {
        return quests.stream().filter(quest ->
                quest.getSecond() != QuestStatus.LOCKED || !QuestBook.isSideQuest(quest.getFirst().key())).toList();
    }

    @Redirect(method = "update", at = @At(value = "INVOKE",
            target = "Learth/terrarium/heracles/client/components/quests/OffsetBounds;center(IIII)V"))
    private void craftov$focusActiveQuests(OffsetBounds bounds, int minX, int minY, int maxX, int maxY,
                                           List<Pair<ClientQuests.QuestEntry, QuestStatus>> quests) {
        var activeQuests = quests.stream()
                .filter(quest -> quest.getSecond() == QuestStatus.IN_PROGRESS)
                .filter(quest -> QuestBook.isMainQuest(quest.getFirst().key()) || QuestBook.isSideQuest(quest.getFirst().key()))
                .toList();
        var backbone = activeQuests.stream().filter(quest -> !QuestBook.isSideBranch(quest.getFirst().key())).toList();
        var active = (backbone.isEmpty() ? activeQuests : backbone).stream()
                .map(quest -> quest.getFirst().value().display().position(group)).toList();
        if (active.isEmpty()) {
            bounds.center(minX, minY, maxX, maxY);
        } else {
            int x = active.stream().mapToInt(point -> point.x).sum() / active.size();
            int y = active.stream().mapToInt(point -> point.y).sum() / active.size();
            // Odyssey initializes the drag bounds after centering.
            bounds.setBounds();
            bounds.add(-x - bounds.x(), -y - bounds.y());
        }
    }
}
