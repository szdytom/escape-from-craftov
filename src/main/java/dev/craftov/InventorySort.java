package dev.craftov;

import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import dev.craftovweight.CraftovWeight;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.ToLongFunction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import top.theillusivec4.curios.common.inventory.container.CuriosContainer;

record InventorySort(int menuId, Order order) implements CustomPacketPayload {
    static final Type<InventorySort> TYPE = new Type<>(Craftov.id("inventory_sort"));
    private static final StreamCodec<RegistryFriendlyByteBuf, InventorySort> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, InventorySort::menuId,
            ByteBufCodecs.stringUtf8(8).map(Order::valueOf, Order::name), InventorySort::order,
            InventorySort::new);

    enum Order { WEIGHT, RARITY, VALUE }

    static void register(RegisterPayloadHandlersEvent event, RaidServer game) {
        var registrar = event.registrar("1").optional();
        registrar.playToServer(TYPE, CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player) request.sort(player, game, 0);
        });
        registrar.playToServer(WithLocks.TYPE, WithLocks.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                payload.request().sort(player, game, payload.lockedSlots());
            }
        });
    }

    static boolean canSort(Player player, AbstractContainerMenu menu) {
        return player.isAlive() && !player.isSpectator() && player.containerMenu == menu
                && menu.getCarried().isEmpty() && (menu == player.inventoryMenu
                || menu instanceof CuriosContainer curios && curios.player == player);
    }

    private void sort(ServerPlayer player, RaidServer game, int lockedSlots) {
        var menu = player.containerMenu;
        var prices = game.prices();
        if (prices == null || menu.containerId != menuId || !canSort(player, menu)
                || !menu.stillValid(player) || game.isDowned(player)) return;

        ToLongFunction<ItemStack> score = switch (order) {
            case WEIGHT -> stack -> CraftovWeight.stackWeightGrams(stack).orElseThrow();
            case RARITY -> stack -> stack.getRarity().ordinal();
            case VALUE -> stack -> BaseShop.canSell(stack) ? prices.salePrice(stack) * stack.getCount() : 0;
        };
        // Weight rules are loaded on server startup and kept on the server thread.
        if (order == Order.WEIGHT && CraftovWeight.stackWeightGrams(ItemStack.EMPTY).isEmpty()) return;
        if (sortBackpack(player.getInventory(), order, score, lockedSlots)) menu.broadcastChanges();
    }

    static int backpackSlotBit(int slot) {
        return 1 << (slot - Inventory.getSelectionSize());
    }

    static boolean sortBackpack(Inventory inventory, Order order, ToLongFunction<ItemStack> score, int lockedSlots) {
        int start = Inventory.getSelectionSize();
        var availableSlots = new ArrayList<Integer>(Inventory.INVENTORY_SIZE - start);
        var groups = new LinkedHashMap<ItemType, List<ItemStack>>();
        for (int slot = start; slot < Inventory.INVENTORY_SIZE; slot++) {
            if ((lockedSlots & backpackSlotBit(slot)) != 0) continue;
            availableSlots.add(slot);
            var stack = inventory.getItem(slot);
            if (!stack.isEmpty()) {
                var group = groups.computeIfAbsent(ItemType.of(stack), type -> new ArrayList<>());
                merge(group, stack, inventory.getMaxStackSize(stack));
            }
        }

        var ranked = new ArrayList<RankedGroup>(groups.size());
        for (var group : groups.values()) {
            long rank = 0;
            for (var stack : group) {
                long value = score.applyAsLong(stack);
                rank = order == Order.RARITY ? Math.max(rank, value) : rank + Math.min(Long.MAX_VALUE - rank, value);
            }
            group.sort(Comparator.comparing(stack -> stack.getCount() < inventory.getMaxStackSize(stack)));
            ranked.add(new RankedGroup(rank, group));
        }
        ranked.sort(Comparator.comparingLong(RankedGroup::score).reversed());

        var sorted = new ArrayList<ItemStack>(Inventory.INVENTORY_SIZE - start);
        for (var group : ranked) sorted.addAll(group.stacks());
        boolean changed = false;
        for (int index = 0; index < availableSlots.size(); index++) {
            int slot = availableSlots.get(index);
            var stack = index < sorted.size() ? sorted.get(index) : ItemStack.EMPTY;
            if (!ItemStack.matches(inventory.getItem(slot), stack)) {
                inventory.setItem(slot, stack);
                changed = true;
            }
        }
        if (changed) inventory.setChanged();
        return changed;
    }

    private static void merge(List<ItemStack> group, ItemStack stack, int limit) {
        int remaining = stack.getCount();
        // Preserve oversized stacks from commands or older rules without growing or splitting them.
        if (stack.isStackable() && remaining <= limit) {
            for (var existing : group) {
                if (existing.getCount() >= limit || !ItemStack.isSameItemSameComponents(existing, stack)) continue;
                int moved = Math.min(remaining, limit - existing.getCount());
                existing.grow(moved);
                remaining -= moved;
                if (remaining == 0) return;
            }
        }
        group.add(stack.copyWithCount(remaining));
    }

    record WithLocks(InventorySort request, int lockedSlots) implements CustomPacketPayload {
        static final Type<WithLocks> TYPE = new Type<>(Craftov.id("inventory_sort_with_locks"));
        private static final StreamCodec<RegistryFriendlyByteBuf, WithLocks> CODEC = StreamCodec.composite(
                InventorySort.CODEC, WithLocks::request,
                ByteBufCodecs.VAR_INT, WithLocks::lockedSlots,
                WithLocks::new);

        @Override
        public Type<WithLocks> type() {
            return TYPE;
        }
    }

    private record RankedGroup(long score, List<ItemStack> stacks) {}

    private record ItemType(ResourceLocation item, ResourceLocation variant, List<MobEffectInstance> customEffects) {
        private static ItemType of(ItemStack stack) {
            var item = BuiltInRegistries.ITEM.getKey(stack.getItem());
            var potion = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
            var variant = switch (stack.getItem()) {
                case IGun gun -> gun.getGunId(stack);
                case IAmmo ammo -> ammo.getAmmoId(stack);
                case IAmmoBox box -> box.getAmmoId(stack);
                case IAttachment attachment -> attachment.getAttachmentId(stack);
                default -> potion.potion().flatMap(Holder::unwrapKey).map(ResourceKey::location).orElse(null);
            };
            return new ItemType(item, variant, potion.customEffects());
        }
    }

    @Override
    public Type<InventorySort> type() {
        return TYPE;
    }
}
