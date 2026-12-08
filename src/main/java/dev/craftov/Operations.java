package dev.craftov;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;

final class Operations {
    static final String OPEN = "first_shift";
    static final String LINE_PLAN = "line_plan";
    static final String WEST = "west_line";
    static final String BONDED = "inspection";
    static final String ARMORY = "armory_audit";
    static final String GUNSMITH = "recover_gunsmith";
    static final String CINDER = "cinder_permit";
    static final String FINAL = "cinder_reopened";
    static final String CINDER_DISPATCH = "cinder_dispatch";
    static final String METRO_REPAIR = "snow_metro_repair";
    static final String SNOW_SUPPLY = "snow_supply_order";
    static final String SNOW_SAMPLES = "snow_samples";
    static final String AMMO_REPLICATION = "ammo_replication_1";
    static final String DESERT_EAGLE_REPLICATION = "desert_eagle_replication";
    static final String RECOVER_DESERT_EAGLE = "recover_desert_eagle";
    static final String DRAW_ORNAMENT = "draw_ornament";
    static final String REPAIR_GUN = "repair_gun";
    static final String CROSSBOW_TNT = "crossbow_tnt";
    static final String CINDER_SUPPLY_ORDER = "side_room_order";
    static final String CINDER_BRIDGE_SENTRIES = "west_river_sentries";
    static final String KILN_SUPPLIES = "kiln_supplies";
    static final String SENTRY_SALVAGE = "sentry_salvage";
    static final String SENTRY_BLAST = "sentry_blast";
    static final String DANCE_WITH_FIRE = "dance_with_fire";
    static final String CROSSBOW_FIREBALL = "crossbow_fireball";
    static final String SNOW_METRO_RIDE = "snow_metro_ride";
    static final String SNOW_RESCUE_LOG = "snow_rescue_log";
    static final String SNOW_RADIO_CHECK = "snow_radio_check";
    static final String SNOW_WEATHER_READING = "snow_weather_reading";
    static final String SENTRY_BYPASS = "sentry_bypass_trial";
    static final String SENTRY_ENTHUSIAST = "sentry_enthusiast";
    static final ResourceLocation STATUE = ResourceLocation.fromNamespaceAndPath("tacz", "statue");
    static final String BONDED_GUARDS = "bonded_guards";
    static final RaidConfig.Stack DESERT_EAGLE = new RaidConfig.Stack(RaidConfig.Kind.GUN,
            ResourceLocation.fromNamespaceAndPath("tacz", "deagle"), 1);
    static final String FIRST_PERSONAL = "field_qualified";
    static final String CARRY_TRAINING = "carry";
    static final String SAFE_TRAINING = "safe";
    static final String MAIN = "主线";
    static final String SIDE_YARD = "支线 · 货运园区";
    static final String SIDE_CINDER = "支线 · 烬火裂谷";
    static final String SIDE_SNOW = "支线 · 寒原实验区";
    static final String FISHING = "钓鱼";
    static final String FISH_TRIAL = "fishing_trial";
    static final String FISH_FOOT = "fishing_footbridge";
    static final String FISH_SPOOL = "fishing_spool";
    static final String FISH_SERVICE = "fishing_service_bridge";
    static final String FISH_TACKLE = "fishing_tackle_box";
    static final String FISH_HEAT = "fishing_heat_hook";
    static final String FISH_LAVA_UP = "fishing_lava_upstream";
    static final String FISH_LAVA_DOWN = "fishing_lava_downstream";
    static final String FISH_SHED = "fishing_ice_shed";
    static final String FISH_RESCUE = "fishing_ice_rescue";
    static final String RECIPES = "配方";
    static final String TRAINING = "个人训练";
    static final String QUEST_PREFIX = "craftov_";
    static final List<String> GROUPS = List.of(MAIN, SIDE_YARD, SIDE_CINDER, SIDE_SNOW, FISHING, RECIPES, TRAINING);
    static final List<String> VENDOR_MILESTONES = List.of(WEST, BONDED, ARMORY, FINAL);

    private static final List<Order> ORDERS = new ArrayList<>();
    private static final Map<String, Order> BY_ID = new LinkedHashMap<>();
    private static final Map<String, Objective> OBJECTIVES = new LinkedHashMap<>();
    private static final Map<String, Order> OBJECTIVE_ORDERS = new LinkedHashMap<>();
    private static final Map<String, List<Order>> PREREQUISITES = new LinkedHashMap<>();

    record Objective(String id, int target, ResourceLocation iconId, Predicate<ItemStack> cost, Set<RaidDestination> destinations) {
        Item icon() { return BuiltInRegistries.ITEM.get(iconId); }
        boolean submits() { return cost != null; }
    }

    record Order(String id, String group, int x, int y, Item icon, List<String> dependencies,
                 List<Objective> objectives, int funds, List<RaidConfig.Stack> supplies, boolean sideBranch) {
        boolean personal() { return group.equals(TRAINING); }
        boolean side() { return group.equals(SIDE_YARD) || group.equals(SIDE_CINDER) || group.equals(SIDE_SNOW); }
        String questId() { return questId(id); }
        static String questId(String id) { return QUEST_PREFIX + id; }
    }

    static {
        main(OPEN, 0, 0, Items.COMPASS, null, 2500, field(RaidDestination.YARD, "yard_extract", Items.COMPASS));
        main(LINE_PLAN, 48, 0, Items.PAPER, OPEN, 0, field(RaidDestination.YARD, LINE_PLAN, Items.PAPER));
        main(WEST, 96, 0, Items.REDSTONE, LINE_PLAN, 3000, field(RaidDestination.YARD, "bridge_repair", Items.REDSTONE));
        main("rail_survey", 144, 0, Items.RAIL, WEST, 0, field(RaidDestination.YARD, "rail_survey", Items.RAIL));
        main(BONDED, 192, 0, Items.IRON_CHESTPLATE, "rail_survey", 4500, field(RaidDestination.YARD, "inspection_record", Items.PAPER));
        main("first_manifest", 96, 56, Items.ECHO_SHARD, BONDED, 4000,
                onMap(RaidDestination.YARD, cost("manifest", 1, Items.ECHO_SHARD)));
        main(ARMORY, 96, 112, Items.IRON_SWORD, "first_manifest", 6000, field(RaidDestination.YARD, "armory_ledger", Items.BOOK));
        main(GUNSMITH, 192, 56, Items.SMITHING_TABLE, BONDED, 0,
                field(RaidDestination.YARD, GUNSMITH, Items.SMITHING_TABLE));
        main(CINDER, 192, 112, Items.TRIPWIRE_HOOK, GUNSMITH, 0,
                onMap(RaidDestination.YARD, cost("cinder_key", 1, Items.TRIPWIRE_HOOK, stack -> stack.is(Craftov.CINDER_KEY.get()))));
        main("cinder_survey", 192, 168, Items.BASALT, CINDER, 3000, field(RaidDestination.CINDER, "survey_notes", Items.PAPER));
        main(CINDER_DISPATCH, 192, 224, Items.WRITABLE_BOOK, "cinder_survey", 4500,
                field(RaidDestination.CINDER, "cinder_dispatch_record", Items.COMPASS), field(RaidDestination.CINDER, CINDER_DISPATCH, Items.PAPER));
        add(FINAL, MAIN, 144, 280, Items.OBSIDIAN, List.of(ARMORY, CINDER_DISPATCH), 8000, List.of(),
                field(RaidDestination.CINDER, "cinder_freight", Items.OBSIDIAN));
        main(METRO_REPAIR, 192, 336, Items.RAIL, FINAL, 0, field(RaidDestination.SNOW, METRO_REPAIR, Items.RAIL));
        main(SNOW_SUPPLY, 192, 392, Items.PAPER, METRO_REPAIR, 0, field(RaidDestination.SNOW, SNOW_SUPPLY, Items.PAPER));
        main(SNOW_SAMPLES, 192, 448, Items.ECHO_SHARD, SNOW_SUPPLY, 0, field(RaidDestination.SNOW, SNOW_SAMPLES, Items.ECHO_SHARD));

        side(DRAW_ORNAMENT, -56, 40, Items.AMETHYST_SHARD, List.of(OPEN), 0, List.of(),
                field(DRAW_ORNAMENT, Items.AMETHYST_SHARD));
        side("wobbly_stool", 0, 0, Items.SCAFFOLDING, List.of(DRAW_ORNAMENT), 2500, List.of(),
                cost("stool_copper", 4, Items.COPPER_INGOT), cost("stool_leather", 2, Items.LEATHER));
        side("warehouse_labels", 48, 0, Items.COMPARATOR, List.of("wobbly_stool"), 0,
                supplies(ammo("9mm", 24)), field("base_chest", Items.COMPARATOR),
                cost("warehouse_paper", 3, Items.PAPER));
        sideBranch("disarm_traps", SIDE_YARD, 48, -56, Items.HEAVY_WEIGHTED_PRESSURE_PLATE, "warehouse_labels",
                cost("trap_plates", 2, Items.HEAVY_WEIGHTED_PRESSURE_PLATE));
        side("bridge_plates", 0, 80, Items.OAK_SIGN, List.of(DRAW_ORNAMENT, WEST), 3600, List.of(),
                field(RaidDestination.YARD, "bridge_road", Items.OAK_SIGN), field(RaidDestination.YARD, "bridge_service", Items.OAK_SIGN),
                field(RaidDestination.YARD, "bridge_foot", Items.OAK_SIGN));
        side("overdue_parcel", 48, 80, Items.BARREL, List.of("bridge_plates", "rail_survey"), 4200, List.of(),
                field(RaidDestination.YARD, "rail_delivery", Items.BARREL));
        side("mismatched_seal", 96, 40, Items.BOOK, List.of("warehouse_labels", "overdue_parcel"), 3500, List.of(),
                field(RaidDestination.YARD, "seal_a", Items.PAPER), field(RaidDestination.YARD, "seal_b", Items.PAPER), field(RaidDestination.YARD, "seal_c", Items.PAPER),
                field(RaidDestination.YARD, "wrong_manifest", Items.BOOK));

        side("brew_manual", 144, 0, Items.KNOWLEDGE_BOOK, List.of("mismatched_seal"), 0, List.of(),
                field("learn_healing", Items.KNOWLEDGE_BOOK));
        side("med_count", 192, 0, Items.GLASS_BOTTLE, List.of("brew_manual"), 0, supplies(potion(2)),
                cost("med_potions", 2, Items.POTION, Operations::healing),
                cost("med_bottles", 3, Items.GLASS_BOTTLE));
        side("lost_property", 240, 0, Items.LEATHER_HELMET, List.of("med_count"), 1300, List.of(),
                field(RaidDestination.YARD, "chief_hat", Items.LEATHER_HELMET));
        side("lost_radio", 288, 0, Items.NOTE_BLOCK, List.of("lost_property"), 2800, List.of(),
                field(RaidDestination.YARD, "lost_radio", Items.NOTE_BLOCK));
        side("do_not_sell", 336, 0, Items.WRITABLE_BOOK, List.of("lost_radio", BONDED), 2000,
                supplies(vanilla("writable_book", 1)), field(RaidDestination.YARD, "discarded_log", Items.WRITABLE_BOOK));
        side("old_guns", 144, 80, Items.CROSSBOW, List.of("mismatched_seal"), 1500,
                supplies(ammo("9mm", 48), vanilla("arrow", 16)),
                cost("old_pistol", 1, Items.IRON_INGOT, stack -> recoveredWeapon(stack) && pistol(stack)),
                cost("old_crossbow", 1, Items.CROSSBOW, stack -> recoveredWeapon(stack) && stack.is(Items.CROSSBOW)));
        side("range_test", 192, 80, Items.TARGET, List.of("old_guns"), 2400, supplies(ammo("9mm", 24)),
                field(RaidDestination.YARD, "pistol_test", Items.TARGET));
        side("loading_test", 240, 80, Items.TARGET, List.of("range_test"), 3200, supplies(ammo("12g", 10)),
                field(RaidDestination.YARD, "shotgun_test", Items.TARGET));
        side("ammo_manual", 288, 80, Items.KNOWLEDGE_BOOK, List.of("loading_test", "first_manifest"), 0, List.of(),
                field("learn_762x39", Items.KNOWLEDGE_BOOK));
        side("missing_stock", 336, 80, Items.TRIPWIRE_HOOK, List.of("ammo_manual"), 0, List.of(),
                cost("spare_grip", 1, Items.STICK, stack -> attachment(stack, AttachmentType.GRIP)),
                cost("spare_stock", 1, Items.TRIPWIRE_HOOK, stack -> attachment(stack, AttachmentType.STOCK)),
                field("stock_choice", Items.TARGET));
        side("knocking_east", 384, 40, Items.TNT, List.of("do_not_sell", "missing_stock"), 3000,
                supplies(vanilla("tnt", 2)), field(RaidDestination.YARD, "east_breach", Items.TNT));

        side("empty_truck", 432, 0, Items.MINECART, List.of("knocking_east"), 4200, List.of(),
                field(RaidDestination.YARD, "empty_truck", Items.MINECART));

        sideBranch(REPAIR_GUN, SIDE_YARD, 144, 136, Items.ANVIL, "old_guns", field(REPAIR_GUN, Items.ANVIL));
        sideBranch(CROSSBOW_TNT, SIDE_YARD, 192, 136, Items.TNT, REPAIR_GUN, inRaid(CROSSBOW_TNT, 1, Items.TNT));
        sideBranch("yard_m1897", SIDE_YARD, 48, 136, Items.TRIPWIRE_HOOK, WEST,
                field(RaidDestination.YARD, "motor_pool_order", Items.PAPER));
        sideBranch("yard_m870", SIDE_YARD, 96, 136, Items.PAPER, "mismatched_seal",
                field(RaidDestination.YARD, "loading_bay_order", Items.PAPER));
        sideBranch("yard_sks", SIDE_YARD, 48, 200, Items.PAPER, BONDED,
                field(RaidDestination.YARD, "inspection_supply_order", Items.PAPER));
        sideBranch("yard_iron_helmet", SIDE_YARD, 96, 200, Items.IRON_HELMET, BONDED,
                cost("supply_iron_helmet", 1, Items.IRON_HELMET));
        sideBranch("yard_iron_chestplate", SIDE_YARD, 144, 200, Items.IRON_CHESTPLATE, BONDED,
                cost("supply_iron_chestplate", 1, Items.IRON_CHESTPLATE));
        sideBranch("yard_iron_leggings", SIDE_YARD, 192, 200, Items.IRON_LEGGINGS, BONDED,
                cost("supply_iron_leggings", 1, Items.IRON_LEGGINGS));
        sideBranch("yard_iron_boots", SIDE_YARD, 240, 200, Items.IRON_BOOTS, BONDED,
                cost("supply_iron_boots", 1, Items.IRON_BOOTS));
        sideBranch("yard_ak47", SIDE_YARD, 48, 256, Items.PAPER, ARMORY, field(RaidDestination.YARD, "armory_dispatch", Items.PAPER));
        sideBranch("yard_type81", SIDE_YARD, 96, 256, Items.IRON_SWORD, ARMORY,
                field(RaidDestination.YARD, BONDED_GUARDS, 2, Items.IRON_SWORD));
        sideBranch("yard_m700", SIDE_YARD, 144, 256, Items.BOOK, ARMORY, field(RaidDestination.YARD, "bolt_action_register", Items.BOOK));
        sideBranch("yard_30_06", SIDE_YARD, 192, 256, Items.GUNPOWDER, ARMORY,
                cost("submit_30_06", 8, Items.GUNPOWDER, ammo("30_06", 1)::matches));

        cinderSide("hot_return", 0, 0, Items.BLAZE_POWDER, List.of(), 1800,
                supplies(new RaidConfig.Stack(RaidConfig.Kind.POTION,
                        ResourceLocation.withDefaultNamespace("fire_resistance"), 2)), field(RaidDestination.CINDER, "hot_return", Items.PAPER));
        cinderSide("dock_manifest", 56, 0, Items.PAPER, List.of("hot_return"), 0, List.of(), field(RaidDestination.CINDER, "dock_log", Items.BOOK));
        cinderSide("display_samples", 112, 0, Items.MAGMA_CREAM, List.of("dock_manifest"), 0, List.of(),
                cost("sample_catalyst", 2, Items.BLAZE_POWDER, stack -> stack.is(Craftov.HEAT_CATALYST.get())),
                cost("sample_magma", 1, Items.MAGMA_CREAM));
        cinderSide("citadel_supplier", 168, 0, Items.IRON_DOOR, List.of("display_samples"), 0, List.of(),
                field(RaidDestination.CINDER, CINDER_SUPPLY_ORDER, Items.PAPER));
        cinderSide(KILN_SUPPLIES, 0, 76, Items.QUARTZ, List.of(), 3000, List.of(),
                cost("kiln_quartz", 3, Items.QUARTZ), cost("kiln_glowstone", 2, Items.GLOWSTONE_DUST));
        cinderSide("river_watch", 56, 76, Items.CROSSBOW, List.of(KILN_SUPPLIES), 0, List.of(),
                field(RaidDestination.CINDER, CINDER_BRIDGE_SENTRIES, 2, Items.CROSSBOW));
        cinderSide("slow_clock", 112, 76, Items.CLOCK, List.of("river_watch"), 3000, supplies(vanilla("clock", 1)),
                field(RaidDestination.CINDER, "belfry_clock", Items.CLOCK));
        cinderSide("catalyst_manual", 168, 76, Items.KNOWLEDGE_BOOK, List.of("slow_clock"), 0, List.of(),
                field("learn_strong_load", Items.KNOWLEDGE_BOOK));
        sideBranch(AMMO_REPLICATION, SIDE_CINDER, 56, -56, Items.GUNPOWDER, "hot_return",
                cost("submit_50ae", 60, Items.GUNPOWDER, ammo("50ae", 1)::matches));
        sideBranch(DESERT_EAGLE_REPLICATION, SIDE_CINDER, 112, -56, Items.CROSSBOW, AMMO_REPLICATION,
                inRaid(RECOVER_DESERT_EAGLE, 2, Items.CROSSBOW));
        add(SENTRY_SALVAGE, SIDE_CINDER, 0, 148, Items.CLOCK, List.of(), 6000, List.of(), true,
                cost(SENTRY_SALVAGE, 3, Items.CLOCK));
        add(SENTRY_BLAST, SIDE_CINDER, 56, 148, Items.TNT, List.of(), 4000, List.of(), true,
                inRaid(SENTRY_BLAST, 1, Items.TNT));
        add(DANCE_WITH_FIRE, SIDE_CINDER, 112, 148, Items.BLAZE_ROD, List.of(), 2000, List.of(), true,
                cost(DANCE_WITH_FIRE, 2, Items.BLAZE_ROD));
        sideBranch(CROSSBOW_FIREBALL, SIDE_CINDER, 168, 148, Items.FIRE_CHARGE, DANCE_WITH_FIRE,
                inRaid(CROSSBOW_FIREBALL, 1, Items.FIRE_CHARGE));

        add(SNOW_METRO_RIDE, SIDE_SNOW, 0, 56, Items.MINECART, List.of(), 0, List.of(),
                field(RaidDestination.SNOW, SNOW_METRO_RIDE, Items.MINECART));
        add(SNOW_RESCUE_LOG, SIDE_SNOW, 56, 0, Items.WRITABLE_BOOK, List.of(SNOW_METRO_RIDE), 3000, List.of(),
                field(RaidDestination.SNOW, SNOW_RESCUE_LOG, Items.WRITABLE_BOOK));
        add(SNOW_RADIO_CHECK, SIDE_SNOW, 56, 56, Items.COMPASS, List.of(SNOW_METRO_RIDE), 4500, List.of(),
                field(RaidDestination.SNOW, SNOW_WEATHER_READING, Items.PAPER),
                field(RaidDestination.SNOW, SNOW_RADIO_CHECK, Items.COMPASS));
        add(SENTRY_BYPASS, SIDE_SNOW, 56, 112, Items.REDSTONE, List.of(SNOW_METRO_RIDE, SNOW_SUPPLY), 4000, List.of(),
                field(RaidDestination.SNOW, SENTRY_BYPASS, Items.REDSTONE));
        add(SENTRY_ENTHUSIAST, SIDE_SNOW, 112, 112, Items.CLOCK, List.of(SENTRY_BYPASS), 230_400,
                supplies(new RaidConfig.Stack(RaidConfig.Kind.ITEM, STATUE, 1)), true,
                cost(SENTRY_ENTHUSIAST, 128, Items.CLOCK));

        fishing(FISH_TRIAL, 0, 56, 0, RaidDestination.YARD, 1, LINE_PLAN);
        fishing(FISH_FOOT, 48, 0, 250, RaidDestination.YARD, 2, FISH_TRIAL);
        fishing(FISH_SPOOL, 96, 0, 0, RaidDestination.YARD, 1, FISH_FOOT);
        fishing(FISH_SERVICE, 48, 112, 250, RaidDestination.YARD, 2, FISH_TRIAL);
        fishing(FISH_TACKLE, 96, 112, 0, RaidDestination.YARD, 1, FISH_SERVICE);
        add(FISH_HEAT, FISHING, 144, 56, Items.TRIPWIRE_HOOK, List.of(FISH_SPOOL, FISH_TACKLE, CINDER),
                0, List.of(), field(FISH_HEAT, Items.TRIPWIRE_HOOK));
        fishing(FISH_LAVA_UP, 192, 0, 0, RaidDestination.CINDER, 2, FISH_HEAT);
        fishing(FISH_LAVA_DOWN, 192, 112, 0, RaidDestination.CINDER, 2, FISH_HEAT);
        fishing(FISH_SHED, 240, 0, 0, RaidDestination.SNOW, 2, FISH_LAVA_UP, FINAL);
        fishing(FISH_RESCUE, 240, 112, 0, RaidDestination.SNOW, 2, FISH_LAVA_DOWN, FINAL);

        add(FIRST_PERSONAL, TRAINING, 0, 120, Items.COMPASS, List.of(OPEN), 0, List.of(),
                inRaid("personal_extract", 1, Items.COMPASS));
        training("mobility_1", 48, 0, Items.LEATHER_BOOTS, FIRST_PERSONAL, 30, 4, Items.LEATHER, Items.APPLE);
        training("mobility_2", 96, 0, Items.LEATHER_BOOTS, "mobility_1", 11, 8, Items.LEATHER, Items.PUMPKIN_PIE);
        training("mobility_3", 144, 0, Items.LEATHER_BOOTS, List.of("mobility_2", CINDER),
                cost("mobility_3_iron", 24, Items.IRON_INGOT), cost("mobility_3_material", 12, Items.LEATHER),
                3, Items.CHORUS_FRUIT);
        training("shooting_1", 48, 40, Items.TARGET, FIRST_PERSONAL, 40, 4, Items.COPPER_INGOT, Items.BAKED_POTATO);
        training("shooting_2", 96, 40, Items.TARGET, "shooting_1", 14, 4, Items.AMETHYST_SHARD, Items.COOKED_COD);
        training("fitness_1", 48, 80, Items.GLISTERING_MELON_SLICE, FIRST_PERSONAL,
                40, 4, Items.QUARTZ, Items.COOKED_CHICKEN);
        training("fitness_2", 96, 80, Items.GLISTERING_MELON_SLICE, "fitness_1",
                11, 2, Items.GOLD_INGOT, Items.GOLDEN_CARROT);
        training(CARRY_TRAINING + "_1", 48, 120, Items.ANVIL, FIRST_PERSONAL, 40, 4, Items.LEATHER, Items.SWEET_BERRIES);
        add(CARRY_TRAINING + "_2", TRAINING, 96, 120, Items.ANVIL, List.of(CARRY_TRAINING + "_1", BONDED), 0, List.of(),
                cost("carry_2_iron", 14, Items.IRON_INGOT), cost("carry_2_food", 3, Items.COOKED_BEEF));
        training(CARRY_TRAINING + "_3", 144, 120, Items.ANVIL, List.of(CARRY_TRAINING + "_2", CINDER),
                cost("carry_3_iron", 27, Items.IRON_INGOT),
                cost("carry_3_material", 2, Items.BRICK, stack -> stack.is(Craftov.HEAT_LOAD_PLATE.get())),
                3, Items.COOKED_PORKCHOP);
        training(CARRY_TRAINING + "_4", 192, 120, Items.ANVIL, List.of(CARRY_TRAINING + "_3", FINAL),
                cost("carry_4_iron", 40, Items.IRON_INGOT),
                cost("carry_4_material", 2, Items.PRISMARINE_CRYSTALS, stack -> stack.is(Craftov.COLD_LOAD_CORE.get())),
                3, Items.RABBIT_STEW);
        training("spread_1", 48, 160, Items.SPYGLASS, FIRST_PERSONAL, 40, 4, Items.STRING, Items.BREAD);
        training("spread_2", 96, 160, Items.SPYGLASS, "spread_1", 14, 4, Items.QUARTZ, Items.PUMPKIN_PIE);
        training("defense_1", 48, 200, Items.SHIELD, FIRST_PERSONAL, 50, 6, Items.LEATHER, Items.COOKED_CHICKEN);
        add("defense_2", TRAINING, 96, 200, Items.SHIELD, List.of("defense_1", BONDED), 0, List.of(),
                cost("defense_2_iron", 24, Items.IRON_INGOT), cost("defense_2_food", 2, Items.HONEY_BOTTLE));
        training(SAFE_TRAINING + "_1", 48, 240, Items.ENDER_CHEST, List.of(FIRST_PERSONAL),
                cost("safe_1_iron", 15, Items.IRON_NUGGET), diskCost("safe_1_material", StorageDisk.SMALL),
                2, Items.APPLE);
        training(SAFE_TRAINING + "_2", 96, 240, Items.ENDER_CHEST, List.of(SAFE_TRAINING + "_1", BONDED),
                cost("safe_2_iron", 9, Items.IRON_INGOT), diskCost("safe_2_material", StorageDisk.SMALL),
                3, Items.PUMPKIN_PIE);
        training(SAFE_TRAINING + "_3", 144, 240, Items.ENDER_CHEST, List.of(SAFE_TRAINING + "_2", CINDER),
                cost("safe_3_iron", 23, Items.IRON_INGOT), diskCost("safe_3_material", StorageDisk.LARGE),
                3, Items.CHORUS_FRUIT);
    }

    private Operations() {}

    static List<Order> orders() { return List.copyOf(ORDERS); }
    static Order order(String id) { return BY_ID.get(id); }
    static Order byQuestId(String id) {
        return id.startsWith(QUEST_PREFIX) ? order(id.substring(QUEST_PREFIX.length())) : null;
    }
    static Objective objective(String id) { return OBJECTIVES.get(id); }
    static Order orderFor(String objective) { return OBJECTIVE_ORDERS.get(objective); }

    static boolean ready(TeamData team, Order order, UUID player) {
        if (order.group().equals(SIDE_CINDER) && !team.cinderUnlocked) return false;
        if (order.group().equals(SIDE_SNOW) && !complete(team, FINAL)) return false;
        // An old save may have finished a later job before its new prerequisites.
        return PREREQUISITES.get(order.id()).stream().allMatch(dep -> complete(team, dep, player));
    }

    static Set<String> pendingSharedObjectives(TeamData team) {
        var pending = new LinkedHashSet<String>();
        for (Order order : ORDERS) {
            if (order.personal() || !ready(team, order, null)) continue;
            for (Objective objective : order.objectives()) {
                if (progress(team, order, objective, null) < objective.target()) pending.add(objective.id());
            }
        }
        return Set.copyOf(pending);
    }

    static boolean complete(TeamData team, Order order, UUID player) {
        return order.objectives.stream().allMatch(objective -> progress(team, order, objective, player) >= objective.target);
    }

    static boolean complete(TeamData team, String order) { return complete(team, order(order), null); }

    static int progress(TeamData team, Order order, Objective objective, UUID player) {
        return team.objective(order.personal() ? player : null, objective.id);
    }

    static int vendorTier(TeamData team) {
        int tier = 0;
        for (String milestone : VENDOR_MILESTONES) {
            if (complete(team, milestone)) tier++;
        }
        return tier;
    }

    static int trainingLevel(TeamData team, UUID player, String training) {
        int completed = 0;
        for (int level = 1; ; level++) {
            var tier = order(training + "_" + level);
            if (tier == null) return completed;
            if (complete(team, tier, player)) completed = level;
        }
    }

    static int shootingTrainingBonusPercent(TeamData team, UUID player) {
        return switch (trainingLevel(team, player, "shooting")) {
            case 1 -> 8;
            case 2 -> 20;
            default -> 0;
        };
    }

    static double bulletResistanceAfterTraining(double baseResistance, int defenseLevel) {
        return baseResistance + (1 - baseResistance) * (0.10 * defenseLevel);
    }

    static int carryTrainingBonusGrams(TeamData team, UUID player) {
        return switch (trainingLevel(team, player, CARRY_TRAINING)) {
            case 1 -> 5_000;
            case 2 -> 12_500;
            case 3 -> 25_000;
            case 4 -> 45_000;
            default -> 0;
        };
    }

    private static void main(String id, int x, int y, Item icon, String before, int funds, Objective... objectives) {
        add(id, MAIN, x, y, icon, before == null ? List.of() : List.of(before), funds, List.of(), objectives);
    }

    private static void fishing(String id, int x, int y, int funds, RaidDestination map, int target, String... before) {
        add(id, FISHING, x, y, Items.FISHING_ROD, List.of(before), funds, List.of(),
                field(map, id, target, Items.FISHING_ROD));
    }

    private static void side(String id, int x, int y, Item icon, List<String> before, int funds,
                             List<RaidConfig.Stack> supplies, Objective... objectives) {
        add(id, SIDE_YARD, x, y, icon, before, funds, supplies, objectives);
    }

    private static void cinderSide(String id, int x, int y, Item icon, List<String> before, int funds,
                                   List<RaidConfig.Stack> supplies, Objective... objectives) {
        add(id, SIDE_CINDER, x, y, icon, before, funds, supplies, objectives);
    }

    private static void sideBranch(String id, String group, int x, int y, Item icon, String before, Objective... objectives) {
        add(id, group, x, y, icon, List.of(before), 0, List.of(), true, objectives);
    }

    private static void training(String id, int x, int y, Item icon, String before, int iron, int amount, Item material,
                                 Item food) {
        boolean advanced = id.endsWith("_2");
        var dependencies = advanced ? List.of(before, BONDED) : List.of(before);
        var ironItem = advanced ? Items.IRON_INGOT : Items.IRON_NUGGET;
        training(id, x, y, icon, dependencies, cost(id + "_iron", iron, ironItem),
                cost(id + "_material", amount, material), advanced ? 3 : 2, food);
    }

    private static void training(String id, int x, int y, Item icon, List<String> dependencies, Objective iron,
                                 Objective material, int foodAmount, Item food) {
        add(id, TRAINING, x, y, icon, dependencies, 0, List.of(), iron, material, cost(id + "_food", foodAmount, food));
    }

    private static void add(String id, String group, int x, int y, Item icon, List<String> before, int funds,
                            List<RaidConfig.Stack> supplies, Objective... objectives) {
        add(id, group, x, y, icon, before, funds, supplies, false, objectives);
    }

    private static void add(String id, String group, int x, int y, Item icon, List<String> before, int funds,
                            List<RaidConfig.Stack> supplies, boolean sideBranch, Objective... objectives) {
        var prerequisites = new LinkedHashSet<Order>();
        for (String dependency : before) {
            var prerequisite = order(dependency);
            if (prerequisite == null) throw new IllegalStateException("Unknown prerequisite " + dependency + " for " + id);
            if (!sideBranch && prerequisite.sideBranch()) {
                throw new IllegalStateException("Quest " + id + " depends on optional side branch " + dependency);
            }
            prerequisites.add(prerequisite);
            prerequisites.addAll(PREREQUISITES.get(dependency));
        }
        var order = new Order(id, group, x, y, icon, before, List.of(objectives), funds, supplies, sideBranch);
        if (BY_ID.putIfAbsent(id, order) != null) throw new IllegalStateException("Duplicate quest " + id);
        PREREQUISITES.put(id, List.copyOf(prerequisites));
        ORDERS.add(order);
        for (Objective objective : objectives) {
            if (OBJECTIVES.putIfAbsent(objective.id, objective) != null) {
                throw new IllegalStateException("Duplicate objective " + objective.id);
            }
            OBJECTIVE_ORDERS.put(objective.id, order);
        }
    }

    private static Objective field(String id, Item icon) {
        return new Objective(id, 1, BuiltInRegistries.ITEM.getKey(icon), null, Set.of());
    }

    private static Objective field(RaidDestination map, String id, Item icon) {
        return field(map, id, 1, icon);
    }

    private static Objective field(RaidDestination map, String id, int target, Item icon) {
        return new Objective(id, target, BuiltInRegistries.ITEM.getKey(icon), null, Set.of(map));
    }

    private static Objective inRaid(String id, int target, Item icon) {
        return new Objective(id, target, BuiltInRegistries.ITEM.getKey(icon), null, Set.of(RaidDestination.values()));
    }

    private static Objective onMap(RaidDestination map, Objective objective) {
        return new Objective(objective.id(), objective.target(), objective.iconId(), objective.cost(), Set.of(map));
    }

    private static Objective cost(String id, int target, Item item) {
        return cost(id, target, item, stack -> stack.is(item));
    }

    private static Objective cost(String id, int target, Item icon, Predicate<ItemStack> predicate) {
        return new Objective(id, target, BuiltInRegistries.ITEM.getKey(icon), predicate, Set.of());
    }

    private static Objective diskCost(String id, ResourceLocation disk) {
        return new Objective(id, 1, disk, stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(disk), Set.of());
    }

    static boolean healing(ItemStack stack) {
        var potion = stack.get(DataComponents.POTION_CONTENTS);
        return stack.is(Items.POTION) && potion != null && (potion.is(Potions.HEALING) || potion.is(Potions.STRONG_HEALING));
    }

    private static boolean recoveredWeapon(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean("craftov_salvaged_weapon");
    }

    private static boolean attachment(ItemStack stack, AttachmentType type) {
        if (!stack.has(DataComponents.CUSTOM_DATA)) return false;
        var attachment = IAttachment.getIAttachmentOrNull(stack);
        return attachment != null && attachment.getType(stack) == type;
    }

    static boolean pistol(ResourceLocation id) { return gunType(id, "pistol"); }
    private static boolean pistol(ItemStack stack) {
        var gun = IGun.getIGunOrNull(stack);
        return gun != null && pistol(gun.getGunId(stack));
    }

    static boolean shotgun(ResourceLocation id) { return gunType(id, "shotgun"); }
    private static boolean gunType(ResourceLocation id, String type) {
        return id != null && TimelessAPI.getCommonGunIndex(id)
                .map(index -> type.equalsIgnoreCase(index.getType())).orElse(false);
    }

    private static List<RaidConfig.Stack> supplies(RaidConfig.Stack... stacks) { return List.of(stacks); }
    private static RaidConfig.Stack vanilla(String name, int size) {
        return new RaidConfig.Stack(RaidConfig.Kind.ITEM, ResourceLocation.withDefaultNamespace(name), size);
    }
    private static RaidConfig.Stack ammo(String name, int size) {
        return new RaidConfig.Stack(RaidConfig.Kind.AMMO, ResourceLocation.fromNamespaceAndPath("tacz", name), size);
    }
    private static RaidConfig.Stack potion(int size) {
        return new RaidConfig.Stack(RaidConfig.Kind.POTION, ResourceLocation.withDefaultNamespace("strong_healing"), size);
    }
}
