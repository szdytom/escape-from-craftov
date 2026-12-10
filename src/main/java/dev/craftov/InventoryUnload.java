package dev.craftov;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.tacz.guns.resource.index.CommonGunIndex;
import dev.searchablecrates.SearchableCrates;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

record InventoryUnload(int menuId, int slotId, ResourceLocation gunId) implements CustomPacketPayload {
    static final Type<InventoryUnload> TYPE = new Type<>(Craftov.id("inventory_unload"));
    private static final ResourceLocation CRATE_MENU = ResourceLocation.fromNamespaceAndPath(SearchableCrates.ID, "loot_crate");
    private static final StreamCodec<RegistryFriendlyByteBuf, InventoryUnload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, InventoryUnload::menuId,
            ByteBufCodecs.VAR_INT, InventoryUnload::slotId,
            ResourceLocation.STREAM_CODEC, InventoryUnload::gunId,
            InventoryUnload::new);

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(TYPE, CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player) request.unload(player);
        });
    }

    static boolean canUnloadFrom(AbstractContainerMenu menu, Slot slot, Player player) {
        if (slot == null || !slot.isActive() || slot.isFake() || !slot.mayPickup(player)) return false;
        var stack = slot.getItem();
        return !stack.isEmpty() && !TradePrices.isMenuIcon(stack)
                && (slot.container == player.getInventory() || slot.mayPlace(stack) && isStorage(menu));
    }

    static CommonGunIndex unloadIndex(ItemStack stack, AbstractGunItem gun) {
        if (gun.useInventoryAmmo(stack)) return null;
        return TimelessAPI.getCommonGunIndex(gun.getGunId(stack)).filter(CommonGunIndex::canUnloadAmmo).orElse(null);
    }

    private static boolean isStorage(AbstractContainerMenu menu) {
        if (menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu
                || menu instanceof DispenserMenu || menu instanceof HopperMenu) return true;
        try {
            return CRATE_MENU.equals(BuiltInRegistries.MENU.getKey(menu.getType()));
        } catch (UnsupportedOperationException ignored) {
            // Menus such as the player's inventory have no registered menu type.
            return false;
        }
    }

    private void unload(ServerPlayer player) {
        var menu = player.containerMenu;
        if (!player.isAlive() || player.isSpectator() || menu.containerId != menuId
                || !menu.stillValid(player) || !menu.getCarried().isEmpty()
                || slotId < 0 || slotId >= menu.slots.size()) return;

        var slot = menu.getSlot(slotId);
        if (!canUnloadFrom(menu, slot, player)) return;
        var stack = slot.getItem();
        if (!(stack.getItem() instanceof AbstractGunItem gun) || !gunId.equals(gun.getGunId(stack))) return;

        if (unloadIndex(stack, gun) == null) {
            player.displayClientMessage(Component.translatable("message.tacz.unload.unsupported"), true);
            return;
        }
        if (stack == player.getMainHandItem()) {
            var state = IGunOperator.fromLivingEntity(player).getDataHolder();
            if (state.reloadTimestamp >= 0 || state.reloadStateType.isReloading() || state.isBolting) {
                player.displayClientMessage(Component.translatable("message.tacz.unload.cannot"), true);
                return;
            }
        }

        int unloaded = slot.container == player.getInventory()
                ? gun.unloadAmmo(stack, player, true, -1)
                : ContainerAmmoReturn.unload(player, menu, slot, stack, gun);
        if (unloaded <= 0) return;
        slot.setChanged();
        menu.broadcastChanges();
        player.displayClientMessage(Component.translatable("message.craftov.inventory_unloaded", unloaded), true);
    }

    @Override
    public Type<InventoryUnload> type() {
        return TYPE;
    }
}
