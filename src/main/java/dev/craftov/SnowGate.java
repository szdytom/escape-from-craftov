package dev.craftov;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

import static dev.craftov.SnowLayout.FLOOR;

final class SnowGate {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private final int x;
    private final int z;
    private int slide;
    private int target;
    private int direction;
    private int tick;
    private BlockPos piston;
    private BlockPos power;
    private BlockState backing;
    private boolean powered;

    SnowGate(int x, int z) {
        this.x = x;
        this.z = z;
    }

    void build(ServerLevel level) {
        SnowArchitecture.place(level, "sliding_gate", new BlockPos(x - 3, FLOOR - 1, z - 3),
                new StructurePlaceSettings());
    }

    void tick(ServerLevel level) {
        if (piston == null) {
            var latch = latch();
            if (!level.isLoaded(latch)) return;
            var bulb = level.getBlockState(latch);
            if (!bulb.is(Blocks.COPPER_BULB)) return;
            int nextTarget = bulb.getValue(CopperBulbBlock.LIT) ? 3 : 0;
            if (nextTarget != target) {
                target = nextTarget;
                for (int side : new int[]{-1, 1}) {
                    set(level, button(side).above(3), Blocks.COPPER_BULB.defaultBlockState()
                            .setValue(CopperBulbBlock.LIT, target != 0));
                }
            }
            if (slide == target) return;
            if (target == 0 && !level.getEntities(null,
                    new net.minecraft.world.phys.AABB(x, FLOOR + 1, z - 1, x + 1, FLOOR + 4, z + 5)).isEmpty()) return;
            direction = Integer.signum(target - slide);
            piston = new BlockPos(x, FLOOR + 2, z + slide - 2 * direction);
            power = piston.east();
            backing = level.getBlockState(power);
            Direction facing = direction > 0 ? Direction.SOUTH : Direction.NORTH;
            level.setBlock(piston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, facing),
                    Block.UPDATE_ALL);
            level.setBlock(power, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            powered = true;
            tick = 5;
            return;
        }
        if (--tick > 0) return;
        if (powered) {
            level.setBlock(power, backing, Block.UPDATE_ALL);
            powered = false;
            tick = 5;
            return;
        }
        set(level, piston, AIR);
        piston = null;
        int next = slide + direction;
        if (level.getBlockState(new BlockPos(x, FLOOR + 2, z + next)).is(Blocks.SLIME_BLOCK)) {
            slide = next;
        } else {
            Craftov.LOG.warn("Snow gate at {},{} could not move from {} to {}", x, z, slide, next);
            target = slide;
        }
    }

    private BlockPos latch() {
        return new BlockPos(x, FLOOR - 1, z - 3);
    }

    private BlockPos button(int side) {
        return new BlockPos(x + side * 3, FLOOR + 1, z - 3);
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }
}
