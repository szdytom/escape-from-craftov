package dev.craftov;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.tacz.guns.init.ModBlocks;
import dev.tradeui.TradeInventory;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;

final class Manufacturing {
    static final int FUEL_BATCHES = 20;
    static final int GUNSMITH_PRICE = 5_400;
    static final int BREWING_PRICE = 5;
    static final String STARTER = "ammo_9mm";
    static final ResourceLocation GOLDEN_CARROT_RECIPE = ResourceLocation.withDefaultNamespace("golden_carrot");
    private static final RaidConfig.Stack FUEL = new RaidConfig.Stack(RaidConfig.Kind.ITEM,
            ResourceLocation.withDefaultNamespace("blaze_powder"), 1);
    private static final Set<String> DEFAULT_RECIPES = Set.of(
            "iron_block", "iron_ingot_from_iron_block", "iron_ingot_from_nuggets", "iron_nugget",
            "gold_block", "gold_ingot_from_gold_block", "gold_ingot_from_nuggets", "gold_nugget",
            "blaze_powder", "glass_bottle");
    private final Map<String, Recipe> recipes;
    private final Map<Station, BlockPos> stations;
    private final List<FieldSupply> fieldSupplies;

    enum Station {
        WORKBENCH(6), INDEX(8), BREWING(12), GUNSMITH(14);

        private final int x;

        Station(int x) {
            this.x = x;
        }

        Component title() {
            return Component.translatable("manufacturing.craftov.station." + key());
        }

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        boolean installed(TeamData team) {
            return switch (this) {
                case INDEX, WORKBENCH -> true;
                case BREWING -> team.brewingInstalled;
                case GUNSMITH -> team.gunsmithInstalled;
            };
        }

        Block block(TeamData team) {
            return switch (this) {
                case INDEX -> Blocks.LECTERN;
                case WORKBENCH -> Blocks.CRAFTING_TABLE;
                case BREWING -> installed(team) ? Blocks.BREWING_STAND : Blocks.CYAN_TERRACOTTA;
                case GUNSMITH -> installed(team) ? ModBlocks.GUN_SMITH_TABLE.get() : Blocks.IRON_BLOCK;
            };
        }
    }

    enum Source {
        REWARD(null), BASE(null),
        SERVICE_ROW(RaidDestination.YARD), MOTOR_POOL(RaidDestination.YARD), ALLOTMENTS(RaidDestination.YARD),
        DISTRIBUTION(RaidDestination.YARD), RAIL_TERMINAL(RaidDestination.YARD), TANK_FARM(RaidDestination.YARD),
        SECURITY_YARD(RaidDestination.YARD), UTILITIES(RaidDestination.YARD), ARMORY(RaidDestination.YARD),
        ASH_KILNS(RaidDestination.CINDER), MAGMA_FOUNDRY(RaidDestination.CINDER),
        QUARTZ_WORKS(RaidDestination.CINDER), OBSIDIAN_DOCKS(RaidDestination.CINDER),
        IRON_REDOUBT(RaidDestination.CINDER), CITADEL(RaidDestination.CINDER);

        final RaidDestination destination;

        Source(RaidDestination destination) {
            this.destination = destination;
        }

        Component title() {
            String key = name().toLowerCase(Locale.ROOT);
            return switch (this) {
                case REWARD, BASE -> Component.translatable("manufacturing.craftov.source." + key);
                case ASH_KILNS, MAGMA_FOUNDRY, QUARTZ_WORKS, OBSIDIAN_DOCKS, IRON_REDOUBT ->
                        Component.translatable("map.craftov.site." + key);
                case MOTOR_POOL, TANK_FARM, UTILITIES -> Component.translatable("manufacturing.craftov.source.northern",
                        Component.translatable("map.craftov." + key));
                default -> Component.translatable("map.craftov." + key);
            };
        }

        Component cache() {
            if (this == ARMORY || this == CITADEL) {
                return Component.translatable(this == ARMORY ? "container.craftov.armory_cache"
                        : "container.craftov.cinder_cache");
            }
            return Component.translatable("manufacturing.craftov.cache", title());
        }

        Component hint() {
            if (destination == null) return title();
            if (destination == RaidDestination.YARD && this != ARMORY) {
                var fallback = ManufacturingLoot.fallbackParcel(RaidDevelopments.Kind.valueOf(name()));
                if (fallback != null) {
                    return Component.translatable("manufacturing.craftov.source.cache_fallback", destination.title(),
                            cache(), Source.valueOf(fallback.name()).cache());
                }
            }
            return Component.translatable("manufacturing.craftov.source.cache", destination.title(), cache());
        }
    }

    record Recipe(String id, Station station, RaidConfig.Stack output, List<RaidConfig.Stack> inputs,
                  Source source, String requires, int basePrice, int fieldPrice, boolean random, String objective) {
        boolean available(TeamData team) {
            return Manufacturing.available(team, requires);
        }

        ItemStack book() {
            ItemStack stack = new ItemStack(Craftov.RECIPE_BOOK.get());
            stack.set(DataComponents.RECIPES, List.of(Craftov.id(id)));
            stack.set(DataComponents.ITEM_NAME, Component.translatable("manufacturing.craftov.book",
                    output.displayName()));
            stack.set(DataComponents.LORE, new ItemLore(List.of(
                    Component.translatable("manufacturing.craftov.book.station", station.title()),
                    Component.translatable("manufacturing.craftov.register_hint"))));
            return stack;
        }
    }

    record FieldSupply(RaidConfig.Stack stack, String requires, int iron) {}

    private Manufacturing(Map<String, Recipe> recipes, Map<Station, BlockPos> stations, List<FieldSupply> fieldSupplies) {
        this.recipes = Collections.unmodifiableMap(recipes);
        this.stations = Map.copyOf(stations);
        this.fieldSupplies = List.copyOf(fieldSupplies);
    }

    static Manufacturing load(MinecraftServer server, RaidConfig.Base base) throws IOException {
        JsonObject data = RaidConfig.read(server, "manufacturing");
        var recipes = new LinkedHashMap<String, Recipe>();
        for (JsonElement element : data.getAsJsonArray("recipes")) {
            var json = element.getAsJsonObject();
            var id = json.get("id").getAsString();
            var station = Station.valueOf(json.get("station").getAsString());
            var output = RaidConfig.stack(json.getAsJsonObject("output"));
            var inputs = RaidConfig.stacks(json, "inputs");
            var source = Source.valueOf(json.get("source").getAsString());
            var requires = string(json, "requires");
            int basePrice = number(json, "base_price");
            int fieldPrice = number(json, "field_price");
            boolean random = json.has("random") && json.get("random").getAsBoolean();
            var objective = string(json, "objective");
            if (id.isBlank() || ResourceLocation.tryBuild(Craftov.ID, id) == null || station == Station.INDEX
                    || source == Source.BASE && basePrice <= 0 || basePrice < 0 || fieldPrice < 0 || fieldPrice > 64
                    || objective != null && (source.destination == null || Operations.objective(objective) == null)) {
                throw new IllegalArgumentException("Invalid manufacturing recipe " + id);
            }
            validateRequirement(requires);
            if (recipes.putIfAbsent(id, new Recipe(id, station, output, inputs, source, requires,
                    basePrice, fieldPrice, random, objective)) != null) {
                throw new IllegalArgumentException("Duplicate manufacturing recipe " + id);
            }
        }
        Recipe starter = recipes.get(STARTER);
        if (starter == null || starter.source() != Source.REWARD || starter.station() != Station.WORKBENCH) {
            throw new IllegalArgumentException("Missing starter manufacturing recipe " + STARTER);
        }
        var supplies = new ArrayList<FieldSupply>();
        for (JsonElement element : data.getAsJsonArray("field_supplies")) {
            var json = element.getAsJsonObject();
            String requires = string(json, "requires");
            validateRequirement(requires);
            int iron = number(json, "iron");
            if (iron <= 0 || iron > 64) throw new IllegalArgumentException("Invalid manufacturing field price");
            supplies.add(new FieldSupply(RaidConfig.stack(json.getAsJsonObject("stack")), requires, iron));
        }
        var stations = new EnumMap<Station, BlockPos>(Station.class);
        for (Station station : Station.values()) {
            var pos = stationPosition(base, data.getAsJsonObject("stations"), station);
            if (stations.containsValue(pos) || base.stations().containsValue(pos)) {
                throw new IllegalArgumentException("Overlapping manufacturing station " + station);
            }
            stations.put(station, pos);
        }
        return new Manufacturing(recipes, stations, supplies);
    }

    private static BlockPos stationPosition(RaidConfig.Base base, JsonObject positions, Station station) {
        if (positions == null || !positions.has(station.key())) return base.origin().offset(station.x, 1, 1);
        var pos = positions.getAsJsonArray(station.key());
        if (pos.size() != 3) throw new IllegalArgumentException("Invalid position for " + station);
        return base.origin().offset(pos.get(0).getAsInt(), pos.get(1).getAsInt(), pos.get(2).getAsInt());
    }

    private static void validateRequirement(String requires) {
        if (requires != null && Operations.order(requires) == null) {
            throw new IllegalArgumentException("Unknown manufacturing milestone " + requires);
        }
    }

    private static String string(JsonObject json, String key) {
        return json.has(key) ? json.get(key).getAsString() : null;
    }

    private static int number(JsonObject json, String key) {
        return json.has(key) ? json.get(key).getAsInt() : 0;
    }

    static boolean available(TeamData team, String requirement) {
        return requirement == null || Operations.CINDER.equals(requirement) && team.cinderUnlocked
                || Operations.complete(team, requirement);
    }

    static boolean basic(ResourceLocation id) {
        return "minecraft".equals(id.getNamespace()) && DEFAULT_RECIPES.contains(id.getPath())
                || id.equals(Craftov.id("gunpowder"));
    }

    boolean learnedWorkbenchRecipe(TeamData team, ResourceLocation id) {
        if (!Craftov.ID.equals(id.getNamespace())) return false;
        Recipe recipe = recipes.get(id.getPath());
        return recipe != null && recipe.station() == Station.WORKBENCH && team.learnedRecipes.contains(recipe.id());
    }

    List<Recipe> recipes() {
        return List.copyOf(recipes.values());
    }

    List<FieldSupply> fieldSupplies() {
        return fieldSupplies;
    }

    BlockPos position(Station station) {
        return stations.get(station);
    }

    Station station(BlockPos pos) {
        for (var entry : stations.entrySet()) {
            if (entry.getValue().equals(pos)) return entry.getKey();
        }
        return null;
    }

    void placeStations(ServerLevel level, TeamData team) {
        stations.forEach((station, pos) -> {
            placeStation(level, team, station);
            placeSign(level, station, pos.above());
        });
    }

    private static void placeSign(ServerLevel level, Station station, BlockPos pos) {
        var state = Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH);
        if (level.isEmptyBlock(pos) && state.canSurvive(level, pos)) {
            level.setBlock(pos, state, Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
                var text = sign.getFrontText().setMessage(1, station.title());
                if (station == Station.WORKBENCH || station == Station.INDEX) {
                    text = text.setMessage(2, Component.translatable("manufacturing.craftov." + station.key() + "_sign"));
                }
                sign.setText(text, true);
                sign.setWaxed(true);
            }
        }
    }

    private void placeStation(ServerLevel level, TeamData team, Station station) {
        BlockPos pos = position(station);
        if (station == Station.BREWING && level.getBlockState(pos).is(Blocks.BREWING_STAND)) {
            team.brewingInstalled = true;
        } else if (station == Station.GUNSMITH && (level.getBlockState(pos).is(Blocks.SMITHING_TABLE)
                || level.getBlockState(pos).is(ModBlocks.GUN_SMITH_TABLE.get()))) {
            team.gunsmithInstalled = true;
        }
        Block block = station.block(team);
        if (level.getBlockState(pos).is(block)) return;
        if (level.getBlockEntity(pos) != null) {
            throw new IllegalStateException("Manufacturing station " + station + " overlaps a block entity at " + pos);
        }
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
    }

    Recipe bookRecipe(ItemStack stack) {
        if (!stack.is(Craftov.RECIPE_BOOK.get())) return null;
        List<ResourceLocation> keys = stack.getOrDefault(DataComponents.RECIPES, List.of());
        if (keys.size() != 1 || !keys.getFirst().getNamespace().equals(Craftov.ID)) return null;
        return recipes.get(keys.getFirst().getPath());
    }

    void giveStarter(ServerPlayer player) {
        Recipe recipe = recipes.get(STARTER);
        give(player, recipe.book(), 1);
        recipe.inputs.forEach(input -> give(player, input.create(), input.count()));
        tell(player, "starter_claimed");
    }

    void buyBook(ServerPlayer player, TeamData team, Recipe recipe) {
        if (recipe.basePrice() <= 0 || !recipe.available(team) || team.learnedRecipes.contains(recipe.id())) return;
        var book = recipe.book();
        if (team.funds < recipe.basePrice()) {
            tell(player, "insufficient_funds", recipe.basePrice());
        } else if (TradeInventory.capacity(player.getInventory(), book) < book.getCount()) {
            tell(player, "inventory_full");
        } else {
            player.getInventory().add(book);
            team.funds -= recipe.basePrice();
            team.setDirty();
            tell(player, "book_bought");
        }
    }

    void install(ServerPlayer player, TeamData team, Station station) {
        if (station.installed(team)) return;
        if (station == Station.BREWING) {
            if (!Operations.complete(team, Operations.WEST)) {
                tell(player, "milestone", QuestBook.title(Operations.WEST));
                return;
            }
            var stand = player.getInventory().items.stream().filter(stack -> stack.is(Items.BREWING_STAND))
                    .findFirst().orElse(ItemStack.EMPTY);
            if (stand.isEmpty()) {
                tell(player, "bring_brewing_stand");
                return;
            }
            if (!placeInstalledStation(player, team, station)) return;
            stand.shrink(1);
        } else if (station == Station.GUNSMITH) {
            if (!Operations.complete(team, Operations.BONDED)) {
                tell(player, "milestone", QuestBook.title(Operations.BONDED));
                return;
            }
            if (team.funds < GUNSMITH_PRICE) {
                tell(player, "insufficient_funds", GUNSMITH_PRICE);
                return;
            }
            if (!placeInstalledStation(player, team, station)) return;
            team.funds -= GUNSMITH_PRICE;
        }
        team.setDirty();
        player.getInventory().setChanged();
        tell(player, "installed", station.title());
    }

    private boolean placeInstalledStation(ServerPlayer player, TeamData team, Station station) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = position(station);
        Block block = station == Station.BREWING ? Blocks.BREWING_STAND : ModBlocks.GUN_SMITH_TABLE.get();
        if (!level.getBlockState(pos).is(station.block(team)) || !level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL)) {
            tell(player, "station_missing");
            return false;
        }
        if (station == Station.BREWING) team.brewingInstalled = true;
        else team.gunsmithInstalled = true;
        return true;
    }

    void craft(ServerPlayer player, TeamData team, Station station, Recipe recipe) {
        if (station == Station.WORKBENCH || recipe.station() != station || !station.installed(team)) return;
        if (!team.learnedRecipes.contains(recipe.id())) {
            tell(player, "locked");
            return;
        }
        var inventory = player.getInventory();
        int[] used = new int[inventory.items.size()];
        for (var input : recipe.inputs()) {
            if (!reserve(inventory.items, used, input)) {
                tell(player, "need_material", input.count(), input.displayName());
                return;
            }
        }
        boolean loadFuel = station == Station.BREWING && team.brewingFuel == 0;
        if (loadFuel && !reserve(inventory.items, used, FUEL)) {
            tell(player, "need_fuel");
            return;
        }
        ItemStack output = recipe.output().create();
        int remaining = recipe.output().count();
        for (int slot = 0; slot < used.length && remaining > 0; slot++) {
            ItemStack stack = inventory.items.get(slot);
            int kept = stack.getCount() - used[slot];
            if (kept == 0 || ItemStack.isSameItemSameComponents(stack, output)) {
                remaining -= Math.max(0, inventory.getMaxStackSize(output) - kept);
            }
        }
        if (remaining > 0) {
            tell(player, "inventory_full");
            return;
        }
        for (int slot = 0; slot < used.length; slot++) {
            inventory.items.get(slot).shrink(used[slot]);
        }
        give(player, output, recipe.output().count());
        if (station == Station.BREWING) {
            team.brewingFuel = (loadFuel ? FUEL_BATCHES : team.brewingFuel) - 1;
            team.setDirty();
        }
        inventory.setChanged();
        tell(player, "crafted", recipe.output().count(), recipe.output().displayName());
    }

    private static boolean reserve(List<ItemStack> items, int[] used, RaidConfig.Stack input) {
        int remaining = input.count();
        for (int slot = 0; slot < used.length && remaining > 0; slot++) {
            var stack = items.get(slot);
            if (stack.isEmpty() || !input.matches(stack)) continue;
            int count = Math.min(remaining, stack.getCount() - used[slot]);
            used[slot] += count;
            remaining -= count;
        }
        return remaining == 0;
    }

    private static void give(ServerPlayer player, ItemStack stack, int count) {
        for (int left = count; left > 0;) {
            int size = Math.min(left, stack.getMaxStackSize());
            player.getInventory().placeItemBackInInventory(stack.copyWithCount(size));
            left -= size;
        }
    }

    static void tell(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable("manufacturing.craftov." + key, args));
    }
}
