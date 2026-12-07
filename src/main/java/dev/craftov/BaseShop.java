package dev.craftov;

import dev.tradeui.TradeInventory;
import dev.tradeui.TradeShop;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class BaseShop implements TradeShop {
    private static final ResourceLocation FUNDS = Craftov.id("funds");
    private static final ResourceLocation RAID_EXPERIENCE = Craftov.id("raid_experience");
    private static final ResourceLocation DRAW = Craftov.id("ornament_draw");
    private static final int MAX_BUNDLES = 64;
    private static final List<Component> CATEGORY_ORDER = List.of(
            text("category.weapons"), text("category.ammo"), text("category.attachments"), text("category.armor"),
            text("category.supplies"), text("category.misc"), text("category.exchange"), text("category.recipes"));

    private final RaidServer game;
    private final Map<ResourceLocation, RaidConfig.Trade> offers = new LinkedHashMap<>();

    BaseShop(RaidServer game) {
        this.game = game;
        int index = 0;
        for (var station : RaidConfig.VENDOR_STATIONS) {
            for (var offer : game.rules().vendors().get(station)) {
                offers.put(Craftov.id("offer/" + index++), offer);
            }
        }
        validateCapacity(offers.size(), game.manufacturing().recipes().stream().filter(recipe -> recipe.basePrice() > 0).count());
        for (var offer : RaidConfig.CURRENCY_TRADES) {
            offers.put(Craftov.id("iron_exchange/" + offer.stack().id().getPath()), offer);
        }
    }

    static void validateCapacity(int configuredOffers, long recipeOffers) {
        long total = configuredOffers + recipeOffers + RaidConfig.CURRENCY_TRADES.size() + FishingEquipment.STOCK.size() + 1;
        if (total > MAX_OFFERS) {
            throw new IllegalArgumentException("Base shop config can show " + total + " offers (Trade UI limit: " + MAX_OFFERS + ")");
        }
    }

    @Override
    public Component title() {
        return text("title");
    }

    @Override
    public View view(ServerPlayer player) {
        var team = game.team();
        var prices = game.prices();
        var availability = TradePrices.Availability.from(team);
        var visible = new ArrayList<Offer>();
        for (var entry : offers.entrySet()) {
            var offer = entry.getValue();
            if (!availability.unlocked(offer)) continue;
            var stack = offer.stack().create();
            if (stack.isEmpty()) continue;
            Component details = offer.isStorageDisk() ? text("storage_disk_price") : Component.empty();
            if (stack.is(Items.EXPERIENCE_BOTTLE)) {
                details = Component.translatable("shop.craftov.experience_bottle", RaidExperience.BOTTLE_POINTS);
            }
            visible.add(new Offer(entry.getKey(), category(offer, stack), stack, offer.stack().displayName(), details,
                    FUNDS, prices.buyPrice(offer), offer.stack().count(), offer.isStorageDisk() ? 1 : MAX_BUNDLES));
        }
        for (var recipe : game.manufacturing().recipes()) {
            if (recipe.basePrice() <= 0 || recipe.learned(team) || !recipe.available(team)) continue;
            visible.add(new Offer(Craftov.id("recipe/" + recipe.id()), text("category.recipes"), recipe.book(),
                    recipe.book().getHoverName(), Component.translatable("craftov.craft.recipe_purchase"),
                    FUNDS, recipe.basePrice(), 1, 1));
        }
        for (var rod : FishingEquipment.STOCK) {
            if (!Operations.complete(team, rod.requirement())) continue;
            var stack = rod.create(player.registryAccess());
            visible.add(new Offer(Craftov.id(rod.id()), text("category.misc"), stack, stack.getHoverName(),
                    Component.empty(), FUNDS, rod.price(), 1, MAX_BUNDLES));
        }
        visible.add(new Offer(DRAW, text("category.exchange"), new ItemStack(Items.AMETHYST_SHARD),
                Component.translatable("ornament.craftov.draw"), Component.translatable("ornament.craftov.odds",
                        Ornaments.TIER_I_CHANCE, Ornaments.TIER_II_CHANCE, Ornaments.TIER_III_CHANCE),
                RAID_EXPERIENCE, Ornaments.DRAW_COST, 1, 1));
        visible.sort(Comparator.comparingInt((Offer offer) -> CATEGORY_ORDER.indexOf(offer.category()))
                .thenComparingInt(offer -> crossbowAmmoOrder(offer.icon())));
        var sales = new ArrayList<Sale>();
        var inventory = player.getInventory().items;
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.get(slot);
            if (!stack.isEmpty()) sales.add(new Sale(slot, stack, canSell(stack) ? prices.salePrice(stack) : -1));
        }
        return new View(List.of(new Account(FUNDS, text("funds"), team.funds),
                new Account(RAID_EXPERIENCE, text("raid_experience"), team.raidExperience)), visible, FUNDS, sales);
    }

    @Override
    public Result buy(ServerPlayer player, Offer quote, int bundles) {
        if (quote.id().equals(DRAW)) return draw(player);
        if (quote.id().getNamespace().equals(Craftov.ID) && quote.id().getPath().startsWith("recipe/")) {
            var recipe = game.manufacturing().recipe(quote.id().getPath().substring("recipe/".length()));
            if (recipe == null || bundles != 1 || !game.buyRecipe(player, recipe)) return rejected("unavailable");
            return Result.accepted(Component.translatable("manufacturing.craftov.team_registered", recipe.output().displayName()));
        }
        var offer = offers.get(quote.id());
        var team = game.team();
        if (offer == null) {
            boolean fishingStock = FishingEquipment.STOCK.stream().anyMatch(rod -> Craftov.id(rod.id()).equals(quote.id())
                    && Operations.complete(team, rod.requirement()));
            if (!fishingStock) return rejected("unavailable");
        } else if (!TradePrices.Availability.from(team).unlocked(offer)) {
            return rejected("unavailable");
        }
        long price = quote.price() * bundles;
        if (team.funds < price) return rejected("insufficient");
        if (!TradeInventory.tryGive(player.getInventory(), quote.icon(), quote.itemsPerBundle() * bundles)) {
            return rejected("inventory_full");
        }
        team.funds -= price;
        if (offer != null && offer.isStorageDisk()) game.storageDiskPurchased();
        team.setDirty();
        return Result.accepted(Component.translatable("shop.craftov.bought", quote.itemsPerBundle() * bundles, quote.name(), price));
    }

    @Override
    public Result sell(ServerPlayer player, List<Selection> selections) {
        var team = game.team();
        long total = 0;
        int items = 0;
        for (var selection : selections) {
            total += selection.total();
            items += selection.count();
        }
        if (total > Long.MAX_VALUE - team.funds) return rejected("balance_full");
        var inventory = player.getInventory();
        for (var selection : selections) inventory.removeItem(selection.sale().slot(), selection.count());
        inventory.setChanged();
        if (total > 0) team.credit(total);
        return Result.accepted(Component.translatable(total > 0 ? "shop.craftov.sold" : "shop.craftov.recycled", items, total));
    }

    private Result draw(ServerPlayer player) {
        var team = game.team();
        if (team.raidExperience < Ornaments.DRAW_COST) {
            return Result.rejected(Component.translatable("ornament.craftov.insufficient"));
        }
        var inventory = player.getInventory();
        if (inventory.getFreeSlot() < 0) return rejected("inventory_full");
        ItemStack reward = Ornaments.draw(player.getRandom());
        if (!TradeInventory.tryGive(inventory, reward, 1)) return rejected("inventory_full");
        team.raidExperience -= Ornaments.DRAW_COST;
        team.setDirty();
        game.ornamentDrawn(player);
        var name = reward.getHoverName().copy().withStyle(reward.getRarity().getStyleModifier());
        return Result.accepted(Component.translatable("ornament.craftov.reward", name));
    }

    private static Component category(RaidConfig.Trade offer, ItemStack stack) {
        String category = switch (offer.stack().kind()) {
            case GUN -> "weapons";
            case AMMO -> "ammo";
            case ATTACHMENT -> "attachments";
            case POTION -> "supplies";
            case ITEM -> {
                if (offer.stack().isCurrency()) yield "exchange";
                if (stack.is(Items.CROSSBOW)) yield "weapons";
                if (stack.is(Items.ARROW) || stack.is(Items.TNT)) yield "ammo";
                if (stack.getItem() instanceof ArmorItem || offer.stack().id().equals(Craftov.BALLISTIC_LINER.getId())) {
                    yield "armor";
                }
                if (stack.has(DataComponents.FOOD)) yield "supplies";
                yield "misc";
            }
        };
        return text("category." + category);
    }

    private static int crossbowAmmoOrder(ItemStack stack) {
        if (stack.is(Items.ARROW)) return 1;
        if (stack.is(Items.TNT)) return 2;
        return 0;
    }

    static boolean canSell(ItemStack stack) {
        return !FieldOperations.isDocument(stack) && !stack.is(Craftov.CINDER_KEY.get()) && !stack.is(Craftov.WARDEN_KEY.get())
                && !StorageDisk.isDisk(stack) && (!BaseSouvenirs.contains(stack) || stack.is(Items.JUKEBOX));
    }

    private static Component text(String suffix) {
        return Component.translatable("shop.craftov." + suffix);
    }

    private static Result rejected(String suffix) {
        return Result.rejected(text(suffix));
    }
}
