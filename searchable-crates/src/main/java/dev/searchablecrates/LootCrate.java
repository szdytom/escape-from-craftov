package dev.searchablecrates;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

public final class LootCrate extends BlockEntity {
    public static final int CAPACITY = 27;
    private static final int DEFAULT_SEARCH_TICKS = 14;
    private static final int BARREL_SEARCH_TICKS = 8;
    private final SimpleContainer items = new SimpleContainer(CAPACITY);
    private ResourceKey<LootTable> lootTable;
    private long seed;
    private int searchTicks;
    private Component name;
    private int searchable;
    private int revealed;
    private double searchProgress;
    private int revision;

    LootCrate(BlockPos pos, BlockState state) {
        super(SearchableCrates.CRATE_ENTITY.get(), pos, state);
        searchTicks = defaultSearchTicks();
        items.addListener(ignored -> setChanged());
    }

    /** Replaces this crate's loot with up to 27 stacks in search order. Call on the server thread. */
    public void setLoot(List<ItemStack> stacks, Component name) {
        if (stacks.size() > CAPACITY) throw new IllegalArgumentException("Too many loot stacks");
        items.clearContent();
        for (int i = 0; i < stacks.size(); i++) items.setItem(i, stacks.get(i).copy());
        lootTable = null;
        seed = 0L;
        searchable = lootSlotCount();
        revealed = 0;
        searchProgress = 0;
        revision++;
        this.name = name;
        setChanged();
    }

    void open(ServerPlayer player) {
        if (!(level instanceof ServerLevel serverLevel) || !canOpen(player)) return;
        if (lootTable != null) {
            var context = new LootParams.Builder(serverLevel).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition))
                    .create(LootContextParamSets.CHEST);
            var loot = serverLevel.getServer().reloadableRegistries().getLootTable(lootTable).getRandomItems(context, seed);
            setLoot(loot.stream().limit(CAPACITY).toList(), name);
        }
        Component title = name == null ? getBlockState().getBlock().getName() : name;
        player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> new CrateMenu(id, inventory, this), title));
    }

    private int lootSlotCount() {
        for (int i = CAPACITY - 1; i >= 0; i--) {
            if (!items.getItem(i).isEmpty()) return i + 1;
        }
        return 0;
    }

    SimpleContainer items() {
        return items;
    }

    private int defaultSearchTicks() {
        return getBlockState().getBlock() instanceof LootBarrelBlock ? BARREL_SEARCH_TICKS : DEFAULT_SEARCH_TICKS;
    }

    int searchable() {
        return searchable;
    }

    int revealed() {
        return revealed;
    }

    int progress() {
        return (int) (100 * searchProgress);
    }

    int revision() {
        return revision;
    }

    Rarity searchTick(double playerTimeMultiplier) {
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
        // Repeated additions can end just below 1 even after a full slot's worth of ticks.
        boolean finished = searchProgress >= 1 - 1e-9;
        if (finished) {
            revealed++;
            searchProgress = 0;
        }
        setChanged();
        return finished ? rarity : null;
    }

    boolean canOpen(ServerPlayer player) {
        return !isRemoved() && level == player.serverLevel() && !player.isSpectator()
                && player.canInteractWithBlock(worldPosition, 1);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        var table = tag.contains("LootTable", Tag.TAG_STRING) ? ResourceLocation.tryParse(tag.getString("LootTable")) : null;
        lootTable = table == null ? null : ResourceKey.create(Registries.LOOT_TABLE, table);
        seed = tag.getLong("LootTableSeed");
        searchTicks = tag.contains("SearchTicks", Tag.TAG_ANY_NUMERIC)
                ? Mth.clamp(tag.getInt("SearchTicks"), 1, 200) : defaultSearchTicks();
        String customName = tag.getString("CustomName");
        name = customName.isBlank() ? null : parseCustomNameSafe(customName, registries);
        for (int i = 0; i < CAPACITY; i++) items.getItems().set(i, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items.getItems(), registries);
        // Legacy crates only stored their items, including any deposits.
        searchable = tag.contains("SearchableSlots", Tag.TAG_ANY_NUMERIC)
                ? Mth.clamp(tag.getInt("SearchableSlots"), 0, CAPACITY) : lootSlotCount();
        revealed = Mth.clamp(tag.getInt("RevealedSlots"), 0, searchable);
        double savedProgress = tag.getDouble("SearchProgress");
        searchProgress = revealed < searchable && savedProgress >= 0 && savedProgress < 1 ? savedProgress : 0;
        revision++;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (lootTable != null) {
            tag.putString("LootTable", lootTable.location().toString());
            tag.putLong("LootTableSeed", seed);
        }
        tag.putInt("SearchTicks", searchTicks);
        tag.putInt("SearchableSlots", searchable);
        tag.putInt("RevealedSlots", revealed);
        tag.putDouble("SearchProgress", searchProgress);
        if (name != null) tag.putString("CustomName", Component.Serializer.toJson(name, registries));
        ContainerHelper.saveAllItems(tag, items.getItems(), registries);
    }
}
