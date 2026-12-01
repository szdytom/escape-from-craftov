package dev.craftov;

import com.mojang.logging.LogUtils;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.api.event.common.GunShootEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(Craftov.ID)
public final class Craftov {
    public static final String ID = "craftov";
    static final Logger LOG = LogUtils.getLogger();
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ID);
    static final DeferredHolder<Item, Item> CINDER_KEY = ITEMS.register("cinder_key",
            () -> new Item(new Item.Properties().stacksTo(1).fireResistant()));
    static final DeferredHolder<Item, Item> WARDEN_KEY = ITEMS.register("warden_key",
            () -> new Item(new Item.Properties().stacksTo(1).fireResistant()));

    public Craftov(IEventBus modBus) {
        ITEMS.register(modBus);
        EnemySupport.register(modBus);
        modBus.addListener(RaidMap::register);
        modBus.addListener(TradePrices::register);
        var game = new RaidServer();
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(game::start);
        bus.addListener(game::stop);
        bus.addListener((ServerTickEvent.Post event) -> game.tick());
        bus.addListener(game::login);
        bus.addListener(game::logout);
        bus.addListener(game::interact);
        bus.addListener(game::breakBlock);
        bus.addListener(game::placeBlock);
        bus.addListener(game::damage);
        bus.addListener(game::enemyHit);
        bus.addListener(game::death);
        bus.addListener(game::enemyDrops);
        bus.addListener(game::crossbowAmmo);
        bus.addListener(game::crossbowShot);
        bus.addListener(game::startExplosion);
        bus.addListener(game::detonate);
        bus.addListener(game::entityJoin);
        bus.addListener((GunShootEvent event) -> game.gunShot(event));
        bus.addListener((GunFireEvent event) -> game.gunFired(event));
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
