package dev.tradeui;

import java.util.List;
import java.util.Objects;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** A server-side shop. A shop may be shared between players and opened by any kind of entrance. */
public interface TradeShop {
    int INVENTORY_SIZE = 36;
    int MAX_OFFERS = 256;
    int MAX_ACCOUNTS = 8;
    int MAX_BUNDLES = 999;

    Component title();

    /** Return currently visible offers, accounts, and resale quotes for this player without changing state. */
    View view(ServerPlayer player);

    /** Complete the entire order or leave shop and inventory state intact. */
    Result buy(ServerPlayer player, Offer offer, int bundles);

    /** Complete all quoted sales or leave shop and inventory state intact. */
    Result sell(ServerPlayer player, List<Selection> selections);

    record Account(ResourceLocation id, Component name, long balance) {
        public Account {
            Objects.requireNonNull(id);
            Objects.requireNonNull(name);
            if (balance < 0) throw new IllegalArgumentException("Negative account balance");
        }
    }

    /** The icon is a sample; itemsPerBundle and maxBundles describe the actual order. */
    record Offer(ResourceLocation id, Component category, ItemStack icon, Component name, Component details,
                 ResourceLocation account, long price, int itemsPerBundle, int maxBundles) {
        public Offer {
            Objects.requireNonNull(id);
            Objects.requireNonNull(category);
            Objects.requireNonNull(name);
            Objects.requireNonNull(details);
            Objects.requireNonNull(account);
            if (icon.isEmpty() || itemsPerBundle <= 0 || maxBundles <= 0 || maxBundles > MAX_BUNDLES || price < 0
                    || price > Long.MAX_VALUE / maxBundles
                    || itemsPerBundle > Integer.MAX_VALUE / maxBundles) {
                throw new IllegalArgumentException("Invalid trade offer: " + id);
            }
            icon = icon.copyWithCount(1);
        }

        boolean matches(Offer other) {
            return id.equals(other.id) && category.equals(other.category) && name.equals(other.name)
                    && details.equals(other.details) && account.equals(other.account) && price == other.price
                    && itemsPerBundle == other.itemsPerBundle && maxBundles == other.maxBundles
                    && ItemStack.matches(icon, other.icon);
        }
    }

    /** The slot is an index in Inventory.items. A price of -1 shows a stack that this shop cannot buy. */
    record Sale(int slot, ItemStack stack, long pricePerItem) {
        public Sale {
            if (slot < 0 || slot >= INVENTORY_SIZE || stack.isEmpty() || pricePerItem < -1
                    || pricePerItem > Long.MAX_VALUE / INVENTORY_SIZE / stack.getCount()) {
                throw new IllegalArgumentException("Invalid resale quote for slot " + slot);
            }
            stack = stack.copy();
        }

        boolean matches(Sale other) {
            return slot == other.slot && pricePerItem == other.pricePerItem && ItemStack.matches(stack, other.stack);
        }
    }

    record Selection(Sale sale, int count) {
        public Selection {
            if (count <= 0 || count > sale.stack().getCount() || sale.pricePerItem() < 0) {
                throw new IllegalArgumentException("Invalid resale quantity");
            }
        }

        public long total() {
            return sale.pricePerItem() * count;
        }
    }

    /** A null saleAccount describes a shop with purchasing only. IDs and inventory slots must be unique. */
    record View(List<Account> accounts, List<Offer> offers, ResourceLocation saleAccount, List<Sale> sales) {
        public View {
            accounts = List.copyOf(accounts);
            offers = List.copyOf(offers);
            sales = List.copyOf(sales);
            if (accounts.size() > MAX_ACCOUNTS || offers.size() > MAX_OFFERS || sales.size() > INVENTORY_SIZE) {
                throw new IllegalArgumentException("Shop view exceeds protocol limits");
            }
            var ids = accounts.stream().map(Account::id).collect(java.util.stream.Collectors.toSet());
            if (ids.size() != accounts.size()
                    || offers.stream().anyMatch(offer -> !ids.contains(offer.account()))
                    || offers.stream().map(Offer::id).distinct().count() != offers.size()
                    || saleAccount != null && !ids.contains(saleAccount)
                    || saleAccount == null && !sales.isEmpty()
                    || sales.stream().map(Sale::slot).distinct().count() != sales.size()) {
                throw new IllegalArgumentException("Inconsistent shop view");
            }
        }

        public Account account(ResourceLocation id) {
            return accounts.stream().filter(account -> account.id().equals(id)).findFirst().orElse(null);
        }

        public Offer offer(ResourceLocation id) {
            return offers.stream().filter(offer -> offer.id().equals(id)).findFirst().orElse(null);
        }

        public Sale sale(int slot) {
            return sales.stream().filter(sale -> sale.slot() == slot).findFirst().orElse(null);
        }

        boolean matches(View other) {
            if (!accounts.equals(other.accounts) || !Objects.equals(saleAccount, other.saleAccount)
                    || offers.size() != other.offers.size() || sales.size() != other.sales.size()) return false;
            for (int index = 0; index < offers.size(); index++) {
                if (!offers.get(index).matches(other.offers.get(index))) return false;
            }
            for (int index = 0; index < sales.size(); index++) {
                if (!sales.get(index).matches(other.sales.get(index))) return false;
            }
            return true;
        }
    }

    record Result(boolean success, Component message) {
        public Result {
            Objects.requireNonNull(message);
        }

        public static Result accepted(Component message) {
            return new Result(true, message);
        }

        public static Result rejected(Component message) {
            return new Result(false, message);
        }
    }
}
