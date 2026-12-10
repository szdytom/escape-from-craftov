package dev.craftov;

import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IGun;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

final class TraderStock {
    private static final List<Offer> FIXED_OFFERS = List.of(
            new Offer(stack(RaidConfig.Kind.ITEM, "minecraft:blaze_powder", 2),
                    new ItemCost(Items.IRON_INGOT, 1), 100, 10),
            new Offer(stack(RaidConfig.Kind.ATTACHMENT, "tacz:scope_reap_ir", 1),
                    new ItemCost(Items.IRON_INGOT, 30), 5200, 1));
    private static final Offer TOTEM_OF_UNDYING = new Offer(
            stack(RaidConfig.Kind.ITEM, "minecraft:totem_of_undying", 1),
            new ItemCost(Items.IRON_INGOT, 24), 3600, 5);
    private static final int ENCHANTED_GOLDEN_APPLE_RESALE = 3600;
    private static final List<GunSupply> WEAPONS = List.of(
            gun("hk_mp7a1", 43, 9500, "46x30", 24, 6, 65),
            gun("p90", 46, 10300, "57x28", 24, 6, 65),
            gun("vector45", 41, 9000, "45acp", 24, 6, 65),
            gun("ak74m", 52, 12000, "545x39", 24, 7, 80),
            gun("mcx_spear_lt", 59, 13700, "300blk", 24, 8, 110),
            gun("scar_h", 64, 15500, "308", 18, 9, 170));
    private static final List<Offer> ATTACHMENTS = List.of(
            attachment("sight_552", 5),
            attachment("grip_magpul_afg_2", 4),
            attachment("extended_mag_1", 7),
            attachment("light_extended_mag_1", 5),
            attachment("muzzle_silencer_socom_rc1", 12),
            attachment("scope_acog_ta31", 10),
            attachment("scope_elcan_4x", 11));

    private record Offer(RaidConfig.Stack item, ItemCost cost, int resale, int stock) {
        MerchantOffer create() {
            return new MerchantOffer(cost, Optional.empty(), item.create(), stock, 0, 0);
        }
    }

    private record GunSupply(Offer gun, Offer ammo) {}

    static MerchantOffers create(RandomSource random) {
        var offers = new MerchantOffers();
        for (var offer : FIXED_OFFERS) offers.add(offer.create());
        offers.add(TOTEM_OF_UNDYING.create());

        var guns = new ArrayList<>(WEAPONS);
        var attachments = new ArrayList<>(ATTACHMENTS);
        var first = guns.remove(random.nextInt(guns.size()));
        var second = guns.remove(random.nextInt(guns.size()));
        offers.add(first.gun.create());
        offers.add(second.gun.create());
        offers.add(attachments.remove(random.nextInt(attachments.size())).create());
        offers.add(attachments.remove(random.nextInt(attachments.size())).create());
        offers.add(first.ammo.create());
        offers.add(second.ammo.create());
        return offers;
    }

    static MerchantOffers snow(TeamData team, long seed, int squad) {
        var offers = new MerchantOffers();
        int stock = (squad + 2) / 2;
        offers.add(snowAmmo("45acp", 32, 4, stock));
        offers.add(snowAmmo("762x39", 24, 5, stock));
        offers.add(snowAmmo("556x45", 36, 6, stock));
        offers.add(snowAmmo("30_06", 8, 4, stock));
        offers.add(ironOffer(new RaidConfig.Stack(RaidConfig.Kind.POTION,
                ResourceLocation.withDefaultNamespace("strong_healing"), 2).create(), 2));
        var random = RandomSource.create(seed);
        if (Operations.complete(team, Operations.SNOW_SUPPLY)) {
            offers.add(snowAmmo("58x42", 24, 6, stock));
            List<Offer> rotating = List.of(attachment("muzzle_silencer_knight_qd", 10), attachment("scope_lpvo_1_6", 12));
            offers.add(rotating.get(random.nextInt(rotating.size())).create());
        } else {
            offers.add(ATTACHMENTS.get(random.nextInt(ATTACHMENTS.size())).create());
        }
        return offers;
    }

    private static MerchantOffer snowAmmo(String path, int count, int iron, int stock) {
        return new Offer(stack(RaidConfig.Kind.AMMO, "tacz:" + path, count),
                new ItemCost(Items.IRON_INGOT, iron), 0, stock).create();
    }

    static int resalePrice(ItemStack stack, int fallback) {
        for (var offer : FIXED_OFFERS) {
            if (offer.item.matches(stack)) return offer.resale;
        }
        if (stack.is(Items.ENCHANTED_GOLDEN_APPLE)) return ENCHANTED_GOLDEN_APPLE_RESALE;
        if (TOTEM_OF_UNDYING.item.matches(stack)) return TOTEM_OF_UNDYING.resale;
        if (!(stack.getItem() instanceof IGun || stack.getItem() instanceof IAmmo)) return fallback;
        for (var weapon : WEAPONS) {
            if (weapon.gun.item.matches(stack)) return weapon.gun.resale;
            if (weapon.ammo.item.matches(stack)) return weapon.ammo.resale;
        }
        return fallback;
    }

    static void addManufacturing(MerchantOffers offers, Manufacturing manufacturing, TeamData team, long seed) {
        var random = RandomSource.create(seed ^ 0x27e4d1235d792acbL);
        if (Operations.complete(team, Operations.LINE_PLAN)) {
            offers.add(ironOffer(new ItemStack(Items.FISHING_ROD), 4));
        }
        if (!team.brewingInstalled && Operations.complete(team, Operations.WEST)) {
            offers.add(ironOffer(new ItemStack(Items.BREWING_STAND), Manufacturing.BREWING_PRICE));
        }
        var supplies = manufacturing.fieldSupplies().stream()
                .filter(supply -> Manufacturing.available(team, supply.requires())).toList();
        if (!supplies.isEmpty()) {
            var supply = supplies.get(random.nextInt(supplies.size()));
            offers.add(ironOffer(supply.stack().create(), supply.iron()));
        }
        var books = new ArrayList<Manufacturing.Recipe>();
        for (var recipe : manufacturing.recipes()) {
            if (recipe.fieldPrice() <= 0 || !recipe.available(team) || recipe.learned(team)) continue;
            if (recipe.source() == Manufacturing.Source.FIELD_TRADER) {
                offers.add(ironOffer(recipe.book(), recipe.fieldPrice()));
            } else {
                books.add(recipe);
            }
        }
        if (!books.isEmpty() && random.nextInt(4) == 0) {
            var book = books.get(random.nextInt(books.size()));
            offers.add(ironOffer(book.book(), book.fieldPrice()));
        }
    }

    private static MerchantOffer ironOffer(ItemStack stack, int iron) {
        return new MerchantOffer(new ItemCost(Items.IRON_INGOT, iron), Optional.empty(), stack, 1, 0, 0);
    }

    private static GunSupply gun(String gun, int price, int resale, String caliber, int rounds,
                                 int ammoPrice, int roundResale) {
        return new GunSupply(
                new Offer(stack(RaidConfig.Kind.GUN, "tacz:" + gun, 1), new ItemCost(Items.IRON_INGOT, price), resale, 1),
                new Offer(stack(RaidConfig.Kind.AMMO, "tacz:" + caliber, rounds),
                        new ItemCost(Items.IRON_INGOT, ammoPrice), roundResale, 4));
    }

    private static Offer attachment(String id, int price) {
        return new Offer(stack(RaidConfig.Kind.ATTACHMENT, "tacz:" + id, 1), new ItemCost(Items.IRON_INGOT, price), 0, 2);
    }

    private static RaidConfig.Stack stack(RaidConfig.Kind kind, String id, int count) {
        return new RaidConfig.Stack(kind, ResourceLocation.parse(id), count);
    }
}
