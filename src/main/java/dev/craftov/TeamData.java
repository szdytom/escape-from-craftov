package dev.craftov;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

final class TeamData extends SavedData {
    static final int PAGE_SIZE = 45;
    private static final Factory<TeamData> FACTORY = new Factory<>(TeamData::new, TeamData::load, null);

    final Set<UUID> inFlight = new LinkedHashSet<>();
    final Set<UUID> clearOnLogin = new LinkedHashSet<>();
    private final List<SimpleContainer> pages = new ArrayList<>();
    long funds = -1;
    private int currencyScale = 1;
    int boughtChests;
    int legacyVendorTier;
    private final CompoundTag objectives = new CompoundTag();
    private final Map<UUID, CompoundTag> training = new HashMap<>();
    boolean basePlaced;
    boolean baseRenovated;
    boolean arenaDirty;
    boolean cinderUnlocked;
    final Set<String> learnedRecipes = new LinkedHashSet<>();
    boolean starterRecipeClaimed;
    boolean brewingInstalled;
    boolean gunsmithInstalled;
    int brewingFuel;

    private TeamData() {
        newPage();
    }

    static TeamData get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(FACTORY, "craftov_team");
    }

    void initializeFunds(long startingFunds, int scale) {
        if (funds < 0) {
            funds = startingFunds;
        } else if (currencyScale != scale) {
            funds = convertCurrency(funds, currencyScale, scale);
        }
        currencyScale = scale;
        setDirty();
    }

    private static long convertCurrency(long amount, int from, int to) {
        return BigInteger.valueOf(amount).multiply(BigInteger.valueOf(to)).divide(BigInteger.valueOf(from))
                .min(BigInteger.valueOf(Long.MAX_VALUE)).longValueExact();
    }

    void credit(long amount) {
        funds += Math.min(amount, Long.MAX_VALUE - funds);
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

    private static TeamData load(CompoundTag root, HolderLookup.Provider registries) {
        var state = new TeamData();
        state.funds = root.contains("funds", Tag.TAG_LONG) ? root.getLong("funds") : -1;
        state.currencyScale = Math.max(1, root.getInt("currencyScale"));
        state.boughtChests = Math.max(0, root.getInt("boughtChests"));
        state.legacyVendorTier = root.getInt("legacyVendorTier");
        var savedObjectives = root.getCompound("objectives");
        savedObjectives.getAllKeys().forEach(id -> state.objectives.putInt(id, savedObjectives.getInt(id)));
        var savedTraining = root.getList("training", Tag.TAG_COMPOUND);
        for (Tag entry : savedTraining) {
            var player = (CompoundTag) entry;
            state.training.put(player.getUUID("player"), player.getCompound("objectives"));
        }
        if (!root.getBoolean("trainingFoodCosts")) {
            state.training.keySet().forEach(player -> Operations.migrateTrainingFood(state, player));
        }
        state.basePlaced = root.getBoolean("basePlaced");
        state.baseRenovated = root.getBoolean("baseRenovated");
        state.arenaDirty = root.getBoolean("arenaDirty");
        state.cinderUnlocked = root.getBoolean("cinderUnlocked");
        for (Tag entry : root.getList("learnedRecipes", Tag.TAG_STRING)) state.learnedRecipes.add(entry.getAsString());
        state.starterRecipeClaimed = root.getBoolean("starterRecipeClaimed");
        state.brewingInstalled = root.getBoolean("brewingInstalled");
        state.gunsmithInstalled = root.getBoolean("gunsmithInstalled");
        state.brewingFuel = Math.clamp(root.getInt("brewingFuel"), 0, Manufacturing.FUEL_BATCHES);
        if (!root.contains("objectives")) state.migrateContracts(root.getInt("quest"));
        for (Tag entry : root.getList("inFlight", Tag.TAG_INT_ARRAY)) state.inFlight.add(NbtUtils.loadUUID(entry));
        for (Tag entry : root.getList("clearOnLogin", Tag.TAG_INT_ARRAY)) state.clearOnLogin.add(NbtUtils.loadUUID(entry));

        var pages = root.getList("pages", Tag.TAG_LIST);
        for (int index = 0; index < pages.size(); index++) {
            var page = index == 0 ? state.pages.getFirst() : state.newPage();
            for (Tag entry : pages.getList(index)) {
                var item = (CompoundTag) entry;
                int slot = item.getInt("slot");
                if (slot >= 0 && slot < PAGE_SIZE) {
                    page.setItem(slot, ItemStack.parseOptional(registries, item.getCompound("stack")));
                }
            }
        }
        return state;
    }

    private void migrateContracts(int contracts) {
        legacyVendorTier = Math.clamp(contracts, 0, Operations.VENDOR_MILESTONES.size());
        if (contracts >= 1) objective(null, "yard_extract", 1);
        if (contracts >= 3) {
            for (String id : List.of("line_plan", "bridge_repair", "rail_survey", "inspection_record")) {
                objective(null, id, 1);
            }
        }
        if (contracts >= 4) objective(null, "manifest", 1);
        if (cinderUnlocked) objective(null, "cinder_key", 1);
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        root.putLong("funds", funds);
        root.putInt("currencyScale", currencyScale);
        root.putInt("boughtChests", boughtChests);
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
        root.putBoolean("trainingFoodCosts", true);
        root.putBoolean("basePlaced", basePlaced);
        root.putBoolean("baseRenovated", baseRenovated);
        root.putBoolean("arenaDirty", arenaDirty);
        root.putBoolean("cinderUnlocked", cinderUnlocked);
        var recipes = new ListTag();
        learnedRecipes.forEach(id -> recipes.add(StringTag.valueOf(id)));
        root.put("learnedRecipes", recipes);
        root.putBoolean("starterRecipeClaimed", starterRecipeClaimed);
        root.putBoolean("brewingInstalled", brewingInstalled);
        root.putBoolean("gunsmithInstalled", gunsmithInstalled);
        root.putInt("brewingFuel", brewingFuel);
        ListTag active = new ListTag();
        inFlight.forEach(id -> active.add(NbtUtils.createUUID(id)));
        root.put("inFlight", active);
        ListTag pending = new ListTag();
        clearOnLogin.forEach(id -> pending.add(NbtUtils.createUUID(id)));
        root.put("clearOnLogin", pending);
        ListTag savedPages = new ListTag();
        for (SimpleContainer page : hasLegacyItems() ? pages : List.<SimpleContainer>of()) {
            ListTag savedItems = new ListTag();
            for (int index = 0; index < PAGE_SIZE; index++) {
                ItemStack stack = page.getItem(index);
                if (stack.isEmpty()) continue;
                var item = new CompoundTag();
                item.putInt("slot", index);
                item.put("stack", stack.save(registries));
                savedItems.add(item);
            }
            savedPages.add(savedItems);
        }
        root.put("pages", savedPages);
        return root;
    }

    private SimpleContainer newPage() {
        var page = new SimpleContainer(PAGE_SIZE);
        page.addListener(container -> setDirty());
        pages.add(page);
        setDirty();
        return page;
    }

    int pageCount() {
        return pages.size();
    }

    SimpleContainer page(int index) {
        return pages.get(index);
    }

    boolean hasLegacyItems() {
        return pages.stream().anyMatch(page -> !page.isEmpty());
    }
}
