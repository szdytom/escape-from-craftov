package dev.craftov;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import dev.searchablecrates.LootCrateBlock;
import dev.searchablecrates.SearchableCrates;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedEntry;
import net.minecraft.util.random.WeightedRandom;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.storage.loot.LootTable;

record RaidConfig(Base base, District yard, District cinder, Rules rules, Map<CinderEnemy, Enemy> cinderEnemies,
                  Map<ResourceLocation, List<BlockPos>> archives) {
    private static final ResourceKey<LootTable> FOOD_CRATE_TABLE = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(Craftov.ID, "food_crate"));
    static final ResourceKey<LootTable> LATE_FOOD_CRATE_TABLE = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(Craftov.ID, "late_food_crate"));
    static final int IRON_NUGGET_VALUE = 100;
    static final List<Trade> CURRENCY_TRADES = List.of(
            currencyTrade("iron_nugget", IRON_NUGGET_VALUE),
            currencyTrade("iron_ingot", 9 * IRON_NUGGET_VALUE),
            currencyTrade("iron_block", 81 * IRON_NUGGET_VALUE));
    static final Trade SAND_TRADE = new Trade(new Stack(Kind.ITEM, ResourceLocation.withDefaultNamespace("sand"), 1),
            200, 0, 0, TradeGate.SAND);
    private static final Trade EXPERIENCE_BOTTLE_TRADE = new Trade(
            new Stack(Kind.ITEM, ResourceLocation.withDefaultNamespace("experience_bottle"), 1),
            6_000, 900, 0, TradeGate.DRAW_ORNAMENT);
    static final List<Station> VENDOR_STATIONS = List.of(Station.ARMORER, Station.QUARTERMASTER);
    static final int MAX_ATTACHMENT_PRICES = 4096;
    static final int MAX_GUN_PRICES = 4096;
    static final int MAX_AMMO_PRICES = 4096;
    private static final int MIN_LOOT_MAGAZINE = 20;
    private static final Map<RaidDestination, Double> DEFAULT_BULLET_RESISTANCE = Map.of(
            RaidDestination.YARD, 0.60, RaidDestination.CINDER, 0.50, RaidDestination.SNOW, 0.40);

    enum Station { ARMORER, QUARTERMASTER, TASKS, DEPARTURE }
    enum Kind { ITEM, GUN, AMMO, POTION, ATTACHMENT }
    enum TradeGate {
        NONE, CINDER_UNLOCKED, SNOW_EXTRACTED,
        SNOW_SUPPLY(Operations.SNOW_SUPPLY, 0),
        AMMO_REPLICATION(Operations.AMMO_REPLICATION, 0),
        DESERT_EAGLE_REPLICATION(Operations.DESERT_EAGLE_REPLICATION, 0),
        UZI("old_guns", 1), MP5A5("bridge_plates", 1), M1897("yard_m1897", 1), M870("yard_m870", 1),
        AMMO_45("overdue_parcel", 1), LONG_LOAD(Operations.REPAIR_GUN, 1),
        SKS("yard_sks", 2), IRON_HELMET("yard_iron_helmet", 2), IRON_CHESTPLATE("yard_iron_chestplate", 2),
        IRON_LEGGINGS("yard_iron_leggings", 2), IRON_BOOTS("yard_iron_boots", 2), STRONG_LOAD("display_samples", 2),
        AK47("yard_ak47", 3), TYPE81("yard_type81", 3), M700("yard_m700", 3), AMMO_30_06("yard_30_06", 3),
        AMMO_556("dock_manifest", 3), G36K("river_watch", 3), M4A1("citadel_supplier", 4),
        DRAW_ORNAMENT(Operations.DRAW_ORNAMENT, 0), LEATHER("wobbly_stool", 0),
        FISHING_REGEN(Operations.FISH_LAVA_DOWN, 0), SAND(Operations.CROSSBOW_TNT, 0),
        KILN_SUPPLIES(Operations.KILN_SUPPLIES, 0), SENTRY_SALVAGE(Operations.SENTRY_SALVAGE, 0),
        SENTRY_BYPASS(Operations.SENTRY_BYPASS, 0);

        final String quest;
        final int legacyTier;

        TradeGate() { this(null, 0); }

        TradeGate(String quest, int legacyTier) {
            this.quest = quest;
            this.legacyTier = legacyTier;
        }

        static TradeGate parse(String name) {
            return name.equals("LOAD_BOOST") ? DRAW_ORNAMENT : valueOf(name);
        }
    }
    enum Threat { LOOKOUT, PATROL, WARDEN, MARKSMAN }
    enum WeaponStyle { STANDARD, SMG, SEMI_RIFLE, BURST_RIFLE, SUPPORT, SHOTGUN, BOLT_ACTION, CROSSBOW, ROCKET }
    enum CinderEnemy {
        PATROL, BELL_SENTRY, BRIDGE_GUARD, FURNACE_WARDEN, BOMBER, BRIDGE_SMG, BRIDGE_MG;

        boolean bridgeSentry() { return this == BRIDGE_SMG || this == BRIDGE_MG; }
    }
    enum Loadout { INDOOR_SCAVENGER, YARD_INDOOR, CINDER_INDOOR, CINDER_ROAD, CINDER_WARDEN, CINDER_MARKSMAN,
        YARD_SUPPORT, CINDER_SUPPORT, MERCENARY, PISTOL_SENTRY, OUTDOOR_PATROL, SMG_ROAD_PATROL }

    record Base(ResourceLocation structure, BlockPos origin, BlockPos spawn, BlockPos trader,
                Map<Station, BlockPos> stations) {}
    record Module(ResourceLocation structure, RaidLayout.Footprint footprint,
                  List<BlockPos> loot, List<BlockPos> posts, List<CinderSentries.Mount> sentryMounts,
                  int deploymentFloor, int controlX, int controlFloor, int controlDepth) {}
    record District(Map<RaidLayout.Role, List<Module>> modules, Map<RaidLayout.Role, DistrictLoot> loot) {}
    static final ResourceLocation CHEST = ResourceLocation.withDefaultNamespace("chest");

    private static Trade currencyTrade(String item, int price) {
        return new Trade(new Stack(Kind.ITEM, ResourceLocation.withDefaultNamespace(item), 1), price, price, 0);
    }

    static Trade currencyTrade(ResourceLocation item) {
        for (var trade : CURRENCY_TRADES) {
            if (trade.stack.id.equals(item)) return trade;
        }
        return null;
    }

    record Trade(Stack stack, int buy, int sell, int unlock, TradeGate gate) {
        Trade(Stack stack, int buy, int sell, int unlock) {
            this(stack, buy, sell, unlock, TradeGate.NONE);
        }

        boolean isStorageDisk() {
            return stack.kind == Kind.ITEM && stack.id.equals(StorageDisk.SMALL);
        }
    }
    record LootPool(List<Stack> items, int rolls, int extraChance) {}
    record Loot(ResourceKey<LootTable> table, List<LootPool> pools) {}
    record DistrictLoot(Loot mixed, Map<ResourceLocation, Loot> variants) {
        Loot forBlock(ResourceLocation block) {
            return variants.getOrDefault(block, mixed);
        }
    }
    record Enemy(Threat type, String name, int health, int armor, List<Weapon> weapons, int totalWeight) {
        Weapon chooseWeapon(RandomSource random) {
            if (weapons.size() == 1) return weapons.getFirst();
            int roll = random.nextInt(totalWeight);
            for (Weapon weapon : weapons) {
                roll -= weapon.weight();
                if (roll < 0) return weapon;
            }
            throw new IllegalStateException("Invalid weapon weights for " + type);
        }

        Weapon weaponFor(ItemStack stack) {
            for (Weapon weapon : weapons) {
                if (weapon.item().matches(stack)) return weapon;
            }
            return null;
        }

        Enemy withStyle(WeaponStyle style) {
            var matching = weapons.stream().filter(weapon -> weapon.style() == style).toList();
            if (matching.isEmpty()) return this;
            return new Enemy(type, name, health, armor, matching, matching.stream().mapToInt(Weapon::weight).sum());
        }

        Enemy withWeapons(Enemy loadout) {
            return new Enemy(type, name, health, armor, loadout.weapons, loadout.totalWeight);
        }
    }

    sealed interface Weapon permits Gun, Crossbow {
        Stack item();
        int weight();
        WeaponStyle style();
        ItemStack createWeapon(HolderLookup.Provider registries, RandomSource random);
    }

    record GunAttachment(Stack item, AttachmentType slot) {}

    record GunAttachmentPool(int chance, List<WeightedEntry.Wrapper<GunAttachment>> options) {
        boolean install(HolderLookup.Provider registries, ItemStack weapon, IGun gun, RandomSource random) {
            if (chance == 0 || random.nextInt(100) >= chance) return false;
            var available = options.stream().filter(option ->
                    DefaultAssets.isEmptyAttachmentId(gun.getAttachmentId(weapon, option.data().slot()))).toList();
            var selected = WeightedRandom.getRandomItem(random, available);
            if (selected.isEmpty()) return false;
            gun.installAttachment(registries, weapon, selected.get().data().item().create());
            return true;
        }
    }

    record Gun(Stack item, ResourceLocation ammo, int magazine, boolean chambered, FireMode fireMode,
               FireMode legacyFireMode, boolean automatic,
               int weight, WeaponStyle style, GunAttachmentPool attachments, GunAttachmentPool secondaryAttachments,
               int maxSpareAmmo) implements Weapon {
        @Override
        public ItemStack createWeapon(HolderLookup.Provider registries, RandomSource random) {
            return createWeapon(registries, random, ItemStack.EMPTY);
        }

        ItemStack createWeapon(HolderLookup.Provider registries, RandomSource random, ItemStack priorityAttachment) {
            ItemStack weapon = gunBuilder(item.id, fireMode).build();
            loadMagazine(weapon);
            if (weapon.getItem() instanceof IGun gun) {
                if (!priorityAttachment.isEmpty()) gun.installAttachment(registries, weapon, priorityAttachment);
                if (attachments != null && attachments.install(registries, weapon, gun, random)
                        && secondaryAttachments != null) {
                    secondaryAttachments.install(registries, weapon, gun, random);
                }
            }
            return weapon;
        }

        boolean loadMagazine(ItemStack stack) {
            var gunItem = IGun.getIGunOrNull(stack);
            if (gunItem == null || !item.id.equals(gunItem.getGunId(stack))) return false;
            gunItem.setCurrentAmmoCount(stack, chambered ? magazine - 1 : magazine);
            gunItem.setBulletInBarrel(stack, chambered);
            return true;
        }

        void applyFireMode(ItemStack stack) {
            var gunItem = IGun.getIGunOrNull(stack);
            if (gunItem != null && gunItem.getFireMode(stack) != fireMode) gunItem.setFireMode(stack, fireMode);
        }

        ItemStack lootAmmo(ItemStack weapon, RandomSource random) {
            int budget = ammoBudget(style, magazine, maxSpareAmmo, random);
            return looseGunAmmo(weapon, ammo, budget);
        }
    }

    static int ammoBudget(WeaponStyle style, int magazine, int cap, RandomSource random) {
        if (style == WeaponStyle.ROCKET) return random.nextIntBetweenInclusive(2, 4);
        int lootMagazine = Math.max(MIN_LOOT_MAGAZINE, magazine);
        int maximum = Math.min(lootMagazine, cap);
        int minimum = Math.min(Math.ceilDiv(lootMagazine, 2), maximum);
        return random.nextIntBetweenInclusive(minimum, maximum);
    }

    static int sentryAmmoBudget(int magazine, RandomSource random) {
        int lootMagazine = Math.max(MIN_LOOT_MAGAZINE, magazine);
        return random.nextIntBetweenInclusive(lootMagazine, lootMagazine + lootMagazine / 2);
    }

    static int crossbowArrowBudget(RandomSource random) {
        return random.nextIntBetweenInclusive(8, 12);
    }

    static ItemStack looseGunAmmo(ItemStack weapon, ResourceLocation ammo, int budget) {
        var gun = (IGun) weapon.getItem();
        int count = looseRoundCount(budget, gun.getCurrentAmmoCount(weapon), gun.hasBulletInBarrel(weapon));
        return count == 0 ? ItemStack.EMPTY : new Stack(Kind.AMMO, ammo, count).create();
    }

    static int looseRoundCount(int budget, int magazineRounds, boolean chambered) {
        return Math.max(0, budget - Math.max(0, magazineRounds) - (chambered ? 1 : 0));
    }

    record Crossbow(int weight) implements Weapon {
        private static final Stack ITEM = new Stack(Kind.ITEM, ResourceLocation.withDefaultNamespace("crossbow"), 1);

        @Override
        public Stack item() {
            return ITEM;
        }

        @Override
        public WeaponStyle style() {
            return WeaponStyle.CROSSBOW;
        }

        @Override
        public ItemStack createWeapon(HolderLookup.Provider registries, RandomSource random) {
            return ITEM.create();
        }
    }

    record Rules(List<Stack> starter, List<Stack> repeatStarter, ResourceLocation cargo, long funds,
                 Map<RaidDestination, Double> bulletResistanceByDestination, float raidExhaustionPerMinute,
                 Map<Station, List<Trade>> vendors, Map<ResourceLocation, Integer> sell,
                 Map<ResourceLocation, Integer> attachmentSell, Map<ResourceLocation, Integer> gunSell,
                 Map<ResourceLocation, Integer> gunDurability,
                 Map<ResourceLocation, Integer> ammoSell, Map<ResourceLocation, Integer> potionSell,
                 Map<ResourceLocation, Integer> arrowSell,
                 Map<ResourceLocation, Integer> stackLimits, Map<Threat, Enemy> enemies, Map<Loadout, Enemy> loadouts,
                 NpcValueLoot npcValueLoot) {
        double bulletResistance(RaidDestination destination) {
            return bulletResistanceByDestination.get(destination);
        }

        Enemy loadout(Loadout loadout, Enemy fallback) {
            return loadouts.getOrDefault(loadout, fallback);
        }

        void applyLootStackLimit(ItemStack stack) {
            Integer limit = stackLimits.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
            if (limit != null && limit < stack.getMaxStackSize()) {
                stack.set(DataComponents.MAX_STACK_SIZE, limit);
            }
        }

        void addLoot(List<ItemStack> contents, ItemStack stack) {
            applyLootStackLimit(stack);
            int remaining = stack.getCount();
            while (remaining > 0) {
                int size = Math.min(remaining, stack.getMaxStackSize());
                contents.add(stack.copyWithCount(size));
                remaining -= size;
            }
        }
    }

    record Stack(Kind kind, ResourceLocation id, int count) {
        boolean isCurrency() {
            return kind == Kind.ITEM && currencyTrade(id) != null;
        }

        Component displayName() {
            String key = switch (kind) {
                case GUN -> TimelessAPI.getCommonGunIndex(id).map(index -> index.getPojo().getName()).orElse(null);
                case AMMO -> TimelessAPI.getCommonAmmoIndex(id).map(index -> index.getPojo().getName()).orElse(null);
                case ATTACHMENT -> TimelessAPI.getCommonAttachmentIndex(id).map(index -> index.getPojo().getName()).orElse(null);
                case POTION -> switch (id.toString()) {
                    case "minecraft:long_swiftness" -> "manufacturing.craftov.potion.long_swiftness";
                    case "minecraft:strong_swiftness" -> "manufacturing.craftov.potion.strong_swiftness";
                    case "minecraft:long_night_vision" -> "manufacturing.craftov.potion.long_night_vision";
                    default -> null;
                };
                case ITEM -> null;
            };
            return key == null ? create().getHoverName() : Component.translatableWithFallback(key, id.getPath());
        }

        ItemStack create() {
            return switch (kind) {
                case ITEM -> new ItemStack(BuiltInRegistries.ITEM.get(id), count);
                case GUN -> TimelessAPI.getCommonGunIndex(id)
                        .map(index -> gunBuilder(id, preferredFireMode(index.getGunData().getFireModeSet())).build())
                        .orElse(ItemStack.EMPTY);
                case AMMO -> AmmoItemBuilder.create().setId(id).setCount(count).build();
                case POTION -> PotionContents.createItemStack(Items.POTION,
                        BuiltInRegistries.POTION.getHolder(id).orElseThrow()).copyWithCount(count);
                case ATTACHMENT -> AttachmentItemBuilder.create().setId(id).build();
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
                case ATTACHMENT -> stack.getItem() instanceof IAttachment attachment
                        && id.equals(attachment.getAttachmentId(stack));
            };
        }

        void validate() {
            boolean valid = switch (kind) {
                case ITEM -> BuiltInRegistries.ITEM.get(id) != Items.AIR;
                case GUN -> count == 1 && TimelessAPI.getCommonGunIndex(id).isPresent();
                case AMMO -> TimelessAPI.getCommonAmmoIndex(id).isPresent();
                case POTION -> BuiltInRegistries.POTION.containsKey(id);
                case ATTACHMENT -> count == 1 && TimelessAPI.getCommonAttachmentIndex(id).isPresent();
            };
            require(valid && count > 0 && count <= 64, "Invalid item stack " + this);
        }
    }

    private static GunItemBuilder gunBuilder(ResourceLocation id, FireMode fireMode) {
        return GunItemBuilder.create().setId(id).setCount(1).setFireMode(fireMode);
    }

    private static FireMode preferredFireMode(List<FireMode> supported) {
        return supported.contains(FireMode.SEMI) ? FireMode.SEMI : supported.getFirst();
    }

    District district(RaidDestination destination) {
        return switch (destination) {
            case YARD -> yard;
            case CINDER -> cinder;
            case SNOW -> null;
        };
    }

    static RaidConfig load(MinecraftServer server) throws IOException {
        JsonObject world = read(server, "settlement_layout");
        JsonObject baseJson = world.getAsJsonObject("base");
        var stations = new EnumMap<Station, BlockPos>(Station.class);
        BlockPos origin = pos(baseJson.get("origin"));
        var stationData = baseJson.getAsJsonObject("stations");
        for (Station station : Station.values()) {
            var local = stationData.get(station.name().toLowerCase(java.util.Locale.ROOT));
            BlockPos offset = local == null ? switch (station) {
                case ARMORER -> new BlockPos(10, 1, 4);
                case QUARTERMASTER -> new BlockPos(16, 1, 4);
                default -> throw new IOException("Missing base station: " + station);
            } : pos(local);
            stations.put(station, origin.offset(offset));
        }
        BlockPos trader = baseJson.has("trader") ? origin.offset(pos(baseJson.get("trader"))) : stations.get(Station.QUARTERMASTER);
        Base base = new Base(id(baseJson, "structure"), origin, origin.offset(pos(baseJson.get("spawn"))), trader, Map.copyOf(stations));
        require(server.getStructureManager().get(base.structure).isPresent(), "Missing base structure");
        var cinder = read(server, "cinder_layout");
        var rules = read(server, "district_rules");
        var cinderEnemies = read(server, "cinder_enemies");
        var bridgeSentries = read(server, "cinder_bridge_sentries");
        var profiles = new EnumMap<CinderEnemy, Enemy>(CinderEnemy.class);
        for (var role : CinderEnemy.values()) {
            var source = role.bridgeSentry() ? bridgeSentries : cinderEnemies;
            profiles.put(role, enemy(source.getAsJsonObject(role.name()), !role.bridgeSentry()));
        }
        var archives = new LinkedHashMap<ResourceLocation, List<BlockPos>>();
        for (String name : List.of("yard_archives", "cinder_archives")) {
            read(server, name).entrySet().forEach(entry -> {
                var points = new ArrayList<BlockPos>();
                entry.getValue().getAsJsonArray().forEach(point -> points.add(pos(point)));
                archives.put(ResourceLocation.parse(entry.getKey()), List.copyOf(points));
            });
        }
        var npcLootConfig = rules.getAsJsonObject("npc_value_loot");
        // Older gameplay packs may omit NPC value loot. Pots still use the default pools.
        var npcLoot = npcLootConfig == null ? NpcValueLoot.load(read(server, "npc_value_loot"), false)
                : NpcValueLoot.load(npcLootConfig, true);
        return new RaidConfig(base, new District(loadModules(server, world, 24, 16, 28),
                loadLoot(server, rules.getAsJsonObject("loot"), FOOD_CRATE_TABLE)),
                new District(loadModules(server, cinder, 27, 24, 29),
                        loadLoot(server, cinder.getAsJsonObject("loot"), LATE_FOOD_CRATE_TABLE)),
                loadRules(rules, npcLoot), Map.copyOf(profiles), Map.copyOf(archives));
    }

    static Gun snowGun(Stack stack, WeaponStyle style, FireMode mode, int spare, int magazineCap) {
        var gun = new JsonObject();
        gun.addProperty("gun", stack.id().toString());
        gun.addProperty("style", style.name());
        gun.addProperty("fire_mode", mode.name());
        gun.addProperty("max_spare_ammo", spare);
        if (magazineCap > 0) {
            int capacity = TimelessAPI.getCommonGunIndex(stack.id()).orElseThrow().getGunData().getAmmoAmount();
            gun.addProperty("magazine", Math.min(capacity, magazineCap));
        }
        return (Gun) weapon(gun, true);
    }

    private static Map<RaidLayout.Role, List<Module>> loadModules(MinecraftServer server, JsonObject world,
                                                                int maxWidth, int maxHeight, int maxDepth) {
        var modules = new EnumMap<RaidLayout.Role, List<Module>>(RaidLayout.Role.class);
        for (JsonElement value : world.getAsJsonArray("modules")) {
            JsonObject module = value.getAsJsonObject();
            ResourceLocation structure = id(module, "id");
            var template = server.getStructureManager().get(structure)
                    .orElseThrow(() -> new IllegalArgumentException("Missing structure " + structure));
            Vec3i size = template.getSize();
            require(size.equals(pos(module.get("size"))), "Template size differs from catalog: " + structure);
            var role = RaidLayout.Role.valueOf(str(module, "role"));
            require(size.getX() >= 9 && size.getX() <= maxWidth && size.getZ() >= 9 && size.getZ() <= maxDepth
                    && size.getY() > 3 && size.getY() <= maxHeight, "Incorrect dimensions for " + structure);
            var loot = modulePoints(module, "loot", size, structure);
            var posts = modulePoints(module, "posts", size, structure);
            var sentryMounts = sentryMounts(module.getAsJsonArray("sentry_mounts"), size, structure);
            require(role == RaidLayout.Role.EXIT || !loot.isEmpty(), "Missing loot positions: " + structure);
            int requiredPosts = switch (role) {
                case START, EXIT -> 0;
                case HIGH -> 3;
                default -> 1;
            };
            require(posts.size() >= requiredPosts, "Missing enemy posts: " + structure);
            int deploymentFloor = module.has("deployment_floor") ? module.get("deployment_floor").getAsInt() : 0;
            int controlX = module.has("control_x") ? module.get("control_x").getAsInt() : size.getX() / 2;
            require(deploymentFloor >= 0 && deploymentFloor + 2 < size.getY(), "Invalid deployment floor: " + structure);
            require(controlX > 0 && controlX < size.getX() - 1, "Invalid control position: " + structure);
            int controlFloor = module.has("control_floor") ? module.get("control_floor").getAsInt() : 0;
            int controlDepth = module.has("control_depth") ? module.get("control_depth").getAsInt() : 6;
            require(controlDepth > 0 && controlDepth < size.getZ() - 1, "Invalid control depth: " + structure);
            require(controlFloor >= 0 && controlFloor + 2 < size.getY(), "Invalid control floor: " + structure);
            modules.computeIfAbsent(role, ignored -> new ArrayList<>()).add(new Module(structure,
                    new RaidLayout.Footprint(size.getX(), size.getZ()), loot, posts, sentryMounts,
                    deploymentFloor, controlX, controlFloor, controlDepth));
        }
        for (RaidLayout.Role role : RaidLayout.Role.values()) {
            require(modules.containsKey(role), "Missing module role " + role);
        }
        modules.replaceAll((role, choices) -> List.copyOf(choices));
        return Map.copyOf(modules);
    }

    static List<CinderSentries.Mount> sentryMounts(JsonArray entries, Vec3i size, ResourceLocation structure) {
        if (entries == null) return List.of();
        var mounts = new ArrayList<CinderSentries.Mount>();
        for (var value : entries) {
            var mount = value.getAsJsonObject();
            var offset = pos(mount.get("pos"));
            var facing = Direction.byName(str(mount, "facing"));
            require(facing != null && facing.getAxis().isHorizontal() && offset.getX() >= 0
                            && offset.getX() < size.getX() && offset.getZ() >= 0 && offset.getZ() < size.getZ()
                            && offset.getY() >= 3 && offset.getY() < size.getY() - 1,
                    "Invalid sentry mount in " + structure + ": " + mount);
            require(mounts.stream().noneMatch(existing -> existing.offset().equals(offset)),
                    "Duplicate sentry mount in " + structure + ": " + offset);
            mounts.add(new CinderSentries.Mount(offset, facing));
        }
        return List.copyOf(mounts);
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

    private static Rules loadRules(JsonObject json, NpcValueLoot npcLoot) {
        int currencyScale = json.has("currency_scale") ? number(json, "currency_scale") : 1;
        long funds = json.get("funds").getAsLong();
        require(currencyScale > 0 && funds >= 0, "Invalid currency denomination or starting funds");
        var bulletResistance = loadBulletResistance(json);
        float raidExhaustionPerMinute = json.has("raid_exhaustion_per_minute")
                ? json.get("raid_exhaustion_per_minute").getAsFloat() : 4.0F;
        require(Float.isFinite(raidExhaustionPerMinute) && raidExhaustionPerMinute >= 0,
                "Invalid raid_exhaustion_per_minute");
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
                if (stack.isCurrency()) continue;
                if (stack.kind == Kind.ITEM && (stack.id.equals(CHEST) || stack.id.equals(StorageDisk.LARGE)
                        || stack.id.equals(StorageDisk.NATIVE))) continue;
                require((long) sell * stack.count < buy, "Buy and resale form a profitable loop: " + stack.id);
                var gate = offer.has("gate") ? TradeGate.parse(str(offer, "gate")) : TradeGate.NONE;
                var trade = new Trade(stack, buy, sell, unlock, gate);
                require(!trade.isStorageDisk() || stack.count == 1 && station == Station.QUARTERMASTER
                        && offers.stream().noneMatch(Trade::isStorageDisk), "Sell one storage disk at the quartermaster");
                offers.add(trade);
            }
            if (station == Station.QUARTERMASTER && offers.stream().noneMatch(Trade::isStorageDisk)) {
                offers.add(new Trade(new Stack(Kind.ITEM, StorageDisk.SMALL, 1), 14_000, 0, 0));
            }
            // Keep the quest reward available with older standalone gameplay packs.
            if (station == Station.QUARTERMASTER) offers.add(SAND_TRADE);
            vendors.put(station, offers);
        }
        // Older standalone gameplay packs may lack the bottle offer.
        if (vendors.values().stream().flatMap(List::stream).noneMatch(offer ->
                offer.stack.kind == Kind.ITEM && offer.stack.id.equals(EXPERIENCE_BOTTLE_TRADE.stack.id))) {
            vendors.get(Station.QUARTERMASTER).add(EXPERIENCE_BOTTLE_TRADE);
        }
        vendors.replaceAll((station, offers) -> List.copyOf(offers));
        var sell = new LinkedHashMap<ResourceLocation, Integer>();
        json.getAsJsonObject("sell").entrySet().forEach(entry -> {
            var identifier = ResourceLocation.parse(entry.getKey());
            require(BuiltInRegistries.ITEM.get(identifier) != Items.AIR && entry.getValue().getAsInt() > 0,
                    "Invalid resale price: " + identifier);
            sell.put(identifier, entry.getValue().getAsInt());
        });
        // Standalone gameplay packs from earlier releases can override the bundled rules.
        sell.putIfAbsent(EXPERIENCE_BOTTLE_TRADE.stack.id, EXPERIENCE_BOTTLE_TRADE.sell);
        sell.computeIfAbsent(BuiltInRegistries.ITEM.getKey(Items.HEAVY_WEIGHTED_PRESSURE_PLATE),
                plate -> Math.multiplyExact(9, currencyScale));
        sell.computeIfAbsent(Craftov.HEAVY_CORE.getId(), core ->
                sell.getOrDefault(BuiltInRegistries.ITEM.getKey(Items.JUKEBOX), 243_000));
        var attachmentSell = new LinkedHashMap<ResourceLocation, Integer>();
        if (json.has("attachment_sell")) {
            json.getAsJsonObject("attachment_sell").entrySet().forEach(entry -> {
                var identifier = ResourceLocation.parse(entry.getKey());
                int price = entry.getValue().getAsInt();
                new Stack(Kind.ATTACHMENT, identifier, 1).validate();
                require(price > 0, "Invalid attachment resale price " + identifier);
                attachmentSell.put(identifier, price);
            });
            require(attachmentSell.size() <= MAX_ATTACHMENT_PRICES, "Too many attachment resale prices");
            for (var offers : vendors.values()) {
                for (var offer : offers) {
                    if (offer.stack.kind == Kind.ATTACHMENT && offer.sell == 0) {
                        int price = attachmentSell.getOrDefault(offer.stack.id, 0);
                        require((long) price * offer.stack.count < offer.buy,
                                "Buy and resale form a profitable loop: " + offer.stack.id);
                    }
                }
            }
        }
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
        var gunSell = new LinkedHashMap<ResourceLocation, Integer>();
        if (json.has("gun_sell")) {
            json.getAsJsonObject("gun_sell").entrySet().forEach(entry -> {
                var identifier = ResourceLocation.parse(entry.getKey());
                int price = entry.getValue().getAsInt();
                require(TimelessAPI.getCommonGunIndex(identifier).isPresent() && price > 0,
                        "Invalid gun resale price " + identifier);
                gunSell.put(identifier, price);
            });
            require(gunSell.size() <= MAX_GUN_PRICES, "Too many gun resale prices");
            for (var offers : vendors.values()) {
                for (var offer : offers) {
                    if (offer.stack.kind == Kind.GUN && offer.sell == 0) {
                        int price = gunSell.getOrDefault(offer.stack.id, 0);
                        require((long) price * offer.stack.count < offer.buy, "Buy and resale form a profitable loop: " + offer.stack.id);
                    }
                }
            }
        }
        var ammoSell = loadResalePrices(json, "ammo_sell", Kind.AMMO, MAX_AMMO_PRICES, vendors);
        var potionSell = loadResalePrices(json, "potion_sell", Kind.POTION, BuiltInRegistries.POTION.size(), vendors);
        var enemies = new EnumMap<Threat, Enemy>(Threat.class);
        for (JsonElement value : json.getAsJsonArray("enemies")) {
            var enemy = enemy(value.getAsJsonObject());
            require(enemies.put(enemy.type, enemy) == null, "Duplicate enemy profile " + enemy.type);
        }
        require(enemies.size() == Threat.values().length, "Missing enemy profile");
        var loadouts = new EnumMap<Loadout, Enemy>(Loadout.class);
        if (json.has("loadouts")) {
            json.getAsJsonObject("loadouts").entrySet().forEach(entry ->
                    loadouts.put(Loadout.valueOf(entry.getKey()), enemy(entry.getValue().getAsJsonObject())));
        }
        var cargo = id(json, "cargo");
        new Stack(Kind.ITEM, cargo, 1).validate();
        var starter = stacks(json, "starter");
        var repeatStarter = json.has("repeat_starter") ? stacks(json, "repeat_starter") : starter;
        sell.putIfAbsent(CHEST, 3_000);
        sell.putIfAbsent(ResourceLocation.withDefaultNamespace("book"), 800);
        sell.putIfAbsent(ResourceLocation.withDefaultNamespace("glow_ink_sac"), 450);
        sell.putIfAbsent(ResourceLocation.withDefaultNamespace("oak_sign"), 120);
        return new Rules(starter, repeatStarter, cargo, funds, bulletResistance,
                raidExhaustionPerMinute, vendors, sell, Map.copyOf(attachmentSell), Map.copyOf(gunSell),
                loadGunDurability(json),
                ammoSell, potionSell, loadArrowSell(json), stackLimits, Map.copyOf(enemies), Map.copyOf(loadouts), npcLoot);
    }

    static Map<RaidDestination, Double> loadBulletResistance(JsonObject rules) {
        var configured = rules.get("bullet_resistance");
        if (configured == null) return DEFAULT_BULLET_RESISTANCE;

        var values = new EnumMap<>(DEFAULT_BULLET_RESISTANCE);
        if (configured.isJsonObject()) {
            for (var entry : configured.getAsJsonObject().entrySet()) {
                var destination = RaidDestination.valueOf(entry.getKey());
                values.put(destination, readBulletResistance(entry.getValue(), "bullet_resistance." + destination));
            }
        } else {
            double legacyValue = readBulletResistance(configured, "bullet_resistance");
            values.replaceAll((destination, previous) -> legacyValue);
        }
        return Map.copyOf(values);
    }

    private static double readBulletResistance(JsonElement value, String key) {
        require(value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber(), key + " must be a number");
        double resistance = value.getAsDouble();
        require(resistance >= 0 && resistance <= 1, key + " must be between 0 and 1");
        return resistance;
    }

    private static Map<ResourceLocation, Integer> loadGunDurability(JsonObject rules) {
        if (!rules.has("gun_max_durability")) return Map.of();
        var entries = rules.getAsJsonObject("gun_max_durability");
        require(entries.size() <= MAX_GUN_PRICES, "Too many gun durability overrides");
        var values = new LinkedHashMap<ResourceLocation, Integer>();
        for (var entry : entries.entrySet()) {
            var id = ResourceLocation.parse(entry.getKey());
            int maximum = entry.getValue().getAsBigDecimal().intValueExact();
            require(TimelessAPI.getCommonGunIndex(id).isPresent()
                            && maximum >= 2 && maximum <= GunDurability.MAXIMUM_LIMIT,
                    "Invalid maximum durability for " + id);
            values.put(id, maximum);
        }
        return Map.copyOf(values);
    }

    static Map<ResourceLocation, Integer> loadArrowSell(JsonObject rules) {
        if (!rules.has("arrow_sell")) return Map.of();
        var prices = new LinkedHashMap<ResourceLocation, Integer>();
        var entries = rules.getAsJsonObject("arrow_sell");
        require(entries.size() <= BuiltInRegistries.POTION.size() + 1, "Too many prices in arrow_sell");
        entries.entrySet().forEach(entry -> {
            var id = ResourceLocation.parse(entry.getKey());
            int price = entry.getValue().getAsInt();
            require(price > 0 && (BuiltInRegistries.POTION.containsKey(id) || CrossbowLoadout.LEVITATION_ARROW_ID.equals(id)),
                    "Invalid arrow resale price for " + id);
            prices.put(id, price);
        });
        return Map.copyOf(prices);
    }

    private static Map<ResourceLocation, Integer> loadResalePrices(JsonObject rules, String key, Kind kind, int limit,
                                                                    Map<Station, List<Trade>> vendors) {
        if (!rules.has(key)) return Map.of();
        var prices = new LinkedHashMap<ResourceLocation, Integer>();
        var entries = rules.getAsJsonObject(key);
        require(entries.size() <= limit, "Too many prices in " + key);
        entries.entrySet().forEach(entry -> {
            var id = ResourceLocation.parse(entry.getKey());
            int price = entry.getValue().getAsInt();
            new Stack(kind, id, 1).validate();
            require(price > 0, "Invalid resale price for " + id);
            prices.put(id, price);
        });
        for (var offers : vendors.values()) {
            for (var offer : offers) {
                if (offer.stack.kind != kind || offer.sell != 0) continue;
                int price = prices.getOrDefault(offer.stack.id, 0);
                require((long) price * offer.stack.count < offer.buy, "Buy and resale form a profitable loop: " + offer.stack.id);
            }
        }
        return Map.copyOf(prices);
    }

    private static Map<RaidLayout.Role, DistrictLoot> loadLoot(MinecraftServer server, JsonObject json,
                                                             ResourceKey<LootTable> foodTable) {
        var loot = new EnumMap<RaidLayout.Role, DistrictLoot>(RaidLayout.Role.class);
        var foodCrate = SearchableCrates.FOOD_CRATE.getId();
        var barrel = SearchableCrates.LOOT_BARREL.getId();
        var barrelFallback = new Loot(ResourceKey.create(Registries.LOOT_TABLE, Craftov.id("yard/staging_barrel")), List.of());
        for (var role : RaidLayout.Role.values()) {
            JsonObject entry = json.getAsJsonObject(role.name());
            if (role == RaidLayout.Role.EXIT && entry == null) {
                loot.put(role, new DistrictLoot(barrelFallback, Map.of()));
                continue;
            }
            var variants = new LinkedHashMap<ResourceLocation, Loot>();
            if (entry.has("variants")) {
                entry.getAsJsonObject("variants").entrySet().forEach(variant -> {
                    var block = ResourceLocation.parse(variant.getKey());
                    require(BuiltInRegistries.BLOCK.get(block) instanceof LootCrateBlock, "Unknown crate " + block);
                    variants.put(block, loot(server, variant.getValue().getAsJsonObject()));
                });
            }
            // Older standalone packs omit the food variant or use the original shared food table.
            variants.compute(foodCrate, (block, configured) -> {
                if (configured == null) return new Loot(foodTable, List.of());
                if (configured.table().equals(FOOD_CRATE_TABLE)) return new Loot(foodTable, configured.pools());
                return configured;
            });
            variants.putIfAbsent(barrel, barrelFallback);
            loot.put(role, new DistrictLoot(loot(server, entry), Map.copyOf(variants)));
        }
        return Map.copyOf(loot);
    }

    private static Loot loot(MinecraftServer server, JsonObject entry) {
        var key = ResourceKey.create(Registries.LOOT_TABLE, id(entry, "table"));
        require(server.reloadableRegistries().getLootTable(key) != LootTable.EMPTY, "Missing loot table " + key);
        var pools = new ArrayList<LootPool>();
        if (entry.has("bonus")) {
            int chance = number(entry, "chance");
            require(chance >= 0 && chance <= 100, "Invalid bonus chance " + key);
            pools.add(new LootPool(stacks(entry, "bonus"), 0, chance));
        }
        if (entry.has("pools")) {
            for (var value : entry.getAsJsonArray("pools")) {
                var pool = value.getAsJsonObject();
                var items = stacks(pool, "items");
                int rolls = number(pool, "rolls");
                int extra = pool.has("extra_chance") ? number(pool, "extra_chance") : 0;
                require(rolls >= 0 && extra >= 0 && extra <= 100 && rolls <= items.size() - (extra > 0 ? 1 : 0),
                        "Invalid crate loot pool " + key);
                pools.add(new LootPool(items, rolls, extra));
            }
        }
        return new Loot(key, List.copyOf(pools));
    }

    private static Enemy enemy(JsonObject entry) {
        return enemy(entry, true);
    }

    private static Enemy enemy(JsonObject entry, boolean automaticCombat) {
        var type = Threat.valueOf(str(entry, "type"));
        int health = number(entry, "health");
        int armor = number(entry, "armor");
        require(health > 0 && armor >= 0 && armor <= 2, "Invalid enemy stats " + type);

        var weapons = new ArrayList<Weapon>();
        int totalWeight = 0;
        if (entry.has("weapons")) {
            for (var value : entry.getAsJsonArray("weapons")) {
                var weapon = weapon(value.getAsJsonObject(), automaticCombat);
                require(weapons.stream().noneMatch(existing -> existing.item().equals(weapon.item())),
                        "Duplicate weapon " + weapon.item().id + " for " + type);
                weapons.add(weapon);
                totalWeight = Math.addExact(totalWeight, weapon.weight());
            }
            require(!weapons.isEmpty(), "Empty weapon pool for " + type);
        } else {
            // Older standalone gameplay datapacks describe one weapon directly on each enemy.
            var weapon = weapon(entry, automaticCombat);
            weapons.add(weapon);
            totalWeight = weapon.weight();
        }
        return new Enemy(type, str(entry, "name"), health, armor, List.copyOf(weapons), totalWeight);
    }

    private static Weapon weapon(JsonObject entry, boolean automaticCombat) {
        int weight = entry.has("weight") ? number(entry, "weight") : 1;
        require(weight > 0, "Invalid enemy weapon weight");
        if (entry.has("item")) {
            var item = id(entry, "item");
            require(Crossbow.ITEM.id.equals(item), "Unsupported enemy weapon " + item);
            return new Crossbow(weight);
        }
        var style = entry.has("style") ? WeaponStyle.valueOf(str(entry, "style")) : WeaponStyle.STANDARD;
        var gunId = id(entry, "gun");
        require(style != WeaponStyle.CROSSBOW, "Invalid gun style for " + gunId);
        var data = TimelessAPI.getCommonGunIndex(gunId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown enemy weapon " + gunId)).getGunData();
        var ammoId = entry.has("ammo") ? id(entry, "ammo") : data.getAmmoId();
        int magazine = entry.has("magazine") ? number(entry, "magazine") : data.getAmmoAmount();
        new Stack(Kind.AMMO, ammoId, 1).validate();
        require(magazine > 0 && !data.getFireModeSet().isEmpty(), "Invalid enemy weapon " + gunId);
        var legacyMode = entry.has("fire_mode") ? FireMode.valueOf(str(entry, "fire_mode"))
                : preferredFireMode(data.getFireModeSet());
        boolean supportsAutomatic = automaticCombat && data.getBolt() != Bolt.MANUAL_ACTION
                && data.getFireModeSet().contains(FireMode.AUTO);
        var fireMode = entry.has("fire_mode") || !supportsAutomatic
                ? legacyMode : FireMode.AUTO;
        require(data.getFireModeSet().contains(fireMode), "Unsupported enemy fire mode " + fireMode + " for " + gunId);
        int maxSpareAmmo = entry.has("max_spare_ammo") ? number(entry, "max_spare_ammo") : Integer.MAX_VALUE;
        require(maxSpareAmmo > 0, "Invalid enemy spare ammo cap for " + gunId);

        var primaryPool = entry.getAsJsonObject("attachment_pool");
        var secondaryPool = entry.getAsJsonObject("secondary_attachment_pool");
        GunAttachmentPool primary = null;
        GunAttachmentPool secondary = null;
        if (primaryPool != null || secondaryPool != null) {
            require(primaryPool != null, "Missing primary attachment pool for " + gunId);
            ItemStack weapon = gunBuilder(gunId, fireMode).build();
            primary = gunAttachments(primaryPool, weapon, gunId);
            if (secondaryPool != null) secondary = gunAttachments(secondaryPool, weapon, gunId);
        }
        return new Gun(new Stack(Kind.GUN, gunId, 1), ammoId, magazine, data.getBolt() != Bolt.OPEN_BOLT,
                fireMode, legacyMode, supportsAutomatic && fireMode == FireMode.AUTO, weight, style, primary, secondary,
                maxSpareAmmo);
    }

    private static GunAttachmentPool gunAttachments(JsonObject pool, ItemStack weapon, ResourceLocation gunId) {
        int chance = number(pool, "chance");
        require(chance >= 0 && chance <= 100, "Invalid attachment chance for " + gunId);
        var gun = IGun.getIGunOrNull(weapon);
        var options = new ArrayList<WeightedEntry.Wrapper<GunAttachment>>();
        for (var value : pool.getAsJsonArray("items")) {
            var entry = value.getAsJsonObject();
            var item = stack(entry);
            require(item.kind == Kind.ATTACHMENT, "Invalid attachment " + item.id + " for " + gunId);
            var stack = item.create();
            var attachment = IAttachment.getIAttachmentOrNull(stack);
            require(gun != null && attachment != null && gun.allowAttachment(weapon, stack),
                    "Invalid attachment " + item.id + " for " + gunId);
            int weight = entry.has("weight") ? number(entry, "weight") : 1;
            require(weight > 0, "Invalid attachment weight for " + item.id + " on " + gunId);
            options.add(WeightedEntry.wrap(new GunAttachment(item, attachment.getType(stack)), weight));
        }
        require(!options.isEmpty(), "Empty attachment pool for " + gunId);
        WeightedRandom.getTotalWeight(options);
        return new GunAttachmentPool(chance, List.copyOf(options));
    }

    static JsonObject read(MinecraftServer server, String file) throws IOException {
        var resource = server.getResourceManager().getResource(Craftov.id("craftov/" + file + ".json"))
                .orElseThrow(() -> new IOException("Install both Craftov datapacks before launching the world"));
        try (Reader reader = resource.openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    static List<Stack> stacks(JsonObject json, String key) {
        var result = new ArrayList<Stack>();
        for (JsonElement value : json.getAsJsonArray(key)) result.add(stack(value.getAsJsonObject()));
        require(!result.isEmpty(), "Empty list " + key);
        return List.copyOf(result);
    }

    static Stack stack(JsonObject json) {
        var kind = Kind.valueOf(str(json, "kind"));
        var id = id(json, "id");
        int count = number(json, "count");
        var stack = new Stack(kind, id, count);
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
