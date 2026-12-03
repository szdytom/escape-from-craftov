package dev.tradeui;

import java.util.function.Predicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(TradeUi.ID)
public final class TradeUi {
    public static final String ID = "trade_ui";
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    static final DeferredHolder<MenuType<?>, MenuType<TradeMenu>> MENU = MENUS.register("shop",
            () -> new MenuType<>(TradeMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public TradeUi(IEventBus bus) {
        MENUS.register(bus);
        bus.addListener(TradeWire::register);
    }

    /**
     * Open a shop on the server thread. Access is checked on open, while the menu is active, and on every order.
     * The predicate should check requirements such as proximity to an entrance and access to the shop.
     */
    public static boolean open(ServerPlayer player, TradeShop shop, Predicate<ServerPlayer> access) {
        if (player.isSpectator() || !player.isAlive() || !access.test(player)) return false;
        var opened = player.openMenu(new SimpleMenuProvider(
                (id, inventory, viewer) -> new TradeMenu(id, player, shop, access), shop.title()));
        if (opened.isEmpty() || !(player.containerMenu instanceof TradeMenu menu)) return false;
        menu.opened();
        return true;
    }

    /** Check whether the player is currently viewing a Trade UI shop on either logical side. */
    public static boolean isOpen(Player player) {
        return player.containerMenu instanceof TradeMenu;
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
