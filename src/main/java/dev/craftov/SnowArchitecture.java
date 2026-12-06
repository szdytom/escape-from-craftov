package dev.craftov;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

import static dev.craftov.SnowLayout.FLOOR;

final class SnowArchitecture {
    static void laboratory(ServerLevel level, SnowLayout layout) {
        var location = layout.labPoint(448, 448);
        place(level, "envelope", new BlockPos(location.x(), FLOOR, location.z()), new StructurePlaceSettings());
        place(level, "basement", new BlockPos(location.x(), FLOOR - 8, location.z()), new StructurePlaceSettings());
        // The lower windows look across a terraced snow garden. Limit the
        // excavation where occupied roads, perimeter walls or other lots begin.
        for (int x = 471; x <= 524; x++) {
            for (int z = 430; z <= 452; z++) {
                var point = layout.labPoint(x, z);
                if (layout.road(point.x(), point.z()) || layout.wall(point.x(), point.z()) != 0
                        || layout.pad(point.x(), point.z()) && !layout.labBounds.contains(point.x(), point.z())) continue;
                int rise = Math.max(0, (440 - z) / 2);
                rise = Math.max(rise, Math.max(474 - x, x - 521));
                int bottom = FLOOR - 6 + Math.min(6, rise);
                var pos = new BlockPos(point.x(), bottom, point.z());
                level.setBlock(pos, Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
                var surface = z < 447 ? Blocks.SNOW_BLOCK : Blocks.POLISHED_ANDESITE;
                level.setBlock(pos.above(), surface.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int y = bottom + 2; y <= FLOOR + 1; y++) {
                    level.setBlock(pos.atY(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                if ((x == 472 || x == 523) && z >= 440 || z == 431) {
                    level.setBlock(pos.above(2), Blocks.IRON_BARS.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        for (var link : layout.links) {
            int center = link.first().x();
            int minZ = Math.min(link.first().z(), link.second().z());
            int maxZ = Math.max(link.first().z(), link.second().z());
            for (int z = minZ; z <= maxZ; z++) {
                for (int x = center - 2; x <= center + 2; x++) {
                    var tile = new BlockPos(x, link.floor(), z);
                    var surface = level.getBlockState(tile);
                    // Dress the existing deck. A landing may share this footprint
                    // with an open stairwell, a tread, or a recessed light.
                    if (surface.is(Blocks.SMOOTH_STONE) || surface.is(Blocks.POLISHED_DEEPSLATE)) {
                        level.setBlock(tile, Blocks.POLISHED_ANDESITE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    static void place(ServerLevel level, String name, BlockPos anchor, StructurePlaceSettings settings) {
        ArenaWorld.place(level, Craftov.id("snow/facility/" + name), anchor, settings.setIgnoreEntities(true),
                RandomSource.create(anchor.asLong()));
    }
}
