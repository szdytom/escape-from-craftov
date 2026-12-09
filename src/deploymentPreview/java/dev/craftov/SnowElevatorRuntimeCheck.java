package dev.craftov;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NoteBlock;

import static dev.craftov.SnowLaboratory.BASEMENT;
import static dev.craftov.SnowLaboratory.UPPER;

final class SnowElevatorRuntimeCheck {
    private static final int[] FLOORS = {BASEMENT, 0, UPPER};
    private static final int[] EXPECTED = {0, 0, UPPER, 0, BASEMENT, 0};
    private final ServerLevel level;
    private final BlockPos origin;
    private final List<ChunkPos> forced = new ArrayList<>();
    private long nextTick;
    private int step;

    SnowElevatorRuntimeCheck(ServerLevel level, SnowLayout layout) {
        this.level = level;
        var room = layout.laboratory.room(SnowLaboratory.Use.ELEVATOR).bounds();
        origin = layout.labBlock(room.maxX() - 1, 0, room.minZ());
        for (int x = SectionPos.blockToSectionCoord(origin.getX() - 8); x <= SectionPos.blockToSectionCoord(origin.getX()); x++) {
            for (int z = SectionPos.blockToSectionCoord(origin.getZ()); z <= SectionPos.blockToSectionCoord(origin.getZ() + 8); z++) {
                if (level.setChunkForced(x, z, true)) forced.add(new ChunkPos(x, z));
            }
        }
        nextTick = level.getGameTime() + 60;
    }

    boolean tick() {
        if (level.getGameTime() < nextTick) return false;
        for (int floor : FLOORS) {
            var center = origin.offset(-6, floor, 4);
            var expected = floor == EXPECTED[step] ? Blocks.SMOOTH_QUARTZ_SLAB : Blocks.AIR;
            if (!level.getBlockState(center).is(expected)) {
                throw new IllegalStateException("Elevator step " + step + " expected " + expected + " at " + center
                        + " but found " + level.getBlockState(center));
            }
        }
        switch (step++) {
            case 0 -> {
                press(BASEMENT, true);
                press(UPPER, false);
            }
            case 1 -> press(0, true);
            case 2 -> press(UPPER, false);
            case 3 -> press(0, false);
            case 4 -> press(BASEMENT, true);
            default -> {
                for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false);
                Craftov.LOG.info("Validated laboratory elevator at {}: parked on 1F, idle on empty stations, all four trips completed", origin);
                return true;
            }
        }
        nextTick = level.getGameTime() + 160;
        return false;
    }

    private void press(int floor, boolean up) {
        var button = origin.offset(-3, floor + 1, up ? 2 : 6);
        var state = level.getBlockState(button);
        if (!state.is(Blocks.NOTE_BLOCK)) throw new IllegalStateException("Missing elevator button at " + button);
        level.setBlock(button, state.cycle(NoteBlock.NOTE), Block.UPDATE_ALL);
    }
}
