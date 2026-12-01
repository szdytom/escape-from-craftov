package dev.craftov;

import com.mojang.logging.LogUtils;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.api.event.common.GunShootEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(Craftov.ID)
public final class Craftov {
    public static final String ID = "craftov";
    static final Logger LOG = LogUtils.getLogger();
    static final ResourceKey<Level> ARENA = ResourceKey.create(Registries.DIMENSION, id("yard"));
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);

    static {
        ITEMS.registerSimpleItem("dressing", new Item.Properties().food(new FoodProperties.Builder()
                .nutrition(0).saturationModifier(0).alwaysEdible()
                .effect(new MobEffectInstance(MobEffects.HEAL, 1), 1).build()));
    }

    public Craftov(IEventBus modBus) {
        ITEMS.register(modBus);
        EnemySupport.register(modBus);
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
        bus.addListener(game::detonate);
        bus.addListener(game::entityJoin);
        bus.addListener((GunShootEvent event) -> game.gunShot(event));
        bus.addListener((GunFireEvent event) -> game.gunFired(event));
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
