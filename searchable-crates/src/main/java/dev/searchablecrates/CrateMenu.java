package dev.searchablecrates;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

final class CrateMenu extends AbstractContainerMenu {
    private final SearchContents search;
    private final int searchTicks;
    private final Predicate<ServerPlayer> canOpen;
    private final int revision;
    private final int capacity;
    private final boolean lootBag;
    private final DataSlot revealed;
    private final DataSlot searchable;
    private final DataSlot progress;

    static void open(ServerPlayer player, SearchContents search, int searchTicks, Predicate<ServerPlayer> canOpen,
                     Component title, boolean lootBag) {
        int capacity = search.items.getContainerSize();
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, viewer) -> new CrateMenu(id, inventory, capacity, search, searchTicks, canOpen, lootBag), title),
                buffer -> {
                    buffer.writeBoolean(capacity == LootBag.LARGE_CAPACITY);
                    buffer.writeBoolean(lootBag);
                });
    }

    CrateMenu(int id, Inventory inventory, boolean large, boolean lootBag) {
        this(id, inventory, large ? LootBag.LARGE_CAPACITY : LootCrate.CAPACITY, null, 0, null, lootBag);
    }

    private CrateMenu(int id, Inventory inventory, int capacity, SearchContents search, int searchTicks,
                      Predicate<ServerPlayer> canOpen, boolean lootBag) {
        super(SearchableCrates.CRATE_MENU.get(), id);
        this.search = search;
        this.searchTicks = searchTicks;
        this.canOpen = canOpen;
        this.capacity = capacity;
        this.lootBag = lootBag;
        revision = search == null ? 0 : search.revision;
        revealed = searchData(() -> search.revealed);
        searchable = searchData(() -> search.searchable);
        progress = searchData(() -> search.progress());
        var contents = search == null ? new SimpleContainer(capacity) : search.items;
        for (int index = 0; index < capacity; index++) {
            addSlot(new Slot(contents, index, 8 + index % 9 * 18, 18 + index / 9 * 18) {
                @Override
                public ItemStack getItem() {
                    return search == null || accessible(getContainerSlot()) ? super.getItem() : ItemStack.EMPTY;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return accessible(getContainerSlot());
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return accessible(getContainerSlot());
                }
            });
        }
        int inventoryY = 30 + rows() * 18;
        for (int index = 0; index < 27; index++) {
            addSlot(new Slot(inventory, index + 9, 8 + index % 9 * 18, inventoryY + index / 9 * 18));
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, inventoryY + 58));
        }
    }

    int rows() {
        return capacity / 9;
    }

    boolean isLootBag() {
        return lootBag;
    }

    int revealed() {
        return revealed.get();
    }

    int searchable() {
        return searchable.get();
    }

    int progress() {
        return progress.get();
    }

    boolean isViewing(SearchContents contents) {
        return search == contents;
    }

    private DataSlot searchData(IntSupplier getter) {
        if (search == null) return addDataSlot(DataSlot.standalone());
        return addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return getter.getAsInt();
            }

            @Override
            public void set(int value) {
                // The server reads search state directly from the container.
            }
        });
    }

    private boolean accessible(int index) {
        return (index < revealed() || index >= searchable()) && (search == null || search.revision == revision);
    }

    static void tick(ServerTickEvent.Post event) {
        var viewersBySearch = new HashMap<SearchContents, List<ServerPlayer>>();
        for (var player : event.getServer().getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof CrateMenu menu && menu.stillValid(player)
                    && menu.revealed() < menu.searchable()) {
                viewersBySearch.computeIfAbsent(menu.search, ignored -> new ArrayList<>()).add(player);
            }
        }
        viewersBySearch.forEach((search, viewers) -> {
            double fastestTimeMultiplier = viewers.stream()
                    .mapToDouble(player -> player.getAttributeValue(SearchableCrates.SEARCH_TIME))
                    .min().orElseThrow();
            int searchTicks = ((CrateMenu) viewers.getFirst().containerMenu).searchTicks;
            var rarity = search.searchTick(searchTicks, fastestTimeMultiplier);
            if (rarity == null) return;
            for (var player : viewers) {
                var menu = player.containerMenu;
                menu.broadcastChanges();
                new CrateReveal(menu.containerId, rarity).sendTo(player);
            }
        });
    }

    @Override
    public boolean stillValid(Player player) {
        return search == null || player instanceof ServerPlayer serverPlayer
                && search.revision == revision && canOpen.test(serverPlayer);
    }

    @Override
    public void clicked(int slot, int button, ClickType click, Player player) {
        if (stillValid(player)) super.clicked(slot, button, click, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || !stillValid(player)) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack original = stack.copy();
        boolean moved = index < capacity
                ? moveItemStackTo(stack, capacity, slots.size(), true)
                : moveItemStackTo(stack, 0, capacity, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
