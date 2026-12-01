package dev.craftov;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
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
    int quest;
    int progress;
    boolean basePlaced;
    boolean baseRenovated;
    boolean arenaDirty;
    boolean cinderUnlocked;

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

    private static TeamData load(CompoundTag root, HolderLookup.Provider registries) {
        var state = new TeamData();
        state.funds = root.contains("funds", Tag.TAG_LONG) ? root.getLong("funds") : -1;
        state.currencyScale = Math.max(1, root.getInt("currencyScale"));
        state.boughtChests = Math.max(0, root.getInt("boughtChests"));
        state.quest = root.getInt("quest");
        state.progress = root.getInt("progress");
        state.basePlaced = root.getBoolean("basePlaced");
        state.baseRenovated = root.getBoolean("baseRenovated");
        state.arenaDirty = root.getBoolean("arenaDirty");
        state.cinderUnlocked = root.getBoolean("cinderUnlocked");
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

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        root.putLong("funds", funds);
        root.putInt("currencyScale", currencyScale);
        root.putInt("boughtChests", boughtChests);
        root.putInt("quest", quest);
        root.putInt("progress", progress);
        root.putBoolean("basePlaced", basePlaced);
        root.putBoolean("baseRenovated", baseRenovated);
        root.putBoolean("arenaDirty", arenaDirty);
        root.putBoolean("cinderUnlocked", cinderUnlocked);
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
