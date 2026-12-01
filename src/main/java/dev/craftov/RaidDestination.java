package dev.craftov;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

enum RaidDestination {
    YARD("yard"), CINDER("cinder");

    final ResourceKey<Level> dimension;
    final String translation;

    RaidDestination(String id) {
        dimension = ResourceKey.create(Registries.DIMENSION, Craftov.id(id));
        translation = "map.craftov." + id;
    }

    Component title() {
        return Component.translatable(translation);
    }

    static boolean isArena(ResourceKey<Level> dimension) {
        return dimension.equals(YARD.dimension) || dimension.equals(CINDER.dimension);
    }
}
