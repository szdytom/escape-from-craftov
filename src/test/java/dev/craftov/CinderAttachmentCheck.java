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

public final class CinderAttachmentCheck {
    private static final Set<String> FREIGHT = Set.of(
            "tacz:sight_552", "tacz:grip_magpul_afg_2", "tacz:stock_moe", "tacz:scope_acog_ta31",
            "tacz:grip_cobra", "tacz:laser_compact", "tacz:shotgun_extended_mag_1", "tacz:muzzle_choke_sg");
    private static final Set<String> BONDED = Set.of(
            "tacz:scope_acog_ta31", "tacz:muzzle_silencer_socom_rc1", "tacz:extended_mag_1",
            "tacz:scope_hamr", "tacz:stock_heavy_ctr", "tacz:extended_mag_2", "tacz:light_extended_mag_2");
    private static final Map<String, Integer> NEW_PRICES = Map.of(
            "tacz:scope_hamr", 3000,
            "tacz:grip_cobra", 900,
            "tacz:laser_compact", 1100,
            "tacz:stock_heavy_ctr", 1700,
            "tacz:extended_mag_2", 3000,
            "tacz:light_extended_mag_2", 1600,
            "tacz:shotgun_extended_mag_1", 900,
            "tacz:muzzle_choke_sg", 1100);
    private static final Set<String> UNCOMMON = Set.of(
            "tacz:grip_cobra", "tacz:laser_compact", "tacz:shotgun_extended_mag_1", "tacz:muzzle_choke_sg");

    public static void main(String[] args) throws IOException {
        var layout = read("craftov/cinder_layout.json").getAsJsonObject("loot");
        checkTacticalPool(layout, "FREIGHT", 0, FREIGHT);
        checkTacticalPool(layout, "BONDED", 50, BONDED);
        checkCitadelPool(layout.getAsJsonObject("HIGH").getAsJsonArray("pools"));

        var rules = read("craftov/district_rules.json");
        var loadouts = rules.getAsJsonObject("loadouts");
        checkWeapon(loadouts, "OUTDOOR_PATROL", "tacz:hk_mp5a5", 15,
                Set.of("tacz:scope_acog_ta31", "tacz:laser_compact"));
        checkWeapon(loadouts, "OUTDOOR_PATROL", "tacz:vector45", 15, Set.of("tacz:scope_acog_ta31"));
        checkWeapon(loadouts, "CINDER_INDOOR", "tacz:hk_mp5a5", 15, Set.of("tacz:laser_compact"));
        checkWeapon(loadouts, "CINDER_INDOOR", "tacz:m1014", 25,
                Set.of("tacz:muzzle_choke_sg", "tacz:shotgun_extended_mag_1"));
        checkWeapon(loadouts, "CINDER_WARDEN", "tacz:g36k", 20, Set.of("tacz:scope_acog_ta31"));
        checkWeapon(loadouts, "CINDER_WARDEN", "tacz:aug", 20, Set.of("tacz:scope_hamr"));
        checkWeapon(loadouts, "CINDER_WARDEN", "tacz:hk416d", 20,
                Set.of("tacz:scope_acog_ta31", "tacz:scope_hamr"));
        checkWeapon(loadouts, "CINDER_WARDEN", "tacz:qbz_95", 15, Set.of("tacz:extended_mag_2"));
        checkWeapon(loadouts, "CINDER_WARDEN", "tacz:ak12", 15, Set.of("tacz:stock_heavy_ctr"));
        checkWeapon(loadouts, "CINDER_MARKSMAN", "tacz:svd", 15, Set.of("tacz:scope_hamr"));
        checkWeapon(loadouts, "CINDER_MARKSMAN", "tacz:sks_tactical", 15, Set.of("tacz:scope_acog_ta31"));
        checkWeapon(loadouts, "CINDER_MARKSMAN", "tacz:mk14", 15, Set.of("tacz:scope_hamr"));
        checkWeapon(loadouts, "CINDER_MARKSMAN", "tacz:scar_mk20", 15, Set.of("tacz:scope_acog_ta31"));

        var cinderEnemies = read("craftov/cinder_enemies.json");
        checkWeapon(cinderEnemies, "BRIDGE_GUARD", "tacz:m4a1", 100, Set.of("tacz:sight_t2"));
        checkWeapon(cinderEnemies, "FURNACE_WARDEN", "tacz:m4a1", 100, Set.of("tacz:sight_t2"));

        var prices = rules.getAsJsonObject("attachment_sell");
        require(prices.get("tacz:scope_acog_ta31").getAsInt() == 2800, "TA31 resale price changed");
        NEW_PRICES.forEach((id, price) -> require(prices.has(id) && prices.get(id).getAsInt() == price,
                "Incorrect resale price for " + id));
        checkRarities();
        System.out.println("Validated Cinder attachment pools, citadel rolls, NPC loadouts, resale prices and rarities.");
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
        var weapons = enemies.getAsJsonObject(enemy).getAsJsonArray("weapons").asList().stream()
                .map(element -> element.getAsJsonObject())
                .filter(weapon -> weapon.get("gun").getAsString().equals(gun)).toList();
        require(weapons.size() == 1, "Missing " + gun + " for " + enemy);
        var pool = weapons.getFirst().getAsJsonObject("attachment_pool");
        require(pool != null && pool.get("chance").getAsInt() == chance,
                "Incorrect attachment chance for " + gun + " in " + enemy);
        require(ids(pool.getAsJsonArray("items")).equals(expected),
                "Incorrect attachments for " + gun + " in " + enemy);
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
        NEW_PRICES.forEach((id, price) -> {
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
