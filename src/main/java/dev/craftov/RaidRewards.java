package dev.craftov;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

final class RaidRewards {
    static final String SNOW_CLAIM = "snow_requisition_issued";
    static final String BYPASS_RECIPE = "sentry_bypass";
    private static final String SELECTION = "craftov_requisition_selection";

    static final class Liner extends Item implements ICurioItem {
        Liner(Properties properties) { super(properties); }

        @Override
        public boolean canEquip(SlotContext context, ItemStack stack) {
            if (!Ornaments.SLOT.equals(context.identifier()) || context.cosmetic()) return false;
            var equipment = Ornaments.equipment(context.entity());
            if (equipment == null) return false;
            for (int slot = 0; slot < equipment.getSlots(); slot++) {
                if (slot != context.index() && equipment.getStackInSlot(slot).is(this)) return false;
            }
            return true;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("item.craftov.ballistic_liner.hint"));
        }
    }

    static final class Voucher extends Item {
        private final boolean snow;

        Voucher(Properties properties, boolean snow) {
            super(properties);
            this.snow = snow;
        }

        void redeem(ServerPlayer player, ItemStack voucher) {
            int option = selection(voucher);
            if (player.isShiftKeyDown()) {
                int next = (option + 1) % (snow ? 2 : 4);
                CustomData.update(DataComponents.CUSTOM_DATA, voucher, tag -> tag.putInt(SELECTION, next));
                player.displayClientMessage(label(next), true);
                return;
            }
            voucher.shrink(1);
            if (snow && option == 0) {
                player.getInventory().placeItemBackInInventory(new ItemStack(Craftov.BALLISTIC_LINER.get()));
            } else if (snow) {
                give(player, RaidConfig.Kind.GUN, "spr15hb", 1);
                give(player, RaidConfig.Kind.AMMO, "556x45", 36);
            } else {
                switch (option) {
                    case 0 -> give(player, RaidConfig.Kind.AMMO, "45acp", 48);
                    case 1 -> give(player, RaidConfig.Kind.AMMO, "762x39", 32);
                    case 2 -> give(player, RaidConfig.Kind.AMMO, "556x45", 36);
                    case 3 -> give(player, RaidConfig.Kind.AMMO, "30_06", 10);
                    default -> throw new IllegalStateException("Invalid requisition option " + option);
                }
            }
        }

        private int selection(ItemStack stack) {
            return Math.clamp(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                    .copyTag().getInt(SELECTION), 0, snow ? 1 : 3);
        }

        private Component label(int option) {
            return Component.translatable(getDescriptionId() + ".selection." + option);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(label(selection(stack)));
            tooltip.add(Component.translatable("item.craftov.requisition.hint"));
        }
    }

    private static void give(ServerPlayer player, RaidConfig.Kind kind, String id, int count) {
        var stack = new RaidConfig.Stack(kind, ResourceLocation.fromNamespaceAndPath("tacz", id), count).create();
        player.getInventory().placeItemBackInInventory(stack);
    }

    private RaidRewards() {}
}
