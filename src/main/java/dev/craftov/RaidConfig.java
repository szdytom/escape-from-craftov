package dev.craftov;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.storage.loot.LootTable;

record RaidConfig(Base base, Map<RaidLayout.Role, List<Module>> modules, Rules rules) {
    static final List<Station> VENDOR_STATIONS = List.of(Station.ARMORER, Station.QUARTERMASTER);
    static final int MAX_TRADE_OFFERS = 27;

    enum Station { STASH, ARMORER, QUARTERMASTER, TASKS, DEPARTURE }
    enum Kind { ITEM, GUN, AMMO, POTION }
    enum Goal { EXTRACT, KILL, VISIT, CARGO, BREACH }
    enum Threat { LOOKOUT, PATROL, WARDEN, MARKSMAN }

    record Base(ResourceLocation structure, BlockPos origin, BlockPos spawn, BlockPos starter,
                Map<Station, BlockPos> stations) {}
    record Module(ResourceLocation structure, RaidLayout.Footprint footprint,
                  List<BlockPos> loot, List<BlockPos> posts) {}
    private static final ResourceLocation CHEST = ResourceLocation.withDefaultNamespace("chest");
    private static final ResourceLocation HEALING_POTION = ResourceLocation.withDefaultNamespace("strong_healing");

    record Trade(Stack stack, int buy, int sell, int unlock) {
        boolean isStorageChest() {
            return stack.kind == Kind.ITEM && stack.id.equals(CHEST);
        }
    }
    record Loot(ResourceKey<LootTable> table, List<Stack> bonus, int bonusChance) {}
    record Enemy(Threat type, String name, ResourceLocation gun, ResourceLocation ammo, int magazine,
                 int health, int armor) {
        int spareRounds(RandomSource random) {
            boolean extra = random.nextInt(10) == 0;
            int minimum = (int) Math.ceil(magazine * (extra ? 2.5 : 1.5));
            int maximum = (int) Math.floor(magazine * (extra ? 3.0 : 2.3));
            return random.nextIntBetweenInclusive(minimum, maximum);
        }
    }
    record Quest(String id, String name, String description, Goal goal, int amount, int reward) {}
    record Rules(List<Stack> starter, ResourceLocation cargo, long funds, int currencyScale, int chestPriceStep,
                 double bulletResistance,
                 Map<Station, List<Trade>> vendors, Map<ResourceLocation, Integer> sell,
                 Map<ResourceLocation, Integer> stackLimits, Map<RaidLayout.Role, Loot> loot,
                 Map<Threat, Enemy> enemies, List<Quest> quests) {
        void addLoot(List<ItemStack> contents, ItemStack stack) {
            Integer limit = stackLimits.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
            if (limit != null && limit < stack.getMaxStackSize()) {
                stack.set(DataComponents.MAX_STACK_SIZE, limit);
            }
            int remaining = stack.getCount();
            while (remaining > 0) {
                int size = Math.min(remaining, stack.getMaxStackSize());
                contents.add(stack.copyWithCount(size));
                remaining -= size;
            }
        }
    }

    record Stack(Kind kind, ResourceLocation id, int count) {
        ItemStack create() {
            return switch (kind) {
                case ITEM -> new ItemStack(BuiltInRegistries.ITEM.get(id), count);
                case GUN -> gun(id, 0);
                case AMMO -> AmmoItemBuilder.create().setId(id).setCount(count).build();
                case POTION -> PotionContents.createItemStack(Items.POTION,
                        BuiltInRegistries.POTION.getHolder(id).orElseThrow()).copyWithCount(count);
            };
        }

        boolean matches(ItemStack stack) {
            return switch (kind) {
                case ITEM -> id.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
                case GUN -> {
                    IGun gun = IGun.getIGunOrNull(stack);
                    yield gun != null && id.equals(gun.getGunId(stack));
                }
                case AMMO -> stack.getItem() instanceof IAmmo ammo && id.equals(ammo.getAmmoId(stack));
                case POTION -> stack.is(Items.POTION)
                        && BuiltInRegistries.POTION.getHolder(id)
                                .map(potion -> stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY)
                                        .is(potion)).orElse(false);
            };
        }

        void validate() {
            boolean valid = switch (kind) {
                case ITEM -> BuiltInRegistries.ITEM.get(id) != Items.AIR;
                case GUN -> count == 1 && TimelessAPI.getCommonGunIndex(id).isPresent();
                case AMMO -> TimelessAPI.getCommonAmmoIndex(id).isPresent();
                case POTION -> BuiltInRegistries.POTION.containsKey(id);
            };
            require(valid && count > 0 && count <= 64, "Invalid item stack " + this);
        }
    }

    static ItemStack gun(ResourceLocation id, int rounds) {
        return GunItemBuilder.create().setId(id).setCount(1).setAmmoCount(rounds)
                .setFireMode(FireMode.SEMI).setAmmoInBarrel(rounds > 0).build();
    }

    static RaidConfig load(MinecraftServer server) throws IOException {
        JsonObject world = read(server, "settlement_layout");
        JsonObject baseJson = world.getAsJsonObject("base");
        var stations = new EnumMap<Station, BlockPos>(Station.class);
        BlockPos origin = pos(baseJson.get("origin"));
        for (Station station : Station.values()) {
            stations.put(station, origin.offset(pos(baseJson.getAsJsonObject("stations")
                    .get(station.name().toLowerCase(java.util.Locale.ROOT)))));
        }
        Base base = new Base(id(baseJson, "structure"), origin, origin.offset(pos(baseJson.get("spawn"))),
                origin.offset(pos(baseJson.get("starter"))), stations);
        require(server.getStructureManager().get(base.structure).isPresent(), "Missing base structure");
        var modules = new EnumMap<RaidLayout.Role, List<Module>>(RaidLayout.Role.class);
        for (JsonElement value : world.getAsJsonArray("modules")) {
            JsonObject module = value.getAsJsonObject();
            ResourceLocation structure = id(module, "id");
            var template = server.getStructureManager().get(structure)
                    .orElseThrow(() -> new IllegalArgumentException("Missing structure " + structure));
            Vec3i size = template.getSize();
            require(size.equals(pos(module.get("size"))), "Template size differs from catalog: " + structure);
            var role = RaidLayout.Role.valueOf(str(module, "role"));
            int maxWidth = role == RaidLayout.Role.HIGH ? 21 : 19;
            int maxDepth = switch (role) {
                case START, EXIT -> 13;
                case HIGH -> 21;
                default -> 19;
            };
            require(size.getX() >= 9 && size.getX() <= maxWidth && size.getZ() >= 9 && size.getZ() <= maxDepth
                    && size.getY() > 3 && size.getY() <= ArenaWorld.HEIGHT, "Incorrect dimensions for " + structure);
            var loot = modulePoints(module, "loot", size, structure);
            var posts = modulePoints(module, "posts", size, structure);
            require(role == RaidLayout.Role.EXIT || !loot.isEmpty(), "Missing loot positions: " + structure);
            int requiredPosts = switch (role) {
                case START, EXIT -> 0;
                case HIGH -> 3;
                default -> 1;
            };
            require(posts.size() >= requiredPosts, "Missing enemy posts: " + structure);
            modules.computeIfAbsent(role, ignored -> new ArrayList<>()).add(new Module(structure,
                    new RaidLayout.Footprint(size.getX(), size.getZ()), loot, posts));
        }
        for (RaidLayout.Role role : RaidLayout.Role.values()) {
            require(modules.containsKey(role), "Missing module role " + role);
        }
        return new RaidConfig(base, modules, loadRules(server));
    }

    private static List<BlockPos> modulePoints(JsonObject module, String key, Vec3i size, ResourceLocation structure) {
        var points = new ArrayList<BlockPos>();
        for (JsonElement value : module.getAsJsonArray(key)) {
            BlockPos offset = pos(value);
            require(offset.getX() > 0 && offset.getX() < size.getX() - 1
                    && offset.getZ() > 0 && offset.getZ() < size.getZ() - 1
                    && offset.getY() > 0 && offset.getY() < size.getY(),
                    "Invalid " + key + " point in " + structure + ": " + offset);
            require(!points.contains(offset), "Duplicate " + key + " point in " + structure);
            points.add(offset);
        }
        return List.copyOf(points);
    }

    private static Rules loadRules(MinecraftServer server) throws IOException {
        JsonObject json = read(server, "district_rules");
        int currencyScale = json.has("currency_scale") ? number(json, "currency_scale") : 1;
        long funds = json.get("funds").getAsLong();
        require(currencyScale > 0 && funds >= 0, "Invalid currency denomination or starting funds");
        int chestPriceStep = json.has("chest_price_step") ? number(json, "chest_price_step")
                : Math.multiplyExact(15, currencyScale);
        require(chestPriceStep > 0, "Invalid chest price step");
        double bulletResistance = json.has("bullet_resistance") ? json.get("bullet_resistance").getAsDouble() : 0.60;
        require(bulletResistance >= 0 && bulletResistance <= 1, "Invalid bullet resistance");
        var vendors = new EnumMap<Station, List<Trade>>(Station.class);
        for (Station station : VENDOR_STATIONS) {
            var offers = new ArrayList<Trade>();
            for (JsonElement value : json.getAsJsonObject("vendors")
                    .getAsJsonArray(station.name().toLowerCase(java.util.Locale.ROOT))) {
                JsonObject offer = value.getAsJsonObject();
                int buy = number(offer, "buy");
                int sell = number(offer, "sell");
                int unlock = number(offer, "unlock");
                require(buy > 0 && sell >= 0 && unlock >= 0, "Invalid trade prices");
                Stack stack = stack(offer.getAsJsonObject("stack"));
                require((long) sell * stack.count < buy, "Buy and resale form a profitable loop: " + stack.id);
                var trade = new Trade(stack, buy, sell, unlock);
                require(!trade.isStorageChest() || stack.count == 1, "Sell storage chests individually");
                offers.add(trade);
            }
            if (station == Station.QUARTERMASTER && offers.stream().noneMatch(Trade::isStorageChest)) {
                offers.add(new Trade(new Stack(Kind.ITEM, CHEST, 1), Math.multiplyExact(20, currencyScale), 0, 0));
            }
            require(offers.size() <= MAX_TRADE_OFFERS, "Too many offers: " + station);
            vendors.put(station, List.copyOf(offers));
        }
        var sell = new LinkedHashMap<ResourceLocation, Integer>();
        json.getAsJsonObject("sell").entrySet().forEach(entry -> {
            var identifier = ResourceLocation.parse(entry.getKey());
            require(BuiltInRegistries.ITEM.get(identifier) != Items.AIR && entry.getValue().getAsInt() > 0,
                    "Invalid resale price: " + identifier);
            sell.put(identifier, entry.getValue().getAsInt());
        });
        var stackLimits = new LinkedHashMap<ResourceLocation, Integer>();
        if (json.has("stack_limits")) {
            json.getAsJsonObject("stack_limits").entrySet().forEach(entry -> {
                var identifier = ResourceLocation.parse(entry.getKey());
                var item = BuiltInRegistries.ITEM.get(identifier);
                int limit = entry.getValue().getAsInt();
                require(item != Items.AIR && limit > 0 && limit <= item.getDefaultMaxStackSize(),
                        "Invalid loot stack limit: " + identifier);
                stackLimits.put(identifier, limit);
            });
        }
        var loot = new EnumMap<RaidLayout.Role, Loot>(RaidLayout.Role.class);
        for (var role : RaidLayout.Role.values()) {
            if (role == RaidLayout.Role.EXIT) continue;
            JsonObject entry = json.getAsJsonObject("loot").getAsJsonObject(role.name());
            var key = ResourceKey.create(Registries.LOOT_TABLE, id(entry, "table"));
            require(server.reloadableRegistries().getLootTable(key) != LootTable.EMPTY, "Missing loot table " + key);
            int chance = number(entry, "chance");
            require(chance >= 0 && chance <= 100, "Invalid bonus chance " + role);
            loot.put(role, new Loot(key, stacks(entry, "bonus"), chance));
        }
        var enemies = new EnumMap<Threat, Enemy>(Threat.class);
        for (JsonElement value : json.getAsJsonArray("enemies")) {
            JsonObject entry = value.getAsJsonObject();
            var enemy = new Enemy(Threat.valueOf(str(entry, "type")), str(entry, "name"),
                    id(entry, "gun"), id(entry, "ammo"), number(entry, "magazine"), number(entry, "health"),
                    number(entry, "armor"));
            new Stack(Kind.GUN, enemy.gun, 1).validate();
            new Stack(Kind.AMMO, enemy.ammo, 1).validate();
            require(enemy.magazine > 1 && enemy.health > 0 && enemy.armor >= 0 && enemy.armor <= 2,
                    "Invalid enemy stats " + enemy.type);
            require(enemies.put(enemy.type, enemy) == null, "Duplicate enemy profile " + enemy.type);
        }
        require(enemies.size() == Threat.values().length, "Missing enemy profile");
        var quests = new ArrayList<Quest>();
        for (JsonElement value : json.getAsJsonArray("quests")) {
            JsonObject entry = value.getAsJsonObject();
            var quest = new Quest(str(entry, "id"), str(entry, "name"), str(entry, "description"),
                    Goal.valueOf(str(entry, "goal")), number(entry, "amount"), number(entry, "reward"));
            require(quest.amount > 0 && quest.reward >= 0, "Invalid contract " + quest.id);
            require(quests.stream().noneMatch(existing -> existing.id.equals(quest.id)), "Duplicate contract " + quest.id);
            quests.add(quest);
        }
        require(!quests.isEmpty() && quests.size() <= 27, "Invalid contract count");
        var cargo = id(json, "cargo");
        new Stack(Kind.ITEM, cargo, 1).validate();
        return new Rules(stacks(json, "starter"), cargo, funds, currencyScale, chestPriceStep, bulletResistance, vendors,
                sell, stackLimits, loot, Map.copyOf(enemies), List.copyOf(quests));
    }

    private static JsonObject read(MinecraftServer server, String file) throws IOException {
        var resource = server.getResourceManager().getResource(Craftov.id("craftov/" + file + ".json"))
                .orElseThrow(() -> new IOException("Install both Craftov datapacks before launching the world"));
        try (Reader reader = resource.openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static List<Stack> stacks(JsonObject json, String key) {
        var result = new ArrayList<Stack>();
        for (JsonElement value : json.getAsJsonArray(key)) result.add(stack(value.getAsJsonObject()));
        require(!result.isEmpty(), "Empty list " + key);
        return List.copyOf(result);
    }

    private static Stack stack(JsonObject json) {
        var kind = Kind.valueOf(str(json, "kind"));
        var id = id(json, "id");
        int count = number(json, "count");
        // Existing worlds may still have an older standalone gameplay pack enabled.
        var stack = kind == Kind.ITEM && id.equals(Craftov.id("dressing"))
                ? new Stack(Kind.POTION, HEALING_POTION, count) : new Stack(kind, id, count);
        stack.validate();
        return stack;
    }

    private static BlockPos pos(JsonElement value) {
        var coordinates = value.getAsJsonArray();
        require(coordinates.size() == 3, "Expected three coordinates: " + value);
        return new BlockPos(coordinates.get(0).getAsInt(), coordinates.get(1).getAsInt(), coordinates.get(2).getAsInt());
    }

    private static ResourceLocation id(JsonObject json, String key) {
        return ResourceLocation.parse(str(json, key));
    }

    private static String str(JsonObject json, String key) {
        return json.get(key).getAsString();
    }

    private static int number(JsonObject json, String key) {
        return json.get(key).getAsInt();
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }
}
