package dev.craftov;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

final class TeamData extends SavedData {
    static final String DATA_ID = "craftov_team";
    private static final int SAVE_FORMAT = 1;
    private static final String RAID_EXPERIENCE_KEY = "magicPoints"; // Keep the existing save key.
    private static final String SNOW_RESEARCH_METRO_PROGRESS = "snowResearchMetroProgress";
    private static final String JUKEBOX_REMOVALS = "baseJukeboxesToRemove";
    private static final Factory<TeamData> FACTORY = new Factory<>(TeamData::new, TeamData::load, null);

    final Set<UUID> inFlight = new LinkedHashSet<>();
    final Set<UUID> clearOnLogin = new LinkedHashSet<>();
    long funds = -1;
    long raidExperience;
    int boughtStorageDisks;
    private int legacyVendorTier;
    private final CompoundTag objectives = new CompoundTag();
    private final Map<UUID, CompoundTag> training = new HashMap<>();
    boolean basePlaced;
    boolean baseRedesigned;
    boolean baseRedesignStorageMigrated;
    boolean baseTradeUpdated;
    boolean baseCookyardUpdated;
    boolean baseBookshelvesUpdated;
    boolean baseRepairsApplied;
    boolean baseStorageUpdated;
    boolean baseChestsMigrated;
    boolean baseSignsMigrated;
    private List<BlockPos> jukeboxesToRemove;
    int storageGalleryColumns;
    BlockPos repairAnvil;
    boolean arenaDirty;
    boolean cinderUnlocked;
    boolean snowExtracted;
    private boolean wardenCacheOpened;
    final Set<String> learnedRecipes = new LinkedHashSet<>();
    boolean brewingInstalled;
    boolean gunsmithInstalled;
    boolean craftUiMigrated;
    final CraftQueue baseCrafts = new CraftQueue();
    int brewingFuel;
    private boolean currentFormat = true;

    static TeamData get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(FACTORY, DATA_ID);
    }

    boolean currentFormat() {
        return currentFormat;
    }

    int legacyVendorTier() {
        return legacyVendorTier;
    }

    void initializeFunds(long startingFunds) {
        if (funds < 0) {
            funds = startingFunds;
            setDirty();
        }
    }

    void credit(long amount) {
        funds += Math.min(amount, Long.MAX_VALUE - funds);
        setDirty();
    }

    // Null means the old base still needs to be scanned. An empty list means migration is complete.
    List<BlockPos> jukeboxesToRemove() {
        return jukeboxesToRemove;
    }

    void refundJukeboxes(List<BlockPos> positions) {
        if (jukeboxesToRemove != null) return;
        jukeboxesToRemove = List.copyOf(positions);
        credit(243_000L * jukeboxesToRemove.size());
    }

    void finishJukeboxRemoval() {
        jukeboxesToRemove = List.of();
        setDirty();
    }

    void creditRaidExperience(long amount) {
        raidExperience += Math.min(amount, Long.MAX_VALUE - raidExperience);
        setDirty();
    }

    int objective(UUID player, String id) {
        var progress = player == null ? objectives : training.get(player);
        return progress == null ? 0 : progress.getInt(id);
    }

    void objective(UUID player, String id, int value) {
        var progress = player == null ? objectives : training.computeIfAbsent(player, ignored -> new CompoundTag());
        progress.putInt(id, value);
        setDirty();
    }

    boolean openedWardenCache() {
        // Delivering the side room supply order proves the cache was opened in an older save.
        return wardenCacheOpened || objective(null, Operations.CINDER_SUPPLY_ORDER) > 0;
    }

    boolean recordWardenCacheOpened() {
        if (openedWardenCache()) return false;
        wardenCacheOpened = true;
        setDirty();
        return true;
    }

    void migrateManufacturing() {
        if (craftUiMigrated) return;
        if (cinderUnlocked) {
            gunsmithInstalled = true;
            objective(null, "cinder_key", 1);
        }
        if (gunsmithInstalled) objective(null, Operations.GUNSMITH, 1);
        craftUiMigrated = true;
        setDirty();
    }

    static TeamData load(CompoundTag root, HolderLookup.Provider registries) {
        var state = new TeamData();
        state.currentFormat = root.getInt("format") == SAVE_FORMAT;
        if (!state.currentFormat) return state;
        state.funds = root.contains("funds", Tag.TAG_LONG) ? root.getLong("funds") : -1;
        state.raidExperience = Math.max(0, root.getLong(RAID_EXPERIENCE_KEY));
        state.boughtStorageDisks = Math.max(0, root.getInt("boughtStorageDisks"));
        var savedObjectives = root.getCompound("objectives");
        savedObjectives.getAllKeys().forEach(id -> state.objectives.putInt(id, savedObjectives.getInt(id)));
        boolean oldTrainingIronItems = !root.getBoolean("trainingIronItemsUpdated");
        boolean oldLoadTrainingCosts = !root.getBoolean("advancedLoadTrainingCostsUpdated");
        var savedTraining = root.getList("training", Tag.TAG_COMPOUND);
        for (Tag entry : savedTraining) {
            var player = (CompoundTag) entry;
            var progress = player.getCompound("objectives");
            if (oldTrainingIronItems) migrateTrainingIron(progress, oldLoadTrainingCosts);
            state.training.put(player.getUUID("player"), progress);
        }
        if (oldTrainingIronItems) state.setDirty();
        state.basePlaced = root.getBoolean("basePlaced");
        state.baseRedesigned = root.getBoolean("baseRedesigned");
        state.baseRedesignStorageMigrated = root.getBoolean("baseRedesignStorageMigrated");
        state.baseTradeUpdated = root.getBoolean("baseTradeUpdated");
        state.baseCookyardUpdated = root.getBoolean("baseCookyardUpdated");
        state.baseBookshelvesUpdated = root.getBoolean("baseBookshelvesUpdated");
        state.baseRepairsApplied = root.getBoolean("baseRepairsApplied");
        state.baseStorageUpdated = root.getBoolean("baseStorageUpdated");
        state.baseChestsMigrated = root.getBoolean("baseChestsMigrated");
        state.baseSignsMigrated = root.getBoolean("baseSignsMigrated");
        if (root.contains(JUKEBOX_REMOVALS, Tag.TAG_LONG_ARRAY)) {
            state.jukeboxesToRemove = Arrays.stream(root.getLongArray(JUKEBOX_REMOVALS)).mapToObj(BlockPos::of).toList();
        }
        state.storageGalleryColumns = Math.max(0, root.getInt("storageGalleryColumns"));
        if (root.contains("repairAnvil", Tag.TAG_LONG)) state.repairAnvil = BlockPos.of(root.getLong("repairAnvil"));
        state.arenaDirty = root.getBoolean("arenaDirty");
        state.cinderUnlocked = root.getBoolean("cinderUnlocked");
        state.snowExtracted = root.getBoolean("snowExtracted");
        state.wardenCacheOpened = root.getBoolean("wardenCacheOpened");
        if (state.objective(null, "cinder_freight") > 0
                && !Operations.complete(state, Operations.CINDER_DISPATCH)) {
            state.objective(null, "cinder_dispatch_record", 1);
            state.objective(null, Operations.CINDER_DISPATCH, 1);
        }
        if (!root.getBoolean(SNOW_RESEARCH_METRO_PROGRESS) && Operations.complete(state, Operations.FINAL)) {
            state.resetSnowQuestProgress();
        }
        if (root.contains("legacyVendorTier", Tag.TAG_INT)) {
            state.legacyVendorTier = Math.clamp(root.getInt("legacyVendorTier"), 0, Operations.VENDOR_MILESTONES.size());
        } else {
            state.migrateSideQuests();
        }
        // Saves that walked past these jobs before the leather shelf existed keep their shop access.
        if (!Operations.complete(state, "wobbly_stool")
                && (Operations.complete(state, "warehouse_labels") || Operations.complete(state, "bridge_plates"))) {
            for (var objective : Operations.order("wobbly_stool").objectives()) {
                state.objective(null, objective.id(), objective.target());
            }
        }
        if (!Operations.complete(state, Operations.DRAW_ORNAMENT)
                && (Operations.complete(state, "wobbly_stool") || Operations.complete(state, "bridge_plates"))) {
            state.objective(null, Operations.DRAW_ORNAMENT, 1);
        }
        for (Tag entry : root.getList("learnedRecipes", Tag.TAG_STRING)) state.learnedRecipes.add(entry.getAsString());
        state.brewingInstalled = root.getBoolean("brewingInstalled");
        state.gunsmithInstalled = root.getBoolean("gunsmithInstalled");
        state.craftUiMigrated = root.getBoolean("craftUiMigrated");
        state.baseCrafts.load(root.getList("craftOrders", Tag.TAG_COMPOUND), registries);
        state.brewingFuel = Math.clamp(root.getInt("brewingFuel"), 0, Manufacturing.FUEL_BATCHES);
        for (Tag entry : root.getList("inFlight", Tag.TAG_INT_ARRAY)) state.inFlight.add(NbtUtils.loadUUID(entry));
        for (Tag entry : root.getList("clearOnLogin", Tag.TAG_INT_ARRAY)) state.clearOnLogin.add(NbtUtils.loadUUID(entry));

        return state;
    }

    private void resetSnowQuestProgress() {
        for (var order : Operations.orders()) {
            if (order.group().equals(Operations.SIDE_SNOW) || order.group().equals(Operations.MAIN)
                    && order.objectives().stream().anyMatch(objective -> objective.destinations().contains(RaidDestination.SNOW))) {
                order.objectives().forEach(objective -> objectives.remove(objective.id()));
            }
        }
        setDirty();
    }

    private void migrateSideQuests() {
        legacyVendorTier = Operations.vendorTier(this);
        if (cinderUnlocked || objective(null, "cinder_key") > 0) {
            cinderUnlocked = true;
            objective(null, "cinder_key", 1);
        }
        if (objective(null, "display_amethyst") >= 2 && objective(null, "display_quartz") >= 4
                && objective(null, "display_iron") >= 6) {
            objective(null, "sample_catalyst", 2);
            objective(null, "sample_magma", 1);
        }
        setDirty();
    }

    private static void migrateTrainingIron(CompoundTag progress, boolean oldLoadTrainingCosts) {
        convertTrainingIron(progress, "mobility_2_iron", 0);
        convertTrainingIron(progress, "shooting_2_iron", 0);
        convertTrainingIron(progress, "fitness_2_iron", 0);
        convertTrainingIron(progress, "carry_2_iron", progress.getInt("carry_2_material"));
        convertAdvancedTrainingIron(progress, "carry_3", oldLoadTrainingCosts ? 120 : 240);
        convertAdvancedTrainingIron(progress, "carry_4", oldLoadTrainingCosts ? 150 : 360);
    }

    private static void convertAdvancedTrainingIron(CompoundTag progress, String id, int oldIronTarget) {
        String iron = id + "_iron";
        if (progress.getInt(iron) >= oldIronTarget
                && progress.getInt(id + "_material") >= 2 && progress.getInt(id + "_food") >= 3) {
            progress.putInt(iron, Operations.objective(iron).target());
        } else {
            convertTrainingIron(progress, iron, 0);
        }
    }

    private static void convertTrainingIron(CompoundTag progress, String id, int submittedIngots) {
        int submittedNuggets = progress.getInt(id);
        if (submittedNuggets == 0 && submittedIngots == 0) return;
        int ingots = Math.ceilDiv(submittedNuggets, 9) + submittedIngots;
        progress.putInt(id, Math.min(ingots, Operations.objective(id).target()));
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        root.putInt("format", SAVE_FORMAT);
        root.putLong("funds", funds);
        root.putLong(RAID_EXPERIENCE_KEY, raidExperience);
        root.putInt("boughtStorageDisks", boughtStorageDisks);
        root.putInt("legacyVendorTier", legacyVendorTier);
        root.put("objectives", objectives.copy());
        var savedTraining = new ListTag();
        training.forEach((id, objectives) -> {
            var player = new CompoundTag();
            player.putUUID("player", id);
            player.put("objectives", objectives.copy());
            savedTraining.add(player);
        });
        root.put("training", savedTraining);
        root.putBoolean("trainingIronItemsUpdated", true);
        root.putBoolean("basePlaced", basePlaced);
        root.putBoolean("baseRedesigned", baseRedesigned);
        root.putBoolean("baseRedesignStorageMigrated", baseRedesignStorageMigrated);
        root.putBoolean("baseTradeUpdated", baseTradeUpdated);
        root.putBoolean("baseCookyardUpdated", baseCookyardUpdated);
        root.putBoolean("baseBookshelvesUpdated", baseBookshelvesUpdated);
        root.putBoolean("baseRepairsApplied", baseRepairsApplied);
        root.putBoolean("baseStorageUpdated", baseStorageUpdated);
        root.putBoolean("baseChestsMigrated", baseChestsMigrated);
        root.putBoolean("baseSignsMigrated", baseSignsMigrated);
        if (jukeboxesToRemove != null) {
            root.putLongArray(JUKEBOX_REMOVALS, jukeboxesToRemove.stream().mapToLong(BlockPos::asLong).toArray());
        }
        root.putInt("storageGalleryColumns", storageGalleryColumns);
        if (repairAnvil != null) root.putLong("repairAnvil", repairAnvil.asLong());
        root.putBoolean("arenaDirty", arenaDirty);
        root.putBoolean("cinderUnlocked", cinderUnlocked);
        root.putBoolean("snowExtracted", snowExtracted);
        root.putBoolean("wardenCacheOpened", openedWardenCache());
        root.putBoolean(SNOW_RESEARCH_METRO_PROGRESS, true);
        var recipes = new ListTag();
        learnedRecipes.forEach(id -> recipes.add(StringTag.valueOf(id)));
        root.put("learnedRecipes", recipes);
        root.putBoolean("brewingInstalled", brewingInstalled);
        root.putBoolean("gunsmithInstalled", gunsmithInstalled);
        root.putBoolean("craftUiMigrated", craftUiMigrated);
        root.put("craftOrders", baseCrafts.save(registries));
        root.putInt("brewingFuel", brewingFuel);
        ListTag active = new ListTag();
        inFlight.forEach(id -> active.add(NbtUtils.createUUID(id)));
        root.put("inFlight", active);
        ListTag pending = new ListTag();
        clearOnLogin.forEach(id -> pending.add(NbtUtils.createUUID(id)));
        root.put("clearOnLogin", pending);
        return root;
    }
}
