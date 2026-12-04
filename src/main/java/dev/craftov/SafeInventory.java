package dev.craftov;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import top.theillusivec4.curios.common.inventory.container.CuriosContainer;

public final class SafeInventory implements Container {
    private static final int MAX_SLOTS = InventoryMenu.CRAFT_SLOT_COUNT;
    private static final int DEFAULT_SLOTS = 1;
    private static final ModConfigSpec.Builder CONFIG = new ModConfigSpec.Builder();
    private static final ModConfigSpec.IntValue BASE_SLOTS = CONFIG
            .comment("Safe slots available before personal training. Each upgrade adds one slot, up to four total.")
            .defineInRange("baseSafeSlots", DEFAULT_SLOTS, 1, MAX_SLOTS);
    static final ModConfigSpec SPEC = CONFIG.build();

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Craftov.ID);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> TRAINING_LEVEL =
            ATTACHMENTS.register("safe_training", () -> AttachmentType.builder(() -> 0)
                    .sync((holder, recipient) -> holder == recipient, ByteBufCodecs.VAR_INT)
                    .build());

    private final Player owner;
    private final Container clientSlots;

    public SafeInventory(Player owner) {
        this.owner = owner;
        // Each menu has its own slot sync state on the client.
        clientSlots = owner.level().isClientSide() ? new SimpleContainer(MAX_SLOTS) : null;
    }

    static void register(IEventBus bus) {
        ATTACHMENTS.register(bus);
    }

    static void updateTraining(ServerPlayer player, int level) {
        if (trainingLevel(player) == level) return;
        player.setData(TRAINING_LEVEL, level);
        if (replacesCrafting(player.containerMenu)) player.containerMenu.broadcastChanges();
    }

    private static int trainingLevel(Player player) {
        Integer level = player.getExistingDataOrNull(TRAINING_LEVEL);
        return level == null ? 0 : level;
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
        return capacity(trainingLevel(owner));
    }

    static int capacity(int trainingLevel) {
        int baseSlots = SPEC.isLoaded() ? BASE_SLOTS.get() : DEFAULT_SLOTS;
        return Math.min(baseSlots + trainingLevel, MAX_SLOTS);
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
        // Slot contents can arrive before the client knows its unlocked capacity.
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
