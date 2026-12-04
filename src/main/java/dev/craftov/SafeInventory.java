package dev.craftov;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.ModConfigSpec;
import top.theillusivec4.curios.common.inventory.container.CuriosContainer;

public final class SafeInventory implements Container {
    private static final int MAX_SLOTS = InventoryMenu.CRAFT_SLOT_COUNT;
    private static final int DEFAULT_SLOTS = MAX_SLOTS;
    private static final ModConfigSpec.Builder CONFIG = new ModConfigSpec.Builder();
    private static final ModConfigSpec.IntValue SLOTS = CONFIG
            .comment("Number of ender chest slots accessible from the player inventory.")
            .defineInRange("safeSlots", DEFAULT_SLOTS, 1, MAX_SLOTS);
    static final ModConfigSpec SPEC = CONFIG.build();

    private final Player owner;
    private final Container clientSlots;

    public SafeInventory(Player owner) {
        this.owner = owner;
        // Each menu has its own slot sync state on the client.
        clientSlots = owner.level().isClientSide() ? new SimpleContainer(MAX_SLOTS) : null;
    }

    public static boolean replacesCrafting(AbstractContainerMenu menu) {
        return menu instanceof InventoryMenu || menu instanceof CuriosContainer;
    }

    public Slot hiddenResult() {
        // Keep the original menu indices for armor, inventory, and Curios slots.
        return new SafeSlot(MAX_SLOTS, 154, 28);
    }

    public Slot slot(int index) {
        return new SafeSlot(index, 98 + index * 18, 25);
    }

    @Override
    public int getContainerSize() {
        return SPEC.isLoaded() ? SLOTS.get() : DEFAULT_SLOTS;
    }

    private boolean isOpenSlot(int index) {
        return index >= 0 && index < getContainerSize();
    }

    private Container contents() {
        // Vanilla assigns the old ender chest after constructing the respawned player's menu.
        return clientSlots != null ? clientSlots : owner.getEnderChestInventory();
    }

    @Override
    public boolean isEmpty() {
        for (int index = 0; index < getContainerSize(); index++) {
            if (!getItem(index).isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int index) {
        return isOpenSlot(index) ? contents().getItem(index) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int index, int count) {
        return isOpenSlot(index) ? contents().removeItem(index, count) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItemNoUpdate(int index) {
        return isOpenSlot(index) ? contents().removeItemNoUpdate(index) : ItemStack.EMPTY;
    }

    @Override
    public void setItem(int index, ItemStack stack) {
        // A slot can receive a sync update while the client is hiding it after a config change.
        boolean clientSlot = clientSlots != null && index >= 0 && index < MAX_SLOTS;
        if (clientSlot || isOpenSlot(index)) contents().setItem(index, stack);
    }

    @Override
    public void setChanged() {
        contents().setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return player == owner;
    }

    @Override
    public void clearContent() {
        for (int index = 0; index < getContainerSize(); index++) {
            removeItemNoUpdate(index);
        }
        setChanged();
    }

    private final class SafeSlot extends Slot {
        SafeSlot(int index, int x, int y) {
            super(SafeInventory.this, index, x, y);
        }

        @Override
        public boolean isActive() {
            return isOpenSlot(getSlotIndex());
        }

        @Override
        public boolean mayPickup(Player player) {
            return isActive() && stillValid(player);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return isActive();
        }
    }
}
