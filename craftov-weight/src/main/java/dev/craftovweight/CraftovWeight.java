package dev.craftovweight;

import java.io.IOException;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@Mod(CraftovWeight.ID)
public final class CraftovWeight {
    public static final String ID = "craftov_weight";
    private WeightRules rules;

    public CraftovWeight(IEventBus modBus) {
        WeightContent.register(modBus);
        modBus.addListener(WeightRules::register);
        NeoForge.EVENT_BUS.addListener(this::start);
        NeoForge.EVENT_BUS.addListener(this::stop);
        NeoForge.EVENT_BUS.addListener(this::login);
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }

    private void start(ServerStartedEvent event) {
        try {
            rules = WeightRules.load(event.getServer());
        } catch (IOException | RuntimeException failure) {
            throw new IllegalStateException("Could not load Craftov Weight rules: " + failure.getMessage(), failure);
        }
    }

    private void stop(ServerStoppedEvent event) {
        rules = null;
    }

    private void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (rules != null && event.getEntity() instanceof ServerPlayer player) rules.sendTo(player);
    }

    private void tick(PlayerTickEvent.Pre event) {
        if (rules != null && event.getEntity() instanceof ServerPlayer player) WeightMovement.update(player, rules);
    }
}
