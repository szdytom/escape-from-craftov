package dev.craftov;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.tacz.guns.init.ModBlocks;
import com.tacz.guns.init.ModItems;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;

final class Manufacturing {
    static final int FUEL_BATCHES = 20;
    static final int BREWING_PRICE = 5;
    static final String STARTER = "ammo_9mm";
    static final String FIREBALL = "fireball";
    static final String WARDEN_CACHE_OPENED = "warden_cache_opened";
    static final String BREWING_INSTALLED = "brewing_installed";
    static final String FIND_RECIPE_IN_ARCHIVES = "find_recipe_in_archives";
    static final RaidConfig.Stack FUEL = item("blaze_powder", 1);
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
                case WORKBENCH -> true;
                case BREWING -> team.brewingInstalled;
                case GUNSMITH -> team.gunsmithInstalled;
                case INDEX -> false;
            };
        }
    }

    static ItemStack gunsmithTable() {
        return new ItemStack(ModItems.GUN_SMITH_TABLE.get());
    }

    enum Source {
        BASIC(null), REWARD(null), BASE(null), FIELD_TRADER(null), ARCHIVES(null), ATTACHMENT_ARCHIVES(null),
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
                case BASIC, REWARD, BASE, FIELD_TRADER, ARCHIVES -> Component.translatable("manufacturing.craftov.source." + key);
                case ATTACHMENT_ARCHIVES -> QuestBook.objective(FIND_RECIPE_IN_ARCHIVES);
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
                  Source source, String requires, String requiresRecipe, int basePrice, int fieldPrice,
                  boolean random, String objective, int ticks) {
        boolean tracked() {
            return source != Source.BASIC;
        }

        boolean learned(TeamData team) {
            return tracked() ? team.learnedRecipes.contains(id) : available(team);
        }

        boolean visible(TeamData team) {
            return source != Source.ATTACHMENT_ARCHIVES || available(team);
        }

        boolean available(TeamData team) {
            if (requiresRecipe != null && !team.learnedRecipes.contains(requiresRecipe)) return false;
            if (id.equals(Operations.FISH_HEAT)) {
                return Operations.ready(team, Operations.order(Operations.FISH_HEAT), null);
            }
            return Manufacturing.available(team, requires);
        }

        ItemStack outputStack() {
            var stack = output.create();
            if (output.kind() == RaidConfig.Kind.AMMO && !stack.isEmpty()) {
                stack.getItem().verifyComponentsAfterLoad(stack);
            }
            return stack;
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
        addBasicRecipes(recipes);
        for (JsonElement element : data.getAsJsonArray("recipes")) {
            var json = element.getAsJsonObject();
            var id = json.get("id").getAsString();
            var station = Station.valueOf(json.get("station").getAsString());
            var output = RaidConfig.stack(json.getAsJsonObject("output"));
            var totals = new LinkedHashMap<RaidConfig.Stack, Integer>();
            for (var input : RaidConfig.stacks(json, "inputs")) {
                totals.merge(new RaidConfig.Stack(input.kind(), input.id(), 1), input.count(), Math::addExact);
            }
            var inputs = totals.entrySet().stream().map(entry -> new RaidConfig.Stack(
                    entry.getKey().kind(), entry.getKey().id(), entry.getValue())).toList();
            var source = Source.valueOf(json.get("source").getAsString());
            var requires = string(json, "requires");
            var requiresRecipe = string(json, "requires_recipe");
            int basePrice = number(json, "base_price");
            int fieldPrice = number(json, "field_price");
            boolean random = json.has("random") && json.get("random").getAsBoolean();
            var objective = string(json, "objective");
            int seconds = number(json, "seconds_per_batch");
            if (id.isBlank() || id.length() > 64 || ResourceLocation.tryBuild(Craftov.ID, id) == null
                    || station == Station.INDEX || source == Source.BASIC || seconds < 0 || seconds > 3600
                    || inputs.size() > 64 || output.count() > 64 || inputs.stream().anyMatch(input -> input.count() > 64)
                    || source == Source.BASE && basePrice <= 0 || basePrice < 0 || fieldPrice < 0 || fieldPrice > 64
                    || source == Source.FIELD_TRADER && fieldPrice == 0
                    || objective != null && (source.destination == null || Operations.objective(objective) == null)) {
                throw new IllegalArgumentException("Invalid manufacturing recipe " + id);
            }
            validateRequirement(requires);
            if (recipes.putIfAbsent(id, new Recipe(id, station, output, inputs, source, requires, requiresRecipe,
                    basePrice, fieldPrice, random, objective, seconds * 20)) != null) {
                throw new IllegalArgumentException("Duplicate manufacturing recipe " + id);
            }
        }
        for (var recipe : recipes.values()) {
            if (recipe.requiresRecipe() == null) continue;
            var required = recipes.get(recipe.requiresRecipe());
            if (required == null || required == recipe || !required.tracked()) {
                throw new IllegalArgumentException("Invalid prerequisite recipe " + recipe.requiresRecipe()
                        + " for " + recipe.id());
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
        if (station == Station.WORKBENCH && BaseLayout.redesigned(base)) return base.origin().offset(1, 1, 20);
        if (positions == null || !positions.has(station.key())) return base.origin().offset(station.x, 1, 1);
        var pos = positions.getAsJsonArray(station.key());
        if (pos.size() != 3) throw new IllegalArgumentException("Invalid position for " + station);
        return base.origin().offset(pos.get(0).getAsInt(), pos.get(1).getAsInt(), pos.get(2).getAsInt());
    }

    private static void validateRequirement(String requires) {
        if (requires != null && !WARDEN_CACHE_OPENED.equals(requires) && !BREWING_INSTALLED.equals(requires)
                && Operations.order(requires) == null) {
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
        if (WARDEN_CACHE_OPENED.equals(requirement)) return team.openedWardenCache();
        if (BREWING_INSTALLED.equals(requirement)) return team.brewingInstalled;
        return requirement == null || Operations.CINDER.equals(requirement) && team.cinderUnlocked
                || Operations.complete(team, requirement);
    }

    private static RaidConfig.Stack item(String id, int count) {
        return new RaidConfig.Stack(RaidConfig.Kind.ITEM, ResourceLocation.withDefaultNamespace(id), count);
    }

    private static void addBasicRecipes(Map<String, Recipe> recipes) {
        for (String metal : List.of("iron", "gold")) {
            var nugget = metal + "_nugget";
            var ingot = metal + "_ingot";
            var block = metal + "_block";
            addBasic(recipes, block, null, item(block, 1), item(ingot, 9));
            addBasic(recipes, ingot + "_from_block", null, item(ingot, 9), item(block, 1));
            addBasic(recipes, ingot + "_from_nuggets", null, item(ingot, 1), item(nugget, 9));
            addBasic(recipes, nugget, null, item(nugget, 9), item(ingot, 1));
        }
        for (String gem : List.of("emerald", "diamond")) {
            var block = gem + "_block";
            addBasic(recipes, block, null, item(block, 1), item(gem, 9));
            addBasic(recipes, gem + "_from_block", null, item(gem, 9), item(block, 1));
        }
        addBasic(recipes, "blaze_powder", null, item("blaze_powder", 2), item("blaze_rod", 1));
        addBasic(recipes, "glass_bottle", null, item("glass_bottle", 3), item("glass", 3));
        addBasic(recipes, "gunpowder", null, item("gunpowder", 4), item("coal", 1), item("redstone", 1));
        addBasic(recipes, "golden_carrot", Operations.BONDED, item("golden_carrot", 1),
                item("carrot", 1), item("gold_nugget", 8));
        addBasic(recipes, "fishing_rod", Operations.FISH_FOOT, item("fishing_rod", 1),
                item("stick", 3), item("string", 2));
        addBasic(recipes, "fishing_durability_book", Operations.FISH_SPOOL, fishingItem("fishing_durability_book"),
                item("book", 1), item("amethyst_shard", 1), item("copper_ingot", 1));
        addBasic(recipes, "fishing_lure_book", Operations.FISH_TACKLE, fishingItem("fishing_lure_book"),
                item("book", 1), item("amethyst_shard", 1), item("string", 1));
        addBasic(recipes, "fishing_luck_book", Operations.FISH_LAVA_UP, fishingItem("fishing_luck_book"),
                item("book", 1), item("amethyst_shard", 2), item("gold_nugget", 1));
        addBasic(recipes, Operations.FISH_HEAT, Operations.FISH_HEAT, fishingItem("fishing_heat_hook"),
                item("tripwire_hook", 1), item("copper_ingot", 1), item("magma_cream", 1));
    }

    private static RaidConfig.Stack fishingItem(String id) {
        return new RaidConfig.Stack(RaidConfig.Kind.ITEM, Craftov.id(id), 1);
    }

    private static void addBasic(Map<String, Recipe> recipes, String id, String milestone,
                                 RaidConfig.Stack result, RaidConfig.Stack... inputs) {
        recipes.put(id, new Recipe(id, Station.WORKBENCH, result, List.of(inputs),
                Source.BASIC, milestone, null, 0, 0, false, null, 0));
    }

    Recipe recipe(String id) {
        return recipes.get(id);
    }

    Component recipeRequirement(Recipe recipe) {
        return Component.translatable("craftov.craft.requires_recipe", recipes.get(recipe.requiresRecipe()).output().displayName());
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

    void prepareBase(ServerLevel level, TeamData team, boolean redesigned) {
        var workbench = position(Station.WORKBENCH);
        if (level.getBlockEntity(workbench) != null) {
            throw new IllegalStateException("Crafting station overlaps a block entity at " + workbench);
        }
        if (!level.getBlockState(workbench).is(Blocks.CRAFTING_TABLE)) {
            level.setBlock(workbench, Blocks.CRAFTING_TABLE.defaultBlockState(), Block.UPDATE_ALL);
        }
        if (team.craftUiMigrated) return;
        if (redesigned) {
            team.migrateManufacturing();
            return;
        }

        if (level.getBlockEntity(workbench.above()) instanceof SignBlockEntity sign
                && sign.getFrontText().getMessage(1, false).equals(Station.WORKBENCH.title())) {
            sign.setText(sign.getFrontText().setMessage(2,
                    Component.translatable("manufacturing.craftov.workbench_sign")), true);
        }
        var brewing = position(Station.BREWING);
        if (level.getBlockState(brewing).is(Blocks.BREWING_STAND)) team.brewingInstalled = true;
        var gunsmith = position(Station.GUNSMITH);
        if (level.getBlockState(gunsmith).is(ModBlocks.GUN_SMITH_TABLE.get())
                || level.getBlockState(gunsmith).is(Blocks.SMITHING_TABLE)) team.gunsmithInstalled = true;
        team.migrateManufacturing();

        removeLegacyStation(level, Station.INDEX, Blocks.LECTERN);
        removeLegacyStation(level, Station.BREWING, Blocks.BREWING_STAND, Blocks.CYAN_TERRACOTTA);
        removeLegacyStation(level, Station.GUNSMITH, ModBlocks.GUN_SMITH_TABLE.get(), Blocks.SMITHING_TABLE, Blocks.IRON_BLOCK);
    }

    private void removeLegacyStation(ServerLevel level, Station station, Block... expected) {
        var pos = position(station);
        var state = level.getBlockState(pos);
        if (Arrays.stream(expected).noneMatch(state::is)) return;
        var entity = level.getBlockEntity(pos);
        if (entity instanceof Container contents) Containers.dropContents(level, pos, contents);
        if (entity instanceof LecternBlockEntity lectern && lectern.hasBook()) {
            // The lectern block drops its book when removed.
            level.destroyBlock(pos, true);
        } else {
            level.removeBlock(pos, false);
        }
        var signPos = pos.above();
        if (level.getBlockEntity(signPos) instanceof SignBlockEntity sign
                && sign.getFrontText().getMessage(1, false).equals(station.title())) {
            level.removeBlock(signPos, false);
        }
    }

    Recipe bookRecipe(ItemStack stack) {
        if (!stack.is(Craftov.RECIPE_BOOK.get())) return null;
        List<ResourceLocation> keys = stack.getOrDefault(DataComponents.RECIPES, List.of());
        if (keys.size() != 1 || !keys.getFirst().getNamespace().equals(Craftov.ID)) return null;
        var recipe = recipes.get(keys.getFirst().getPath());
        return recipe != null && recipe.tracked() ? recipe : null;
    }

    void giveStarterMaterials(ServerPlayer player) {
        for (var input : recipes.get(STARTER).inputs()) {
            player.getInventory().placeItemBackInInventory(input.create());
        }
        tell(player, "starter_claimed");
    }

    boolean installBrewing(ServerPlayer player, TeamData team) {
        if (team.brewingInstalled || !Operations.complete(team, Operations.WEST)) return false;
        var inventory = player.getInventory();
        for (ItemStack stack : inventory.items) {
            if (!stack.is(Items.BREWING_STAND)) continue;
            stack.shrink(1);
            inventory.setChanged();
            team.brewingInstalled = true;
            team.setDirty();
            return true;
        }
        return false;
    }

    static void tell(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable("manufacturing.craftov." + key, args));
    }
}
