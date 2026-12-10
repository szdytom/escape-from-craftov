package dev.craftov;

import com.refinedmods.refinedstorage.api.resource.repository.ResourceRepository;
import com.refinedmods.refinedstorage.common.api.grid.view.GridResource;
import com.refinedmods.refinedstorage.common.grid.view.ItemGridResource;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;

final class WarehouseCatalog {
    private static final TagKey<Item> MATERIALS = TagKey.create(Registries.ITEM, Craftov.id("warehouse/materials"));
    private static final TagKey<Item> VALUABLES = TagKey.create(Registries.ITEM, Craftov.id("warehouse/valuables"));
    private static final Comparator<GridResource> BY_NAME =
            Comparator.comparing(GridResource::getSortName, String.CASE_INSENSITIVE_ORDER);

    enum Category {
        ALL, WEAPONS, AMMO, ATTACHMENTS, ARMOR, ORNAMENTS, FOOD, MEDICINE, MATERIALS, VALUABLES, QUEST, OTHER;

        List<Order> orders() {
            return switch (this) {
                case AMMO -> List.of(Order.USABLE, Order.NAME, Order.QUANTITY, Order.PRICE, Order.RARITY);
                case WEAPONS, ARMOR -> List.of(Order.NAME, Order.QUANTITY, Order.PRICE, Order.RARITY, Order.DURABILITY);
                case ORNAMENTS -> List.of(Order.KIND, Order.TIER, Order.QUANTITY);
                default -> List.of(Order.NAME, Order.QUANTITY, Order.PRICE, Order.RARITY);
            };
        }
    }

    enum Order {
        NAME(false), QUANTITY(true), PRICE(true), RARITY(true), USABLE(false), DURABILITY(true),
        KIND(false), TIER(true);

        final boolean descending;

        Order(boolean descending) {
            this.descending = descending;
        }
    }

    static Category category(ItemStack stack) {
        var item = stack.getItem();
        if (item instanceof IGun || item instanceof ProjectileWeaponItem || item instanceof SwordItem
                || item instanceof TridentItem || item instanceof MaceItem) return Category.WEAPONS;
        if (item instanceof IAmmo || item instanceof IAmmoBox || item instanceof ArrowItem || stack.is(ItemTags.ARROWS)
                || stack.is(Items.FIREWORK_ROCKET) || stack.is(Items.TNT) || stack.getItemHolder().is(Craftov.FIREBALL.getKey())) {
            return Category.AMMO;
        }
        if (item instanceof IAttachment) return Category.ATTACHMENTS;
        if (Ornaments.isOrnament(stack) || item instanceof RaidRewards.Liner) return Category.ORNAMENTS;
        if (item instanceof ArmorItem || item instanceof ShieldItem || stack.is(Items.ELYTRA)) return Category.ARMOR;
        if (item instanceof PotionItem) return Category.MEDICINE;
        if (stack.has(DataComponents.FOOD)) return Category.FOOD;
        if (item instanceof RaidRewards.Voucher || stack.getItemHolder().is(Craftov.CINDER_KEY.getKey())
                || stack.getItemHolder().is(Craftov.WARDEN_KEY.getKey()) || FieldOperations.isDocument(stack)
                || stack.getItemHolder().is(Craftov.FIELD_DOCUMENT.getKey())) return Category.QUEST;
        if (stack.is(VALUABLES) || stack.has(DataComponents.JUKEBOX_PLAYABLE)) return Category.VALUABLES;
        if (stack.is(MATERIALS)) return Category.MATERIALS;
        return Category.OTHER;
    }

    static Comparator<GridResource> comparator(Order order, boolean descending, ResourceRepository<GridResource> repository,
                                               TradePrices prices, UsableAmmo ammo) {
        Comparator<GridResource> byOrder = switch (order) {
            case NAME -> descending ? BY_NAME.reversed() : BY_NAME;
            case QUANTITY -> directed(Comparator.comparingLong(item -> item.getAmount(repository)), descending);
            case PRICE -> {
                var priceByItem = new HashMap<GridResource, Long>();
                yield byItemValue(item -> priceByItem.computeIfAbsent(item, key -> price(stack(key), prices)), descending);
            }
            case RARITY -> directed(Comparator.comparing(item -> stack(item).getRarity()), descending);
            case USABLE -> Comparator.comparing(item -> !ammo.matches(stack(item)));
            case DURABILITY -> byItemValue(item -> durability(stack(item), prices), descending);
            case KIND -> {
                var byKind = Comparator.comparing((GridResource item) -> stack(item).getDescriptionId());
                yield directed(byKind, descending).thenComparing(byItemValue(item -> tier(stack(item)), true));
            }
            case TIER -> byItemValue(item -> tier(stack(item)), descending);
        };
        return byOrder.thenComparing(BY_NAME);
    }

    private static <T extends Comparable<? super T>> Comparator<GridResource> byItemValue(
            Function<GridResource, T> key, boolean descending) {
        Comparator<T> order = descending ? Comparator.reverseOrder() : Comparator.naturalOrder();
        return Comparator.comparing(key, Comparator.nullsLast(order));
    }

    private static Comparator<GridResource> directed(Comparator<GridResource> order, boolean descending) {
        return descending ? order.reversed() : order;
    }

    private static ItemStack stack(GridResource item) {
        return item instanceof ItemGridResource resource ? resource.getItemStack() : ItemStack.EMPTY;
    }

    private static Integer tier(ItemStack stack) {
        return Ornaments.isOrnament(stack) ? Ornaments.tier(stack) : null;
    }

    private static Long price(ItemStack stack, TradePrices prices) {
        if (prices == null || !BaseShop.canSell(stack)) return null;
        long price = prices.salePrice(stack.getCount() == 1 ? stack : stack.copyWithCount(1));
        return price > 0 ? price : null;
    }

    private static Double durability(ItemStack stack, TradePrices prices) {
        if (stack.getItem() instanceof IGun) {
            var condition = GunDurability.condition(stack, prices == null ? Map.of() : prices.gunDurability());
            return condition == null ? null : (double) condition.remaining() / condition.maximum();
        }
        return stack.isDamageableItem() ? 1.0 - (double) stack.getDamageValue() / stack.getMaxDamage() : null;
    }

    record UsableAmmo(Set<ResourceLocation> calibers, Set<ProjectileWeaponItem> launchers) {
        static UsableAmmo from(List<ItemStack> inventory) {
            var calibers = new HashSet<ResourceLocation>();
            var launchers = new HashSet<ProjectileWeaponItem>();
            for (var stack : inventory) {
                if (stack.getItem() instanceof IGun gun) {
                    TimelessAPI.getCommonGunIndex(gun.getGunId(stack))
                            .ifPresent(index -> calibers.add(index.getGunData().getAmmoId()));
                } else if (stack.getItem() instanceof ProjectileWeaponItem launcher) {
                    launchers.add(launcher);
                }
            }
            return new UsableAmmo(calibers, launchers);
        }

        boolean matches(ItemStack stack) {
            if (stack.getItem() instanceof IAmmo ammo) return calibers.contains(ammo.getAmmoId(stack));
            if (stack.getItem() instanceof IAmmoBox box) {
                return box.getAmmoCount(stack) > 0 && calibers.contains(box.getAmmoId(stack));
            }
            return launchers.stream().anyMatch(launcher -> launcher.getAllSupportedProjectiles().test(stack)
                    || launcher.getSupportedHeldProjectiles().test(stack));
        }
    }

    private WarehouseCatalog() {}
}
