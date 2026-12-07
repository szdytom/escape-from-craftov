package dev.searchablecrates;

import java.util.Collections;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

final class SearchContents {
    static final int DEFAULT_SEARCH_TICKS = 14;

    final SimpleContainer items;
    int searchable;
    int revealed;
    int revision;
    private final Runnable onItemRevealed;
    private double searchProgress;

    SearchContents(int capacity) {
        this(capacity, null);
    }

    SearchContents(int capacity, Runnable onItemRevealed) {
        items = new SimpleContainer(capacity);
        this.onItemRevealed = onItemRevealed;
    }

    void replace(List<ItemStack> stacks) {
        if (stacks.size() > items.getContainerSize()) throw new IllegalArgumentException("Too many loot stacks");
        items.clearContent();
        for (int i = 0; i < stacks.size(); i++) items.setItem(i, stacks.get(i).copy());
        searchable = lootSlotCount();
        revealed = 0;
        searchProgress = 0;
        revision++;
        items.setChanged();
    }

    int progress() {
        return (int) (100 * searchProgress);
    }

    Rarity searchTick(int searchTicks, double playerTimeMultiplier) {
        if (revealed >= searchable) return null;
        ItemStack stack = items.getItem(revealed);
        Rarity rarity = stack.isEmpty() ? null : stack.getRarity();
        double rarityMultiplier = switch (rarity) {
            case COMMON -> 0.75;
            case RARE -> 1.5;
            case EPIC -> 2.25;
            case null, default -> 1.0;
        };
        long duration = Math.max(1, Math.round(searchTicks * rarityMultiplier * playerTimeMultiplier));
        searchProgress += 1.0 / duration;
        // Repeated additions can end just below 1 after a full slot's worth of ticks.
        boolean finished = searchProgress >= 1 - 1e-9;
        if (finished) {
            revealed++;
            searchProgress = 0;
            if (rarity != null && onItemRevealed != null) onItemRevealed.run();
        }
        items.setChanged();
        return finished ? rarity : null;
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        Collections.fill(items.getItems(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items.getItems(), registries);
        // Legacy crates only stored their items, including any deposits.
        searchable = tag.contains("SearchableSlots", Tag.TAG_ANY_NUMERIC)
                ? Mth.clamp(tag.getInt("SearchableSlots"), 0, items.getContainerSize()) : lootSlotCount();
        revealed = Mth.clamp(tag.getInt("RevealedSlots"), 0, searchable);
        double savedProgress = tag.getDouble("SearchProgress");
        searchProgress = revealed < searchable && savedProgress >= 0 && savedProgress < 1 ? savedProgress : 0;
        revision++;
    }

    void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("SearchableSlots", searchable);
        tag.putInt("RevealedSlots", revealed);
        tag.putDouble("SearchProgress", searchProgress);
        ContainerHelper.saveAllItems(tag, items.getItems(), registries);
    }

    int lootSlotCount() {
        for (int i = items.getContainerSize() - 1; i >= 0; i--) {
            if (!items.getItem(i).isEmpty()) return i + 1;
        }
        return 0;
    }
}
