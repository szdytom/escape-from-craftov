package dev.craftov;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class EnemySupport {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Craftov.ID);
    static final DeferredHolder<EntityType<?>, EntityType<YardGunner>> GUNNER = ENTITIES.register("raider",
            () -> EntityType.Builder.of(YardGunner::new, MobCategory.MONSTER).sized(0.6F, 1.95F)
                    .clientTrackingRange(8).build("craftov:raider"));

    static void register(IEventBus bus) {
        ENTITIES.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) -> event.put(GUNNER.get(),
                PathfinderMob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.27)
                        .add(Attributes.FOLLOW_RANGE, 29).build()));
    }

    static YardGunner create(ServerLevel level) {
        var gunner = GUNNER.get().create(level);
        if (gunner == null) throw new IllegalStateException("Could not create a yard gunner");
        gunner.setPersistenceRequired();
        return gunner;
    }
}
