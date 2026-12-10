package dev.craftov;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import dev.tradeui.TradeShop;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

record TradePrices(List<RaidConfig.Trade> offers, Map<ResourceLocation, Integer> materials,
                   Map<ResourceLocation, Integer> attachmentPrices, Map<ResourceLocation, Integer> gunPrices,
                   Map<ResourceLocation, Integer> gunDurability, Map<ResourceLocation, Integer> ammoPrices,
                   Map<ResourceLocation, Integer> potionPrices, Map<ResourceLocation, Integer> arrowPrices,
                   int boughtStorageDisks, Availability availability)
        implements CustomPacketPayload {
    static final Type<TradePrices> TYPE = new Type<>(Craftov.id("trade_prices"));
    private static final StreamCodec<FriendlyByteBuf, TradePrices> CODEC =
            StreamCodec.ofMember(TradePrices::write, TradePrices::read);
    private static final int FALLBACK_SALE_PRICE = 1;
    private static final String MENU_ICON = "craftovMenuIcon";

    record Availability(int tier, boolean cinderUnlocked, boolean snowExtracted, Set<RaidConfig.TradeGate> questOffers) {
        static Availability from(TeamData team) {
            var questOffers = EnumSet.noneOf(RaidConfig.TradeGate.class);
            for (var gate : RaidConfig.TradeGate.values()) {
                if (gate.quest != null && (Operations.complete(team, gate.quest)
                        || gate.legacyTier > 0 && team.legacyVendorTier() >= gate.legacyTier)) {
                    questOffers.add(gate);
                }
            }
            return new Availability(Operations.vendorTier(team), team.cinderUnlocked, team.snowExtracted,
                    Set.copyOf(questOffers));
        }

        boolean unlocked(RaidConfig.Trade offer) {
            if (tier < Math.min(offer.unlock(), Operations.VENDOR_MILESTONES.size())) return false;
            return switch (offer.gate()) {
                case NONE -> true;
                case CINDER_UNLOCKED -> cinderUnlocked;
                case SNOW_EXTRACTED -> snowExtracted;
                default -> questOffers.contains(offer.gate());
            };
        }
    }

    static TradePrices from(RaidConfig.Rules rules, TeamData team) {
        var offers = RaidConfig.VENDOR_STATIONS.stream()
                .flatMap(station -> rules.vendors().get(station).stream()).toList();
        return new TradePrices(offers, Map.copyOf(rules.sell()), rules.attachmentSell(), rules.gunSell(),
                rules.gunDurability(), rules.ammoSell(), rules.potionSell(), rules.arrowSell(),
                team.boughtStorageDisks, Availability.from(team));
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("12").optional().playToClient(TYPE, CODEC, (prices, context) -> CraftovClient.prices(prices));
    }

    @Override
    public Type<TradePrices> type() {
        return TYPE;
    }

    void sendTo(ServerPlayer player) {
        if (player.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(player, this);
    }

    long buyPrice(RaidConfig.Trade offer) {
        if (RaidConfig.SAND_TRADE.equals(offer)) return 2 * salePrice(offer.stack().create());
        if (!offer.isStorageDisk() || boughtStorageDisks == 0) return offer.buy();
        double hundreds = offer.buy() * Math.pow(1.35, boughtStorageDisks) / 100;
        if (hundreds >= Long.MAX_VALUE / 100) return Long.MAX_VALUE;
        return Math.max(offer.buy(), Math.round(hundreds) * 100);
    }

    RaidConfig.Trade offerFor(ItemStack stack) {
        var exchange = RaidConfig.currencyTrade(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (exchange != null) return exchange;
        for (var offer : offers) {
            if (availability.unlocked(offer) && offer.stack().matches(stack)) return offer;
        }
        return null;
    }

    long salePrice(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        int basePrice = baseSalePrice(stack);
        long price = switch (stack.getItem()) {
            case IGun gun -> {
                var condition = GunDurability.recorded(stack);
                int gunPrice = condition == null ? basePrice : condition.resalePrice(basePrice);
                yield gunPrice + loadedAmmoPrice(stack, gun);
            }
            case IAmmoBox box when !box.isCreative(stack) && !box.isAllTypeCreative(stack) ->
                    basePrice + ammoPrice(box.getAmmoId(stack), box.getAmmoCount(stack));
            default -> basePrice;
        };
        return Math.min(price, Long.MAX_VALUE / TradeShop.INVENTORY_SIZE / stack.getCount());
    }

    private long loadedAmmoPrice(ItemStack stack, IGun gun) {
        if (gun.useDummyAmmo(stack)) return 0;
        var index = TimelessAPI.getCommonGunIndex(gun.getGunId(stack)).orElse(null);
        if (index == null || !index.canUnloadAmmo()) return 0;
        var data = index.getGunData();
        boolean chambered = data.getBolt() != Bolt.OPEN_BOLT && gun.hasBulletInBarrel(stack);
        long rounds = Math.max(0, gun.getCurrentAmmoCount(stack)) + (chambered ? 1L : 0L);
        return ammoPrice(data.getAmmoId(), rounds);
    }

    private long ammoPrice(ResourceLocation id, long rounds) {
        if (rounds <= 0 || TimelessAPI.getCommonAmmoIndex(id).isEmpty()) return 0;
        return rounds * baseSalePrice(AmmoItemBuilder.create().setId(id).build());
    }

    int baseSalePrice(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        int ornament = Ornaments.salePrice(stack);
        if (ornament >= 0) return ornament;
        var itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        var exchange = RaidConfig.currencyTrade(itemId);
        if (exchange != null) return exchange.sell();
        int fallback = FALLBACK_SALE_PRICE;
        for (var offer : offers) {
            if (!offer.stack().matches(stack)) continue;
            if (offer.sell() > 0) return offer.sell();
            // Some older packs sell ammo batches for less than one currency unit per round.
            if (offer.buy() < (long) fallback * offer.stack().count()) fallback = 0;
        }
        if (stack.getItem() instanceof IAttachment attachment) {
            Integer price = attachmentPrices.get(attachment.getAttachmentId(stack));
            if (price != null) return price;
        }
        if (stack.getItem() instanceof IGun gun) {
            Integer price = gunPrices.get(gun.getGunId(stack));
            if (price != null) return price;
        }
        if (stack.getItem() instanceof IAmmo ammo) {
            Integer price = ammoPrices.get(ammo.getAmmoId(stack));
            if (price != null) return price;
        }
        boolean tippedArrow = stack.is(Items.TIPPED_ARROW);
        if (tippedArrow || stack.is(Items.POTION)) {
            var contents = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
            var prices = tippedArrow ? arrowPrices : potionPrices;
            Integer price = tippedArrow && CrossbowLoadout.isLevitationArrowContents(contents)
                    ? prices.get(CrossbowLoadout.LEVITATION_ARROW_ID)
                    : contents.potion().flatMap(holder -> holder.unwrapKey()).map(key -> prices.get(key.location())).orElse(null);
            if (price != null) return price;
        }
        Integer price = materials.get(itemId);
        if (price != null) return price;
        return fallback == 0 ? fallback : TraderStock.resalePrice(stack, fallback);
    }

    Component saleTooltip(ItemStack stack) {
        long price = salePrice(stack);
        if (price == 0) return Component.translatable("tooltip.craftov.recycle");
        if (stack.getCount() == 1) return Component.translatable("tooltip.craftov.sell", price);
        return Component.translatable("tooltip.craftov.sell_stack", price, price * stack.getCount());
    }

    Component buyTooltip(RaidConfig.Trade offer) {
        return Component.translatable("tooltip.craftov.buy", offer.stack().count(), buyPrice(offer));
    }

    static boolean isMenuIcon(ItemStack stack) {
        return hasFlag(stack, MENU_ICON);
    }

    private static boolean hasFlag(ItemStack stack, String flag) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(flag);
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeCollection(offers, (buf, offer) -> {
            var stack = offer.stack();
            buf.writeEnum(stack.kind());
            buf.writeResourceLocation(stack.id());
            buf.writeVarInt(stack.count());
            buf.writeVarInt(offer.buy());
            buf.writeVarInt(offer.sell());
            buf.writeVarInt(offer.unlock());
            buf.writeEnum(offer.gate());
        });
        buffer.writeMap(materials, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeVarInt);
        buffer.writeMap(attachmentPrices, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeVarInt);
        buffer.writeMap(gunPrices, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeVarInt);
        buffer.writeMap(gunDurability, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeVarInt);
        buffer.writeMap(ammoPrices, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeVarInt);
        buffer.writeMap(potionPrices, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeVarInt);
        buffer.writeMap(arrowPrices, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeVarInt);
        buffer.writeVarInt(boughtStorageDisks);
        buffer.writeVarInt(availability.tier());
        buffer.writeBoolean(availability.cinderUnlocked());
        buffer.writeBoolean(availability.snowExtracted());
        buffer.writeCollection(availability.questOffers(), FriendlyByteBuf::writeEnum);
    }

    private static TradePrices read(FriendlyByteBuf buffer) {
        List<RaidConfig.Trade> offers = buffer.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, TradeShop.MAX_OFFERS), buf -> {
            var stack = new RaidConfig.Stack(buf.readEnum(RaidConfig.Kind.class), buf.readResourceLocation(),
                    buf.readVarInt());
            return new RaidConfig.Trade(stack, buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readEnum(RaidConfig.TradeGate.class));
        });
        Map<ResourceLocation, Integer> materials = buffer.readMap(
                FriendlyByteBuf.limitValue(HashMap::new, BuiltInRegistries.ITEM.size()),
                FriendlyByteBuf::readResourceLocation, FriendlyByteBuf::readVarInt);
        Map<ResourceLocation, Integer> attachmentPrices = buffer.readMap(
                FriendlyByteBuf.limitValue(HashMap::new, RaidConfig.MAX_ATTACHMENT_PRICES),
                FriendlyByteBuf::readResourceLocation, FriendlyByteBuf::readVarInt);
        Map<ResourceLocation, Integer> gunPrices = buffer.readMap(
                FriendlyByteBuf.limitValue(HashMap::new, RaidConfig.MAX_GUN_PRICES),
                FriendlyByteBuf::readResourceLocation, FriendlyByteBuf::readVarInt);
        Map<ResourceLocation, Integer> gunDurability = buffer.readMap(
                FriendlyByteBuf.limitValue(HashMap::new, RaidConfig.MAX_GUN_PRICES),
                FriendlyByteBuf::readResourceLocation, FriendlyByteBuf::readVarInt);
        Map<ResourceLocation, Integer> ammoPrices = buffer.readMap(
                FriendlyByteBuf.limitValue(HashMap::new, RaidConfig.MAX_AMMO_PRICES),
                FriendlyByteBuf::readResourceLocation, FriendlyByteBuf::readVarInt);
        Map<ResourceLocation, Integer> potionPrices = buffer.readMap(
                FriendlyByteBuf.limitValue(HashMap::new, BuiltInRegistries.POTION.size()),
                FriendlyByteBuf::readResourceLocation, FriendlyByteBuf::readVarInt);
        Map<ResourceLocation, Integer> arrowPrices = buffer.readMap(
                FriendlyByteBuf.limitValue(HashMap::new, BuiltInRegistries.POTION.size() + 1),
                FriendlyByteBuf::readResourceLocation, FriendlyByteBuf::readVarInt);
        int boughtStorageDisks = buffer.readVarInt();
        int tier = buffer.readVarInt();
        boolean cinderUnlocked = buffer.readBoolean();
        boolean snowExtracted = buffer.readBoolean();
        List<RaidConfig.TradeGate> questOffers = buffer.readCollection(FriendlyByteBuf.limitValue(ArrayList::new,
                RaidConfig.TradeGate.values().length), buf -> buf.readEnum(RaidConfig.TradeGate.class));
        return new TradePrices(List.copyOf(offers), Map.copyOf(materials), Map.copyOf(attachmentPrices), Map.copyOf(gunPrices),
                Map.copyOf(gunDurability), Map.copyOf(ammoPrices), Map.copyOf(potionPrices), Map.copyOf(arrowPrices),
                boughtStorageDisks, new Availability(tier, cinderUnlocked, snowExtracted, Set.copyOf(questOffers)));
    }
}
