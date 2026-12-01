package dev.craftov.mixin;

import dev.craftov.QuestBook;
import earth.terrarium.heracles.client.handlers.ClientQuests;
import java.util.Optional;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "earth.terrarium.heracles.common.network.packets.pinned.SyncPinnedQuestsPacket$Type", remap = false)
abstract class PinnedQuestDecodeMixin {
    @Redirect(method = "decode(Lnet/minecraft/network/RegistryFriendlyByteBuf;)Learth/terrarium/heracles/common/network/packets/pinned/SyncPinnedQuestsPacket;",
            at = @At(value = "INVOKE",
                    target = "Learth/terrarium/heracles/client/handlers/ClientQuests;get(Ljava/lang/String;)Ljava/util/Optional;"))
    private Optional<ClientQuests.QuestEntry> craftov$findQuest(String id) {
        // Odyssey decodes pinned progress before the main thread can install the quest list on login.
        return ClientQuests.get(id).or(() -> Optional.ofNullable(QuestBook.definition(id))
                .map(quest -> new ClientQuests.QuestEntry(id, quest)));
    }
}
