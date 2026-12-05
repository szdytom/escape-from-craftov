package dev.craftovweight;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
    private static final List<Function<Player, ? extends Iterable<ItemStack>>> EQUIPMENT_SOURCES = new ArrayList<>();
    private static final List<Predicate<ServerPlayer>> MOVEMENT_EXEMPTIONS = new ArrayList<>();
    private static final List<Predicate<ServerPlayer>> HUNGER_EXEMPTIONS = new ArrayList<>();
    private static WeightRules rules;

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

    public static void addEquipmentSource(Function<Player, ? extends Iterable<ItemStack>> source) {
        EQUIPMENT_SOURCES.add(source);
    }

    static Iterable<Function<Player, ? extends Iterable<ItemStack>>> equipmentSources() {
        return EQUIPMENT_SOURCES;
    }

    public static void addMovementExemption(Predicate<ServerPlayer> exemption) {
        MOVEMENT_EXEMPTIONS.add(exemption);
    }

    public static void addHungerExemption(Predicate<ServerPlayer> exemption) {
        HUNGER_EXEMPTIONS.add(exemption);
    }

    static boolean isHungerExempt(ServerPlayer player) {
        for (var exemption : HUNGER_EXEMPTIONS) {
            if (exemption.test(player)) return true;
        }
        return false;
    }

    /** Returns the total weight of this stack using the active server's rules. Call on the server thread. */
    public static OptionalLong stackWeightGrams(ItemStack stack) {
        return rules == null ? OptionalLong.empty() : OptionalLong.of(rules.stackGrams(stack));
    }

    static boolean isMovementExempt(ServerPlayer player) {
        for (var exemption : MOVEMENT_EXEMPTIONS) {
            if (exemption.test(player)) return true;
        }
        return false;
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
