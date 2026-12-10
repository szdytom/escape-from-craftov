package dev.craftov;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.jetbrains.annotations.Nullable;

public final class JukeboxPlaylist {
    private static final TagKey<Block> PLAYLIST_CONTAINERS = TagKey.create(Registries.BLOCK,
            ResourceLocation.withDefaultNamespace("jukebox_containers"));
    private static final String LAST_SLOT = "craftov:playlist_position";

    private JukeboxPlaylist() {}

    @Nullable
    public static Container container(LevelAccessor level, BlockPos jukeboxPos) {
        var pos = jukeboxPos.above();
        var state = level.getBlockState(pos);
        if (!state.is(PLAYLIST_CONTAINERS)
                || (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE)) {
            return null;
        }
        return level.getBlockEntity(pos) instanceof Container container ? container : null;
    }

    public static void advance(ServerLevel level, JukeboxBlockEntity jukebox) {
        if (jukebox.getSongPlayer().isPlaying()) return;
        var container = container(level, jukebox.getBlockPos());
        if (container == null) return;

        var current = jukebox.getTheItem();
        var registries = level.registryAccess();
        if (!current.isEmpty() && JukeboxSong.fromStack(registries, current).isEmpty()) return;

        var data = jukebox.getPersistentData();
        int previous = data.contains(LAST_SLOT, Tag.TAG_INT) ? data.getInt(LAST_SLOT) : -1;
        int next = nextSlot(container, registries, previous);
        if (next >= 0) {
            var record = container.getItem(next);
            data.putInt(LAST_SLOT, next);
            container.setItem(next, current);
            jukebox.setTheItem(record);
        } else {
            if (data.contains(LAST_SLOT)) {
                data.remove(LAST_SLOT);
                jukebox.setChanged();
            }
            if (!current.isEmpty()) jukebox.setTheItem(current);
        }
    }

    static int nextSlot(Container container, HolderLookup.Provider registries, int previous) {
        int size = container.getContainerSize();
        int slot = Math.clamp((long) previous, -1, size);
        for (int checked = 0; checked < size; checked++) {
            slot = (slot + 1) % size;
            if (JukeboxSong.fromStack(registries, container.getItem(slot)).isPresent()) return slot;
        }
        return -1;
    }
}
