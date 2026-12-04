package dev.craftovrarity;

import io.netty.buffer.ByteBuf;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.util.thread.EffectiveSide;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(RarityOverrider.ID)
public final class RarityOverrider {
    public static final String ID = "craftov_rarity_overrider";
    private static final Map<ResourceLocation, Function<ItemStack, ResourceLocation>> SELECTORS = new ConcurrentHashMap<>();
    private static final Map<ResourceManager, RarityRules> PREPARED = Collections.synchronizedMap(new WeakHashMap<>());
    private static volatile RarityRules serverRules = RarityRules.EMPTY;
    private static volatile RarityRules clientRules = RarityRules.EMPTY;

    public RarityOverrider(IEventBus modBus) {
        modBus.addListener(RarityOverrider::registerPayload);
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(RarityOverrider::addReloadListener);
        bus.addListener((ServerAboutToStartEvent event) -> activate(event.getServer().getResourceManager()));
        bus.addListener(RarityOverrider::sync);
        bus.addListener((ServerStoppedEvent event) -> serverRules = RarityRules.EMPTY);
    }

    /** Registers a variant ID lookup. Return null when the selector does not apply to the stack. */
    public static void registerSelector(ResourceLocation id, Function<ItemStack, ResourceLocation> selector) {
        if (SELECTORS.putIfAbsent(id, selector) != null) throw new IllegalArgumentException("Duplicate rarity selector " + id);
    }

    public static Rarity resolve(ItemStack stack, Rarity base) {
        var rules = FMLEnvironment.dist.isDedicatedServer() || EffectiveSide.get().isServer() ? serverRules : clientRules;
        return rules.resolve(stack, base, SELECTORS);
    }

    private static void addReloadListener(AddReloadListenerEvent event) {
        event.addListener(new SimplePreparableReloadListener<RarityRules>() {
            @Override
            protected RarityRules prepare(ResourceManager manager, ProfilerFiller profiler) {
                return RarityRules.load(manager);
            }

            @Override
            protected void apply(RarityRules rules, ResourceManager manager, ProfilerFiller profiler) {
                PREPARED.put(manager, rules);
            }
        });
    }

    private static void activate(ResourceManager manager) {
        // Publish only after Minecraft has accepted the entire reload and selected this manager.
        serverRules = PREPARED.getOrDefault(manager, RarityRules.EMPTY);
    }

    private static void sync(OnDatapackSyncEvent event) {
        activate(event.getPlayerList().getServer().getResourceManager());
        var payload = new SyncRules(serverRules);
        event.getRelevantPlayers().forEach(player -> PacketDistributor.sendToPlayer(player, payload));
    }

    private static void registerPayload(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(SyncRules.TYPE, SyncRules.STREAM_CODEC,
                (payload, context) -> clientRules = payload.rules);
    }

    static void clearClientRules() {
        clientRules = RarityRules.EMPTY;
    }

    private record SyncRules(RarityRules rules) implements CustomPacketPayload {
        private static final Type<SyncRules> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ID, "rules"));
        private static final StreamCodec<ByteBuf, SyncRules> STREAM_CODEC = ByteBufCodecs.fromCodec(RarityRules.SYNC_CODEC)
                .map(SyncRules::new, SyncRules::rules);

        @Override
        public Type<SyncRules> type() { return TYPE; }
    }
}
