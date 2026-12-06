package dev.craftov;

import java.util.Arrays;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.maps.MapId;

/** Six adjacent topographic sheets on the forestry office's survey board. */
final class SnowSurveyMaps extends SavedData {
    private final int[] ids = new int[6];

    private SnowSurveyMaps() {
        Arrays.fill(ids, -1);
    }

    private SnowSurveyMaps(CompoundTag tag, HolderLookup.Provider registries) {
        this();
        int[] stored = tag.getIntArray("sheets");
        System.arraycopy(stored, 0, ids, 0, Math.min(ids.length, stored.length));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putIntArray("sheets", ids);
        return tag;
    }

    static SnowSurveyMaps get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(SnowSurveyMaps::new, SnowSurveyMaps::new),
                "craftov_frostfield_survey");
    }

    ItemStack sheet(ServerLevel level, SnowLayout layout, int column, int row) {
        int index = row * 3 + column;
        int startX = 192 + column * 256;
        int startZ = 192 + row * 256;
        var stack = new ItemStack(Items.FILLED_MAP);
        if (ids[index] >= 0) stack.set(DataComponents.MAP_ID, new MapId(ids[index]));
        var data = MapItem.getSavedData(stack, level);
        if (data == null) {
            stack = MapItem.create(level, startX + 128, startZ + 128, (byte) 1, false, false);
            ids[index] = stack.get(DataComponents.MAP_ID).id();
            setDirty();
            data = MapItem.getSavedData(stack, level);
        }
        for (int z = 0; z < 128; z++) {
            int worldZ = startZ + z * 2;
            for (int x = 0; x < 128; x++) {
                int worldX = startX + x * 2;
                int height = layout.ground(worldX, worldZ);
                var color = MapColor.GRASS;
                if (layout.lake(worldX, worldZ)) color = MapColor.WATER;
                else if (layout.road(worldX, worldZ)) color = MapColor.SAND;
                else if (layout.pad(worldX, worldZ) || layout.wall(worldX, worldZ) != 0) color = MapColor.STONE;
                else if (height > SnowLayout.FLOOR + 9) color = MapColor.SNOW;
                else if (height < SnowLayout.FLOOR) color = MapColor.COLOR_GREEN;
                int rise = height - layout.ground(worldX, worldZ - 2);
                var shade = rise > 0 ? MapColor.Brightness.HIGH
                        : rise < 0 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
                data.updateColor(x, z, color.getPackedId(shade));
            }
        }
        return stack;
    }
}
