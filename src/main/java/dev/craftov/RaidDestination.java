package dev.craftov;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

enum RaidDestination {
    YARD("yard"), CINDER("cinder"), SNOW("snow");

    final ResourceKey<Level> dimension;
    final String translation;
    final int edge;

    RaidDestination(String id) {
        dimension = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(Craftov.ID, id));
        translation = "map.craftov." + id;
        edge = id.equals("snow") ? SnowLayout.EDGE : RaidLayout.EDGE;
    }

    Component title() {
        return Component.translatable(translation);
    }

    static boolean isArena(ResourceKey<Level> dimension) {
        for (var destination : values()) if (destination.dimension.equals(dimension)) return true;
        return false;
    }
}
