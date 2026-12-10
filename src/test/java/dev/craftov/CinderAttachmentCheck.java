package dev.craftov;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;

public final class CinderAttachmentCheck {
    private static final Set<String> SERVICE = Set.of(
            "tacz:sight_rmr_dot", "tacz:sight_sro_dot", "tacz:light_extended_mag_1", "tacz:muzzle_silencer_ptilopsis");
    private static final Set<String> FREIGHT = Set.of(
            "tacz:sight_552", "tacz:grip_magpul_afg_2", "tacz:stock_moe", "tacz:scope_acog_ta31",
            "tacz:grip_cobra", "tacz:laser_compact", "tacz:shotgun_extended_mag_1", "tacz:muzzle_choke_sg",
            "tacz:grip_rk0", "tacz:muzzle_brake_mastiff_sg");
    private static final Set<String> BONDED = Set.of(
            "tacz:scope_acog_ta31", "tacz:muzzle_silencer_socom_rc1", "tacz:extended_mag_1",
            "tacz:scope_hamr", "tacz:stock_heavy_ctr", "tacz:extended_mag_2", "tacz:light_extended_mag_2");
    private static final Map<String, Integer> PRICES = Map.ofEntries(
            Map.entry("tacz:scope_hamr", 3000),
            Map.entry("tacz:grip_cobra", 900),
            Map.entry("tacz:laser_compact", 1100),
            Map.entry("tacz:stock_heavy_ctr", 1700),
            Map.entry("tacz:extended_mag_2", 3000),
            Map.entry("tacz:light_extended_mag_2", 1600),
            Map.entry("tacz:shotgun_extended_mag_1", 900),
            Map.entry("tacz:muzzle_choke_sg", 1100),
            Map.entry("tacz:muzzle_silencer_ptilopsis", 1600),
            Map.entry("tacz:grip_rk0", 850),
            Map.entry("tacz:muzzle_brake_mastiff_sg", 1100));
    private static final Set<String> UNCOMMON = Set.of(
            "tacz:grip_cobra", "tacz:laser_compact", "tacz:shotgun_extended_mag_1", "tacz:muzzle_choke_sg",
            "tacz:grip_rk0", "tacz:muzzle_brake_mastiff_sg");

    public static void main(String[] args) throws IOException {
        var layout = read("craftov/cinder_layout.json");
        var loot = layout.getAsJsonObject("loot");
        checkTacticalPool(loot, "SERVICE", 0, SERVICE);
        checkTacticalPool(loot, "FREIGHT", 0, FREIGHT);
        checkTacticalPool(loot, "BONDED", 50, BONDED);
        checkCitadelPool(loot.getAsJsonObject("HIGH").getAsJsonArray("pools"));
        checkTacticalMarkers(layout.getAsJsonArray("modules"));

        var rules = read("craftov/district_rules.json");
        var loadouts = rules.getAsJsonObject("loadouts");
        checkWeapon(loadouts, "OUTDOOR_PATROL", "tacz:hk_mp5a5", 15,
                Set.of("tacz:scope_acog_ta31", "tacz:laser_compact"));
        checkWeapon(loadouts, "OUTDOOR_PATROL", "tacz:vector45", 15, Set.of("tacz:scope_acog_ta31"));
        checkWeapon(loadouts, "CINDER_INDOOR", "tacz:hk_mp5a5", 15, Set.of("tacz:laser_compact"));
        checkWeapon(loadouts, "CINDER_INDOOR", "tacz:m1014", 25,
                Set.of("tacz:muzzle_choke_sg", "tacz:shotgun_extended_mag_1"));
        String ta31 = "tacz:scope_acog_ta31", hamr = "tacz:scope_hamr", elcan = "tacz:scope_elcan_4x";
        String ctr = "tacz:stock_heavy_ctr", cyclone = "tacz:muzzle_brake_cyclone_d2";
        String socom = "tacz:muzzle_silencer_socom_rc1", mag1 = "tacz:extended_mag_1", mag2 = "tacz:extended_mag_2";
        checkWeapon(loadouts, "CINDER_WARDEN", "tacz:g36k", 40, Set.of(ta31), 25, Set.of(ctr, mag1, socom));
        checkWeapon(loadouts, "CINDER_WARDEN", "tacz:aug", 40, Set.of(hamr), 25, Set.of(cyclone, mag1, socom));
        checkWeapon(loadouts, "CINDER_WARDEN", "tacz:hk416d", 40, Set.of(ta31, hamr), 25, Set.of(ctr, mag1, socom));
        checkWeapon(loadouts, "CINDER_WARDEN", "tacz:qbz_95", 40, Set.of(ta31), 25, Set.of(cyclone, mag1, mag2, socom));
        checkWeapon(loadouts, "CINDER_WARDEN", "tacz:ak12", 40, Set.of(hamr), 25, Set.of(ctr, mag1, mag2, socom));
        checkWeapon(loadouts, "CINDER_MARKSMAN", "tacz:svd", 35, Set.of(hamr), 20, Set.of(cyclone, socom));
        checkWeapon(loadouts, "CINDER_MARKSMAN", "tacz:sks_tactical", 35, Set.of(ta31), 20, Set.of(ctr, socom));
        checkWeapon(loadouts, "CINDER_MARKSMAN", "tacz:mk14", 35, Set.of(hamr), 20, Set.of(ctr, socom));
        checkWeapon(loadouts, "CINDER_MARKSMAN", "tacz:scar_mk20", 35, Set.of(ta31), 20, Set.of(ctr, socom));
        checkWeapon(loadouts, "CINDER_MARKSMAN", "tacz:m700", 35, Set.of(elcan), 20, Set.of(cyclone, socom));
        checkWeapon(loadouts, "CINDER_MARKSMAN", "tacz:kar98", 35, Set.of("tacz:scope_98k"));
        checkWeapon(loadouts, "CINDER_MARKSMAN", "tacz:ai_awp", 35, Set.of(elcan), 20,
                Set.of("tacz:sniper_extended_mag_1", socom));

        var cinderEnemies = read("craftov/cinder_enemies.json");
        checkWeapon(cinderEnemies, "BRIDGE_GUARD", "tacz:m4a1", 100, Set.of("tacz:sight_t2"));
        checkWeapon(cinderEnemies, "FURNACE_WARDEN", "tacz:m4a1", 100, Set.of("tacz:sight_t2"));

        var prices = rules.getAsJsonObject("attachment_sell");
        require(prices.get("tacz:scope_acog_ta31").getAsInt() == 2800, "TA31 resale price changed");
        require(prices.get("tacz:ammo_mod_i").getAsInt() == 2400, "Incorrect incendiary magazine resale price");
        PRICES.forEach((id, price) -> require(prices.has(id) && prices.get(id).getAsInt() == price,
                "Incorrect resale price for " + id));
        checkRarities();
        System.out.println("Validated Cinder attachment pools, citadel rolls, NPC loadouts, resale prices and rarities.");
    }

    private static void checkTacticalMarkers(JsonArray modules) throws IOException {
        for (var element : modules) {
            var module = element.getAsJsonObject();
            String role = module.get("role").getAsString();
            if (!role.equals("SERVICE") && !role.equals("FREIGHT")) continue;

            String id = module.get("id").getAsString();
            var first = module.getAsJsonArray("loot").get(0).getAsJsonArray();
            String path = "/data/craftov/structure/" + id.substring("craftov:".length()) + ".nbt";
            try (var stream = CinderAttachmentCheck.class.getResourceAsStream(path)) {
                require(stream != null, "Missing Cinder structure " + id);
                var template = NbtIo.readCompressed(stream, NbtAccounter.unlimitedHeap());
                var palette = template.getList("palette", Tag.TAG_COMPOUND);
                var blocks = template.getList("blocks", Tag.TAG_COMPOUND);
                boolean tactical = false;
                for (int index = 0; index < blocks.size(); index++) {
                    var block = blocks.getCompound(index);
                    var position = block.getList("pos", Tag.TAG_INT);
                    if (position.getInt(0) != first.get(0).getAsInt() || position.getInt(1) != first.get(1).getAsInt()
                            || position.getInt(2) != first.get(2).getAsInt()) continue;
                    tactical = palette.getCompound(block.getInt("state")).getString("Name")
                            .equals("searchable_crates:tactical_crate");
                    break;
                }
                require(tactical, "First loot marker is not a tactical crate in " + id);
            }
        }
    }

    private static void checkTacticalPool(JsonObject loot, String role, int extraChance, Set<String> expected) {
        var pools = loot.getAsJsonObject(role).getAsJsonObject("variants")
                .getAsJsonObject("searchable_crates:tactical_crate").getAsJsonArray("pools");
        require(pools.size() == 1, role + " tactical crate must retain one mixed attachment pool");
        var pool = pools.get(0).getAsJsonObject();
        require(pool.get("rolls").getAsInt() == 1 && pool.get("extra_chance").getAsInt() == extraChance,
                role + " tactical crate draw count changed");
        require(ids(pool.getAsJsonArray("items")).equals(expected), role + " tactical attachment pool differs");
    }

    private static void checkCitadelPool(JsonArray pools) {
        var attachments = pools.asList().stream().map(element -> element.getAsJsonObject())
                .filter(pool -> pool.getAsJsonArray("items").get(0).getAsJsonObject()
                        .get("kind").getAsString().equals("ATTACHMENT")).toList();
        require(attachments.size() == 1, "Citadel must have exactly one random attachment pool");
        var pool = attachments.getFirst();
        require(pool.get("rolls").getAsInt() == 0 && pool.get("extra_chance").getAsInt() == 50,
                "Citadel attachments must remain a 50% extra roll, never a guarantee");
        require(ids(pool.getAsJsonArray("items")).equals(BONDED), "Citadel attachment pool differs from M2R3");
    }

    private static void checkWeapon(JsonObject enemies, String enemy, String gun, int chance, Set<String> expected) {
        checkWeapon(enemies, enemy, gun, chance, expected, 0, Set.of());
    }

    private static void checkWeapon(JsonObject enemies, String enemy, String gun, int chance, Set<String> expected,
                                    int secondaryChance, Set<String> expectedSecondary) {
        var weapons = enemies.getAsJsonObject(enemy).getAsJsonArray("weapons").asList().stream()
                .map(element -> element.getAsJsonObject())
                .filter(weapon -> weapon.get("gun").getAsString().equals(gun)).toList();
        require(weapons.size() == 1, "Missing " + gun + " for " + enemy);
        var weapon = weapons.getFirst();
        checkWeaponPool(weapon.getAsJsonObject("attachment_pool"), chance, expected, gun + " primary");
        var secondary = weapon.getAsJsonObject("secondary_attachment_pool");
        if (expectedSecondary.isEmpty()) {
            require(secondary == null, "Unexpected secondary pool for " + gun);
            return;
        }
        checkWeaponPool(secondary, secondaryChance, expectedSecondary, gun + " secondary");
        for (var element : secondary.getAsJsonArray("items")) {
            var item = element.getAsJsonObject();
            String id = item.get("id").getAsString();
            int expectedWeight = id.equals("tacz:muzzle_silencer_socom_rc1") || id.equals("tacz:extended_mag_2") ? 1 : 3;
            int weight = item.has("weight") ? item.get("weight").getAsInt() : 1;
            require(weight == expectedWeight, "Incorrect secondary attachment weight for " + id + " on " + gun);
        }
    }

    private static void checkWeaponPool(JsonObject pool, int chance, Set<String> expected, String description) {
        require(pool != null && pool.get("chance").getAsInt() == chance, "Incorrect chance for " + description);
        require(ids(pool.getAsJsonArray("items")).equals(expected), "Incorrect attachments for " + description);
    }

    private static Set<String> ids(JsonArray items) {
        var result = new HashSet<String>();
        for (var element : items) {
            var item = element.getAsJsonObject();
            require(item.get("kind").getAsString().equals("ATTACHMENT") && item.get("count").getAsInt() == 1,
                    "Attachment pool contains a non-attachment or stacked item");
            require(result.add(item.get("id").getAsString()), "Duplicate attachment in pool");
        }
        return result;
    }

    private static void checkRarities() throws IOException {
        var rarities = new HashMap<String, String>();
        for (var element : read("rarity_overrides/loot.json").getAsJsonArray("rules")) {
            var rule = element.getAsJsonObject();
            if (!rule.has("selector") || !rule.get("selector").getAsString().equals("craftov:attachment")) continue;
            for (var target : rule.getAsJsonArray("targets")) {
                rarities.put(target.getAsString(), rule.get("rarity").getAsString());
            }
        }
        PRICES.forEach((id, price) -> {
            String expected = UNCOMMON.contains(id) ? "uncommon" : "rare";
            require(expected.equals(rarities.get(id)), "Incorrect rarity for " + id);
        });
    }

    private static JsonObject read(String path) throws IOException {
        try (var stream = CinderAttachmentCheck.class.getResourceAsStream("/data/craftov/" + path)) {
            require(stream != null, "Missing test resource " + path);
            try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
