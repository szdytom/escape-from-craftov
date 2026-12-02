package dev.craftov;

import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

record TradePrices(List<RaidConfig.Trade> offers, Map<ResourceLocation, Integer> materials,
                   Map<ResourceLocation, Integer> attachmentPrices, Map<ResourceLocation, Integer> gunPrices,
                   int chestStep, int boughtChests)
        implements CustomPacketPayload {
    static final Type<TradePrices> TYPE = new Type<>(Craftov.id("trade_prices"));
    private static final StreamCodec<FriendlyByteBuf, TradePrices> CODEC =
            StreamCodec.ofMember(TradePrices::write, TradePrices::read);
    private static final int FALLBACK_SALE_PRICE = 1;
    private static final String MENU_ICON = "craftovMenuIcon";

    static TradePrices from(RaidConfig.Rules rules, int boughtChests) {
        var offers = RaidConfig.VENDOR_STATIONS.stream()
                .flatMap(station -> rules.vendors().get(station).stream()).toList();
        return new TradePrices(offers, Map.copyOf(rules.sell()), rules.attachmentSell(), rules.gunSell(),
                rules.chestPriceStep(), boughtChests);
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("4").optional().playToClient(TYPE, CODEC, (prices, context) -> CraftovClient.prices(prices));
    }

    @Override
    public Type<TradePrices> type() {
        return TYPE;
    }

    void sendTo(ServerPlayer player) {
        if (player.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(player, this);
    }

    long buyPrice(RaidConfig.Trade offer) {
        return offer.buy() + (offer.isStorageChest() ? (long) chestStep * boughtChests : 0);
    }

    RaidConfig.Trade offerFor(ItemStack stack) {
        if (stack.is(Items.IRON_NUGGET)) return RaidConfig.CURRENCY_TRADE;
        for (var offer : offers) {
            if (offer.stack().matches(stack)) return offer;
        }
        return null;
    }

    int salePrice(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        int ornament = Ornaments.salePrice(stack);
        if (ornament >= 0) return ornament;
        if (stack.is(Items.IRON_NUGGET)) return RaidConfig.IRON_NUGGET_VALUE;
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
        Integer price = materials.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (price != null) return price;
        return fallback == 0 ? fallback : TraderStock.resalePrice(stack, fallback);
    }

    Component saleTooltip(ItemStack stack) {
        int price = salePrice(stack);
        if (price == 0) return Component.translatable("tooltip.craftov.recycle");
        if (stack.getCount() == 1) return Component.translatable("tooltip.craftov.sell", price);
        return Component.translatable("tooltip.craftov.sell_stack", price, (long) price * stack.getCount());
    }

    Component buyTooltip(RaidConfig.Trade offer) {
        return Component.translatable("tooltip.craftov.buy", offer.stack().count(), buyPrice(offer));
    }

    static void markMenuIcon(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(MENU_ICON, true));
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
        });
        buffer.writeMap(materials, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeVarInt);
        buffer.writeMap(attachmentPrices, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeVarInt);
        buffer.writeMap(gunPrices, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeVarInt);
        buffer.writeVarInt(chestStep);
        buffer.writeVarInt(boughtChests);
    }

    private static TradePrices read(FriendlyByteBuf buffer) {
        int maxOffers = RaidConfig.VENDOR_STATIONS.size() * RaidConfig.MAX_TRADE_OFFERS;
        List<RaidConfig.Trade> offers = buffer.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, maxOffers), buf -> {
            var stack = new RaidConfig.Stack(buf.readEnum(RaidConfig.Kind.class), buf.readResourceLocation(),
                    buf.readVarInt());
            return new RaidConfig.Trade(stack, buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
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
        return new TradePrices(List.copyOf(offers), Map.copyOf(materials), Map.copyOf(attachmentPrices), Map.copyOf(gunPrices),
                buffer.readVarInt(), buffer.readVarInt());
    }
}
