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
            new Offer(stack(RaidConfig.Kind.ITEM, "minecraft:blaze_rod", 2),
                    new ItemCost(Items.IRON_INGOT, 1), 100, 1),
            new Offer(stack(RaidConfig.Kind.ATTACHMENT, "tacz:scope_reap_ir", 1),
                    new ItemCost(Items.IRON_INGOT, 18), 2500, 1),
            new Offer(stack(RaidConfig.Kind.ITEM, "minecraft:enchanted_golden_apple", 1),
                    new ItemCost(Items.IRON_INGOT, 15), 2100, 1));
    private static final List<GunSupply> WEAPONS = List.of(
            gun("hk_mp7a1", 31, 6700, "46x30", 24, 4, 36),
            gun("p90", 33, 7200, "57x28", 24, 4, 36),
            gun("vector45", 29, 6300, "45acp", 24, 4, 36),
            gun("ak74m", 36, 7800, "545x39", 24, 4, 36),
            gun("mcx_spear_lt", 40, 8700, "300blk", 24, 5, 45),
            gun("scar_h", 44, 9600, "308", 18, 5, 58));
    private static final List<Offer> ATTACHMENTS = List.of(
            attachment("sight_552", 4),
            attachment("grip_magpul_afg_2", 3),
            attachment("extended_mag_1", 5),
            attachment("light_extended_mag_1", 4),
            attachment("muzzle_silencer_socom_rc1", 8),
            attachment("scope_acog_ta31", 7),
            attachment("scope_elcan_4x", 8));

    private record Offer(RaidConfig.Stack item, ItemCost cost, int resale, int stock) {
        MerchantOffer create() {
            return new MerchantOffer(cost, Optional.empty(), item.create(), stock, 0, 0);
        }
    }

    private record GunSupply(Offer gun, Offer ammo) {}

    static MerchantOffers create(RandomSource random) {
        var offers = new MerchantOffers();
        for (var offer : FIXED_OFFERS) offers.add(offer.create());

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

    static int resalePrice(ItemStack stack, int fallback) {
        for (var offer : FIXED_OFFERS) {
            if (offer.item.matches(stack)) return offer.resale;
        }
        if (!(stack.getItem() instanceof IGun || stack.getItem() instanceof IAmmo)) return fallback;
        for (var weapon : WEAPONS) {
            if (weapon.gun.item.matches(stack)) return weapon.gun.resale;
            if (weapon.ammo.item.matches(stack)) return weapon.ammo.resale;
        }
        return fallback;
    }

    static void addManufacturing(MerchantOffers offers, Manufacturing manufacturing, TeamData team, long seed) {
        var random = RandomSource.create(seed ^ 0x27e4d1235d792acbL);
        if (!team.brewingInstalled && Operations.complete(team, Operations.WEST)) {
            offers.add(ironOffer(new ItemStack(Items.BREWING_STAND), Manufacturing.BREWING_PRICE));
        }
        var supplies = manufacturing.fieldSupplies().stream()
                .filter(supply -> Manufacturing.available(team, supply.requires())).toList();
        if (!supplies.isEmpty()) {
            var supply = supplies.get(random.nextInt(supplies.size()));
            offers.add(ironOffer(supply.stack().create(), supply.iron()));
        }
        var books = manufacturing.recipes().stream().filter(recipe -> recipe.fieldPrice() > 0
                && recipe.available(team) && !team.learnedRecipes.contains(recipe.id())).toList();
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
