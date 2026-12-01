package dev.craftov;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;

final class Operations {
    static final String OPEN = "first_shift";
    static final String WEST = "west_line";
    static final String BONDED = "inspection";
    static final String ARMORY = "armory_audit";
    static final String CINDER = "cinder_permit";
    static final String FINAL = "cinder_reopened";
    static final String FIRST_PERSONAL = "field_qualified";
    static final String CARRY_TRAINING = "carry";
    static final String MAIN = "主线";
    static final String SIDE = "支线";
    static final String TRAINING = "个人训练";
    static final List<String> GROUPS = List.of(MAIN, SIDE, TRAINING);
    static final List<String> VENDOR_MILESTONES = List.of(WEST, BONDED, ARMORY, FINAL);

    private static final List<Order> ORDERS = new ArrayList<>();
    private static final Map<String, Order> BY_ID = new LinkedHashMap<>();
    private static final Map<String, Objective> OBJECTIVES = new LinkedHashMap<>();
    private static final Map<String, Order> OBJECTIVE_ORDERS = new LinkedHashMap<>();

    record Objective(String id, int target, Item icon, Predicate<ItemStack> cost) {
        boolean submits() { return cost != null; }
    }

    record Order(String id, String group, int x, int y, Item icon, List<String> dependencies,
                 List<Objective> objectives, int funds, List<RaidConfig.Stack> supplies) {
        boolean personal() { return group.equals(TRAINING); }
        String questId() { return questId(id); }
        static String questId(String id) { return "craftov_" + id; }
    }

    static {
        main(OPEN, 0, 0, Items.COMPASS, null, 2500, field("yard_extract", Items.COMPASS));
        main("line_plan", 48, 0, Items.PAPER, OPEN, 0, field("line_plan", Items.PAPER));
        main(WEST, 96, 0, Items.REDSTONE, "line_plan", 3000, field("bridge_repair", Items.REDSTONE));
        main("rail_survey", 144, 0, Items.RAIL, WEST, 0, field("rail_survey", Items.RAIL));
        main(BONDED, 192, 0, Items.IRON_CHESTPLATE, "rail_survey", 4500, field("inspection_record", Items.PAPER));
        main("first_manifest", 96, 56, Items.ECHO_SHARD, BONDED, 4000,
                cost("manifest", 1, Items.ECHO_SHARD, stack -> stack.is(Items.ECHO_SHARD)));
        main(ARMORY, 96, 112, Items.IRON_SWORD, "first_manifest", 6000, field("armory_ledger", Items.BOOK));
        main(CINDER, 192, 56, Items.TRIPWIRE_HOOK, BONDED, 0,
                cost("cinder_key", 1, Items.TRIPWIRE_HOOK, stack -> stack.is(Craftov.CINDER_KEY.get())));
        main("cinder_survey", 192, 112, Items.BASALT, CINDER, 3000, field("survey_notes", Items.PAPER));
        add(FINAL, MAIN, 144, 168, Items.OBSIDIAN, List.of(ARMORY, "cinder_survey"), 8000, List.of(),
                field("cinder_freight", Items.OBSIDIAN));

        side("med_count", 0, 0, Items.GLASS_BOTTLE, OPEN, 0, supplies(potion(2)),
                cost("med_potions", 2, Items.POTION, Operations::healing),
                cost("med_bottles", 3, Items.GLASS_BOTTLE));
        side("wobbly_stool", 64, 0, Items.SCAFFOLDING, OPEN, 2500, List.of(),
                cost("stool_copper", 4, Items.COPPER_INGOT), cost("stool_leather", 2, Items.LEATHER));
        side("warehouse_labels", 128, 0, Items.CHEST, "wobbly_stool", 0,
                supplies(vanilla("chest", 1), ammo("9mm", 24)), field("base_chest", Items.CHEST),
                cost("warehouse_paper", 3, Items.PAPER));
        side("hot_return", 192, 0, Items.BLAZE_POWDER, CINDER, 1800,
                supplies(new RaidConfig.Stack(RaidConfig.Kind.POTION,
                        ResourceLocation.withDefaultNamespace("fire_resistance"), 2)), field("hot_return", Items.PAPER));

        side("missing_stock", 0, 64, Items.TRIPWIRE_HOOK, WEST, 0, List.of(),
                cost("spare_grip", 1, Items.STICK, stack -> attachment(stack, AttachmentType.GRIP)),
                cost("spare_stock", 1, Items.TRIPWIRE_HOOK, stack -> attachment(stack, AttachmentType.STOCK)),
                field("stock_choice", Items.TARGET));
        side("old_guns", 64, 64, Items.CROSSBOW, OPEN, 1500, supplies(ammo("9mm", 48), vanilla("arrow", 16)),
                cost("old_pistol", 1, Items.IRON_INGOT, stack -> recoveredWeapon(stack) && pistol(stack)),
                cost("old_crossbow", 1, Items.CROSSBOW, stack -> recoveredWeapon(stack) && stack.is(Items.CROSSBOW)));
        side("range_test", 128, 64, Items.TARGET, WEST, 2400, supplies(ammo("9mm", 24)),
                field("pistol_test", Items.TARGET));
        side("loading_test", 192, 64, Items.TARGET, "range_test", 3200, supplies(ammo("12g", 10)),
                field("shotgun_test", Items.TARGET));
        side("knocking_east", 256, 64, Items.TNT, BONDED, 3000, supplies(vanilla("tnt", 2)),
                field("east_breach", Items.TNT));

        side("overdue_parcel", 0, 128, Items.BARREL, OPEN, 4200, List.of(),
                field("rail_delivery", Items.BARREL));
        side("bridge_plates", 64, 128, Items.OAK_SIGN, OPEN, 3600, List.of(),
                field("bridge_road", Items.OAK_SIGN), field("bridge_service", Items.OAK_SIGN),
                field("bridge_foot", Items.OAK_SIGN));
        side("mismatched_seal", 128, 128, Items.BOOK, WEST, 3500, List.of(),
                field("seal_a", Items.PAPER), field("seal_b", Items.PAPER), field("seal_c", Items.PAPER),
                field("wrong_manifest", Items.BOOK));
        side("empty_truck", 192, 128, Items.MINECART, BONDED, 4200, List.of(),
                field("empty_truck", Items.MINECART));

        side("lost_property", 0, 192, Items.LEATHER_HELMET, OPEN, 1300, List.of(),
                field("chief_hat", Items.LEATHER_HELMET));
        side("lost_radio", 64, 192, Items.NOTE_BLOCK, "lost_property", 2800, List.of(),
                field("lost_radio", Items.NOTE_BLOCK));
        side("display_samples", 128, 192, Items.AMETHYST_SHARD, CINDER, 4000, supplies(vanilla("item_frame", 3)),
                cost("display_amethyst", 2, Items.AMETHYST_SHARD), cost("display_quartz", 4, Items.QUARTZ),
                cost("display_iron", 6, Items.IRON_NUGGET));
        side("slow_clock", 192, 192, Items.CLOCK, CINDER, 4000, supplies(vanilla("clock", 1)),
                field("belfry_clock", Items.CLOCK), field("dock_log", Items.BOOK));
        side("do_not_sell", 256, 192, Items.WRITABLE_BOOK, BONDED, 2000, supplies(vanilla("writable_book", 1)),
                field("discarded_log", Items.WRITABLE_BOOK));
        side("brew_manual", 0, 256, Items.KNOWLEDGE_BOOK, WEST, 0, List.of(),
                field("learn_healing", Items.KNOWLEDGE_BOOK));
        side("ammo_manual", 64, 256, Items.KNOWLEDGE_BOOK, "first_manifest", 0, List.of(),
                field("learn_762x39", Items.KNOWLEDGE_BOOK));
        side("catalyst_manual", 128, 256, Items.KNOWLEDGE_BOOK, CINDER, 0, List.of(),
                field("learn_strong_load", Items.KNOWLEDGE_BOOK));

        add(FIRST_PERSONAL, TRAINING, 0, 64, Items.COMPASS, List.of(OPEN), 0, List.of(),
                field("personal_extract", Items.COMPASS));
        training("mobility_1", 72, 0, Items.LEATHER_BOOTS, FIRST_PERSONAL, 30, 4, Items.LEATHER, Items.APPLE);
        training("mobility_2", 144, 0, Items.LEATHER_BOOTS, "mobility_1", 75, 8, Items.LEATHER, Items.PUMPKIN_PIE);
        training("shooting_1", 72, 64, Items.TARGET, FIRST_PERSONAL, 40, 4, Items.COPPER_INGOT, Items.BAKED_POTATO);
        training("shooting_2", 144, 64, Items.TARGET, "shooting_1", 100, 4, Items.AMETHYST_SHARD, Items.COOKED_COD);
        training("fitness_1", 72, 128, Items.GLISTERING_MELON_SLICE, FIRST_PERSONAL,
                40, 4, Items.QUARTZ, Items.COOKED_CHICKEN);
        training("fitness_2", 144, 128, Items.GLISTERING_MELON_SLICE, "fitness_1",
                90, 2, Items.GOLD_INGOT, Items.GOLDEN_CARROT);
        training(CARRY_TRAINING + "_1", 72, 192, Items.ANVIL, FIRST_PERSONAL, 40, 4, Items.LEATHER, Items.SWEET_BERRIES);
        training(CARRY_TRAINING + "_2", 144, 192, Items.ANVIL, CARRY_TRAINING + "_1",
                100, 4, Items.IRON_INGOT, Items.COOKED_BEEF);
    }

    private Operations() {}

    static List<Order> orders() { return List.copyOf(ORDERS); }
    static Order order(String id) { return BY_ID.get(id); }
    static Objective objective(String id) { return OBJECTIVES.get(id); }
    static Order orderFor(String objective) { return OBJECTIVE_ORDERS.get(objective); }

    static boolean ready(TeamData team, Order order, UUID player) {
        return order.dependencies.stream().allMatch(id -> complete(team, order(id), player));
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
        return Math.max(tier, team.legacyVendorTier);
    }

    static int trainingLevel(TeamData team, UUID player, String training) {
        if (complete(team, order(training + "_2"), player)) return 2;
        return complete(team, order(training + "_1"), player) ? 1 : 0;
    }

    static void migrateTrainingFood(TeamData team, UUID player) {
        for (Order order : ORDERS) {
            Objective food = OBJECTIVES.get(order.id + "_food");
            if (food == null) continue;
            boolean previouslyComplete = order.objectives.stream().filter(goal -> goal != food)
                    .allMatch(goal -> progress(team, order, goal, player) >= goal.target);
            if (previouslyComplete) team.objective(player, food.id, food.target);
        }
    }

    private static void main(String id, int x, int y, Item icon, String before, int funds, Objective... objectives) {
        add(id, MAIN, x, y, icon, before == null ? List.of() : List.of(before), funds, List.of(), objectives);
    }

    private static void side(String id, int x, int y, Item icon, String before, int funds,
                             List<RaidConfig.Stack> supplies, Objective... objectives) {
        add(id, SIDE, x, y, icon, List.of(before), funds, supplies, objectives);
    }

    private static void training(String id, int x, int y, Item icon, String before, int iron, int amount, Item material,
                                 Item food) {
        boolean advanced = id.endsWith("_2");
        var dependencies = advanced ? List.of(before, BONDED) : List.of(before);
        add(id, TRAINING, x, y, icon, dependencies, 0, List.of(), cost(id + "_iron", iron, Items.IRON_NUGGET),
                cost(id + "_material", amount, material), cost(id + "_food", advanced ? 3 : 2, food));
    }

    private static void add(String id, String group, int x, int y, Item icon, List<String> before, int funds,
                            List<RaidConfig.Stack> supplies, Objective... objectives) {
        var order = new Order(id, group, x, y, icon, before, List.of(objectives), funds, supplies);
        if (BY_ID.putIfAbsent(id, order) != null) throw new IllegalStateException("Duplicate quest " + id);
        ORDERS.add(order);
        for (Objective objective : objectives) {
            if (OBJECTIVES.putIfAbsent(objective.id, objective) != null) {
                throw new IllegalStateException("Duplicate objective " + objective.id);
            }
            OBJECTIVE_ORDERS.put(objective.id, order);
        }
    }

    private static Objective field(String id, Item icon) { return new Objective(id, 1, icon, null); }
    private static Objective cost(String id, int target, Item item) {
        return cost(id, target, item, stack -> stack.is(item));
    }
    private static Objective cost(String id, int target, Item icon, Predicate<ItemStack> predicate) {
        return new Objective(id, target, icon, predicate);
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
