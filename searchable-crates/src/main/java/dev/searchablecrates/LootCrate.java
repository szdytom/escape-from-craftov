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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

public final class LootCrate extends BlockEntity {
    public static final int CAPACITY = 27;
    private static final int BARREL_SEARCH_TICKS = 8;
    private final SearchContents search = new SearchContents(CAPACITY);
    private ResourceKey<LootTable> lootTable;
    private long seed;
    private int searchTicks;
    private Component name;

    LootCrate(BlockPos pos, BlockState state) {
        super(SearchableCrates.CRATE_ENTITY.get(), pos, state);
        searchTicks = defaultSearchTicks();
        search.items.addListener(ignored -> setChanged());
    }

    /** Replaces this crate's loot with up to 27 stacks in search order. Call on the server thread. */
    public void setLoot(List<ItemStack> stacks, Component name) {
        search.replace(stacks);
        lootTable = null;
        seed = 0L;
        this.name = name;
        setChanged();
    }

    /** Whether generated loot can be extended by one stack. Call before the crate is opened. */
    public boolean hasRoomForLoot() {
        return lootTable == null && search.lootSlotCount() < CAPACITY;
    }

    /** Appends an unrevealed stack without replacing the existing loot or custom title. */
    public void appendLoot(ItemStack stack) {
        if (!hasRoomForLoot() || stack.isEmpty()) throw new IllegalArgumentException("Cannot append crate loot");
        int slot = search.lootSlotCount();
        search.searchable = slot + 1;
        search.revision++;
        search.items.setItem(slot, stack.copy());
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
        CrateMenu.open(player, search, searchTicks, this::canOpen, title, false);
    }

    private int defaultSearchTicks() {
        return getBlockState().getBlock() instanceof LootBarrelBlock ? BARREL_SEARCH_TICKS
                : SearchContents.DEFAULT_SEARCH_TICKS;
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
        search.load(tag, registries);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (lootTable != null) {
            tag.putString("LootTable", lootTable.location().toString());
            tag.putLong("LootTableSeed", seed);
        }
        tag.putInt("SearchTicks", searchTicks);
        if (name != null) tag.putString("CustomName", Component.Serializer.toJson(name, registries));
        search.save(tag, registries);
    }
}
