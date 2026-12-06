package dev.craftov;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.EffectCures;

final class RaidTotem {
    record Hold(boolean held) implements CustomPacketPayload {
        static final Type<Hold> TYPE = new Type<>(Craftov.id("raid_totem_hold"));
        static final StreamCodec<FriendlyByteBuf, Hold> CODEC =
                ByteBufCodecs.BOOL.map(Hold::new, Hold::held).cast();

        @Override
        public Type<Hold> type() {
            return TYPE;
        }
    }

    static ItemStack find(Inventory inventory) {
        ItemStack offhand = inventory.getItem(Inventory.SLOT_OFFHAND);
        if (offhand.is(Items.TOTEM_OF_UNDYING)) return offhand;
        for (ItemStack stack : inventory.items) {
            if (stack.is(Items.TOTEM_OF_UNDYING)) return stack;
        }
        return ItemStack.EMPTY;
    }

    static void consume(ServerPlayer player, ItemStack totem) {
        ItemStack used = totem.copyWithCount(1);
        totem.shrink(1);
        player.getInventory().setChanged();
        player.awardStat(Stats.ITEM_USED.get(Items.TOTEM_OF_UNDYING));
        CriteriaTriggers.USED_TOTEM.trigger(player, used);
        player.gameEvent(GameEvent.ITEM_INTERACT_FINISH);
        player.removeEffectsCuredBy(EffectCures.PROTECTED_BY_TOTEM);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
        player.serverLevel().broadcastEntityEvent(player, EntityEvent.TALISMAN_ACTIVATE);
    }
}
