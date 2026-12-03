package dev.tradeui;

import dev.tradeui.TradeShop.Account;
import dev.tradeui.TradeShop.Offer;
import dev.tradeui.TradeShop.Result;
import dev.tradeui.TradeShop.Sale;
import dev.tradeui.TradeShop.View;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

final class TradeWire {
    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Update.TYPE, Update.CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof TradeMenu menu && menu.containerId == payload.menuId()) {
                menu.receive(payload);
            }
        });
        registrar.playToServer(Buy.TYPE, Buy.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player
                    && player.containerMenu instanceof TradeMenu menu && menu.containerId == payload.menuId()) {
                menu.buy(payload);
            }
        });
        registrar.playToServer(Sell.TYPE, Sell.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player
                    && player.containerMenu instanceof TradeMenu menu && menu.containerId == payload.menuId()) {
                menu.sell(payload);
            }
        });
    }

    record Buy(int menuId, UUID session, int revision, ResourceLocation offer, int bundles)
            implements CustomPacketPayload {
        static final Type<Buy> TYPE = new Type<>(TradeUi.id("buy"));
        static final StreamCodec<RegistryFriendlyByteBuf, Buy> CODEC = StreamCodec.ofMember(Buy::write, Buy::read);

        private void write(RegistryFriendlyByteBuf buf) {
            writeHeader(buf, menuId, session, revision);
            buf.writeResourceLocation(offer);
            buf.writeVarInt(bundles);
        }

        private static Buy read(RegistryFriendlyByteBuf buf) {
            return new Buy(buf.readVarInt(), buf.readUUID(), buf.readVarInt(), buf.readResourceLocation(), buf.readVarInt());
        }

        @Override public Type<Buy> type() { return TYPE; }
    }

    record Sell(int menuId, UUID session, int revision, Map<Integer, Integer> quantities)
            implements CustomPacketPayload {
        static final Type<Sell> TYPE = new Type<>(TradeUi.id("sell"));
        static final StreamCodec<RegistryFriendlyByteBuf, Sell> CODEC = StreamCodec.ofMember(Sell::write, Sell::read);

        private void write(RegistryFriendlyByteBuf buf) {
            writeHeader(buf, menuId, session, revision);
            buf.writeMap(quantities, FriendlyByteBuf::writeVarInt, FriendlyByteBuf::writeVarInt);
        }

        private static Sell read(RegistryFriendlyByteBuf buf) {
            return new Sell(buf.readVarInt(), buf.readUUID(), buf.readVarInt(),
                    buf.readMap(FriendlyByteBuf.limitValue(HashMap::new, TradeShop.INVENTORY_SIZE),
                            FriendlyByteBuf::readVarInt, FriendlyByteBuf::readVarInt));
        }

        @Override public Type<Sell> type() { return TYPE; }
    }

    record Update(int menuId, UUID session, int revision, View view, Result result)
            implements CustomPacketPayload {
        static final Type<Update> TYPE = new Type<>(TradeUi.id("view"));
        static final StreamCodec<RegistryFriendlyByteBuf, Update> CODEC = StreamCodec.ofMember(Update::write, Update::read);

        private void write(RegistryFriendlyByteBuf buf) {
            writeHeader(buf, menuId, session, revision);
            buf.writeCollection(view.accounts(), (ignored, account) -> {
                buf.writeResourceLocation(account.id());
                ComponentSerialization.STREAM_CODEC.encode(buf, account.name());
                buf.writeVarLong(account.balance());
            });
            buf.writeCollection(view.offers(), (ignored, offer) -> writeOffer(buf, offer));
            buf.writeNullable(view.saleAccount(), FriendlyByteBuf::writeResourceLocation);
            buf.writeCollection(view.sales(), (ignored, sale) -> {
                buf.writeVarInt(sale.slot());
                ItemStack.STREAM_CODEC.encode(buf, sale.stack());
                buf.writeVarLong(sale.pricePerItem());
            });
            buf.writeNullable(result, (ignored, value) -> {
                buf.writeBoolean(value.success());
                ComponentSerialization.STREAM_CODEC.encode(buf, value.message());
            });
        }

        private static Update read(RegistryFriendlyByteBuf buf) {
            int menuId = buf.readVarInt();
            UUID session = buf.readUUID();
            int revision = buf.readVarInt();
            var accounts = buf.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, TradeShop.MAX_ACCOUNTS),
                    ignored -> new Account(buf.readResourceLocation(), ComponentSerialization.STREAM_CODEC.decode(buf),
                            buf.readVarLong()));
            var offers = buf.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, TradeShop.MAX_OFFERS),
                    ignored -> readOffer(buf));
            var saleAccount = buf.readNullable(FriendlyByteBuf::readResourceLocation);
            var sales = buf.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, TradeShop.INVENTORY_SIZE),
                    ignored -> new Sale(buf.readVarInt(), ItemStack.STREAM_CODEC.decode(buf), buf.readVarLong()));
            var result = buf.readNullable(ignored -> new Result(buf.readBoolean(), ComponentSerialization.STREAM_CODEC.decode(buf)));
            return new Update(menuId, session, revision, new View(accounts, offers, saleAccount, sales), result);
        }

        @Override public Type<Update> type() { return TYPE; }
    }

    private static void writeHeader(FriendlyByteBuf buf, int menuId, UUID session, int revision) {
        buf.writeVarInt(menuId);
        buf.writeUUID(session);
        buf.writeVarInt(revision);
    }

    private static void writeOffer(RegistryFriendlyByteBuf buf, Offer offer) {
        buf.writeResourceLocation(offer.id());
        ComponentSerialization.STREAM_CODEC.encode(buf, offer.category());
        ItemStack.STREAM_CODEC.encode(buf, offer.icon());
        ComponentSerialization.STREAM_CODEC.encode(buf, offer.name());
        ComponentSerialization.STREAM_CODEC.encode(buf, offer.details());
        buf.writeResourceLocation(offer.account());
        buf.writeVarLong(offer.price());
        buf.writeVarInt(offer.itemsPerBundle());
        buf.writeVarInt(offer.maxBundles());
    }

    private static Offer readOffer(RegistryFriendlyByteBuf buf) {
        return new Offer(buf.readResourceLocation(), ComponentSerialization.STREAM_CODEC.decode(buf),
                ItemStack.STREAM_CODEC.decode(buf), ComponentSerialization.STREAM_CODEC.decode(buf),
                ComponentSerialization.STREAM_CODEC.decode(buf), buf.readResourceLocation(),
                buf.readVarLong(), buf.readVarInt(), buf.readVarInt());
    }
}
