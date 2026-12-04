package dev.craftov;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import static dev.craftov.SnowLayout.FLOOR;
import static dev.craftov.SnowLayout.INNER;
import static dev.craftov.SnowLayout.OUTER;

final class SnowArchitecture {
    private static final StructureProcessor HALL_DETAILS = new StructureProcessor() {
        @Override
        public StructureTemplate.StructureBlockInfo process(LevelReader world, BlockPos origin, BlockPos reference,
                StructureTemplate.StructureBlockInfo local, StructureTemplate.StructureBlockInfo placed,
                StructurePlaceSettings placement, StructureTemplate template) {
            int height = local.pos().getY();
            if (height == 8 && origin.getY() <= FLOOR) return null;

            boolean eastWest = placement.getRotation() == Rotation.NONE;
            int along = eastWest ? placed.pos().getX() : placed.pos().getZ();
            boolean wall = local.pos().getZ() == 0 || local.pos().getZ() == template.getSize().getZ() - 1;
            if (!wall && height == 0 && along % 6 == 0) {
                return new StructureTemplate.StructureBlockInfo(placed.pos(), Blocks.SEA_LANTERN.defaultBlockState(), null);
            }
            if (!wall && height == 6 && along % 8 != 0) return null;
            if (wall && height >= 1 && height <= 6 && along % 13 == 0) {
                return new StructureTemplate.StructureBlockInfo(placed.pos(),
                        Blocks.POLISHED_DEEPSLATE.defaultBlockState(), null);
            }
            return placed;
        }

        @Override
        protected StructureProcessorType<?> getType() { return StructureProcessorType.NOP; }
    };

    private static final StructureProcessor ROOF_CLEARANCE = new StructureProcessor() {
        @Override
        public StructureTemplate.StructureBlockInfo process(LevelReader world, BlockPos origin, BlockPos reference,
                StructureTemplate.StructureBlockInfo local, StructureTemplate.StructureBlockInfo placed,
                StructurePlaceSettings placement, StructureTemplate template) {
            // A corridor may already occupy either of the two roof layers at this column.
            var base = placed.pos().below(local.pos().getY());
            return world.isEmptyBlock(base) && world.isEmptyBlock(base.above()) ? placed : null;
        }

        @Override
        protected StructureProcessorType<?> getType() { return StructureProcessorType.NOP; }
    };

    static void walls(ServerLevel level) {
        place(level, "outer_wall", new BlockPos(OUTER.minX() - 2, FLOOR, OUTER.minZ() - 2),
                new StructurePlaceSettings());
        place(level, "inner_wall", new BlockPos(INNER.minX() - 2, FLOOR, INNER.minZ() - 2),
                new StructurePlaceSettings());
    }

    static void mainHalls(ServerLevel level, SnowLayout layout) {
        hall(level, "main_hall", 420, 495, 579, 505, FLOOR, true);
        hall(level, "main_hall", 429, 495, 570, 505, FLOOR + 8, true);
        for (var link : layout.links) {
            int x = link.first().x();
            int minZ = Math.min(link.first().z(), link.second().z());
            int maxZ = Math.max(link.first().z(), link.second().z());
            hall(level, "room_connector", x - 3, minZ, x + 3, maxZ, link.floor(), false);
            int spine = link.first().z() < 500 ? 495 : 505;
            place(level, "hall_doorway", new BlockPos(x - 2, link.floor() + 1, spine), new StructurePlaceSettings());
        }
        place(level, "lab_stairs", new BlockPos(426, FLOOR - 1, 502), new StructurePlaceSettings());
        place(level, "lab_stairs", new BlockPos(573, FLOOR - 1, 502),
                new StructurePlaceSettings().setMirror(Mirror.FRONT_BACK));
    }

    static void completeRooms(ServerLevel level, SnowLayout layout) {
        for (var link : layout.sideLinks) {
            int low = link.first().x();
            int high = link.second().x();
            int z = link.first().z();
            hall(level, "side_passage", low, z - 2, high, z + 2, link.floor(), true);
        }
        for (var module : layout.rooms) {
            place(level, "room_roof", SnowArena.world(module, 0, 8, 0), new StructurePlaceSettings()
                    .setRotation(ArenaWorld.rotation(module.front())).addProcessor(ROOF_CLEARANCE));
        }
    }

    private static void hall(ServerLevel level, String name, int minX, int minZ, int maxX, int maxZ, int floor,
                             boolean eastWest) {
        var anchor = new BlockPos(eastWest ? minX : maxX, floor, minZ);
        var bounds = new BoundingBox(minX, floor, minZ, maxX, floor + 8, maxZ);
        place(level, name, anchor, new StructurePlaceSettings()
                .setRotation(eastWest ? Rotation.NONE : Rotation.CLOCKWISE_90)
                .setBoundingBox(bounds).addProcessor(HALL_DETAILS));
    }

    static void place(ServerLevel level, String name, BlockPos anchor, StructurePlaceSettings settings) {
        ArenaWorld.place(level, Craftov.id("snow/facility/" + name), anchor, settings.setIgnoreEntities(true),
                RandomSource.create(anchor.asLong()));
    }
}
