package dev.craftov;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import static dev.craftov.ArenaSurface.set;

record CinderBridge(RaidLayout.Crossing crossing) {
    private static final int GATE_INSET = 16;
    private static final int GALLERY_INSET = 8;
    private static final int PIER_SPACING = 18;

    private static final BlockState STONE = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
    private static final BlockState MOULDING = Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState BRICKS = Blocks.NETHER_BRICKS.defaultBlockState();
    private static final BlockState RED_BRICKS = Blocks.RED_NETHER_BRICKS.defaultBlockState();
    private static final BlockState CRACKED = Blocks.CRACKED_NETHER_BRICKS.defaultBlockState();
    private static final BlockState LIGHT = Blocks.SHROOMLIGHT.defaultBlockState();
    private static final BlockState LANTERN = Blocks.SOUL_LANTERN.defaultBlockState();
    private static final BlockState HANGING_LANTERN = LANTERN.setValue(LanternBlock.HANGING, true);

    static List<CinderBridge> in(RaidLayout.Layout layout) {
        return layout.crossings().stream().filter(c -> c.kind() == RaidLayout.RoadKind.FORTRESS_BRIDGE)
                .map(CinderBridge::new).toList();
    }

    RaidLayout.Rect bounds() {
        int width = crossing.kind().radius;
        return new RaidLayout.Rect(crossing.west().x(), crossing.west().z() - width,
                crossing.east().x() + 1, crossing.east().z() + width + 1);
    }

    RaidLayout.Point cache() {
        int x = (crossing.west().x() + crossing.east().x()) / 2;
        return new RaidLayout.Point(x, crossing.west().z() + 5);
    }

    List<RaidLayout.Point> posts() {
        return List.of(crossing.west().step(RaidLayout.Facing.EAST, GATE_INSET + 5),
                crossing.east().step(RaidLayout.Facing.WEST, GATE_INSET + 5));
    }

    void paint(LevelChunk chunk, int x, int deck, int z, int ground) {
        int forward = x - crossing.west().x();
        int tail = crossing.east().x() - x;
        int side = z - crossing.west().z();
        int across = Math.abs(side);
        int inset = Math.min(forward, tail);
        int pier = Math.floorMod(forward - GATE_INSET, PIER_SPACING);
        int pierDistance = Math.min(pier, PIER_SPACING - pier);
        int footing = Math.abs(inset - GATE_INSET) <= 2 ? 3 : 2;
        if (inset >= GALLERY_INSET && pierDistance <= footing && across <= 5) {
            for (int y = ground + 1; y < deck; y++) {
                set(chunk, x, y, z, across >= 4 && (y + forward) % 5 == 0 ? MOULDING : STONE);
            }
        } else {
            int depth = Math.max(1, 6 - pierDistance);
            for (int y = Math.max(deck - depth, ground + 1); y < deck; y++) set(chunk, x, y, z, STONE);
        }
        BlockState paving = across == 2 || across >= 6 ? RED_BRICKS
                : (x + z * 3) % 11 == 0 ? CRACKED : BRICKS;
        set(chunk, x, deck, z, paving);
        if (across == 7 && inset >= 1) {
            set(chunk, x, deck + 1, z, STONE);
            if (forward % 3 != 1) set(chunk, x, deck + 2, z, RED_BRICKS);
        }
        if (inset < GALLERY_INSET) return;

        int gate = Math.abs(inset - GATE_INSET);
        boolean ladder = gate == 0 && across == 5;
        boolean rib = Math.floorMod(forward - GATE_INSET - 3, 8) == 0;
        if (across >= 3 && !ladder) {
            set(chunk, x, deck + 5, z, rib ? RED_BRICKS : BRICKS);
            if (across == 7 && forward % 3 == 0) set(chunk, x, deck + 6, z, MOULDING);
        }
        if (rib && (across == 2 || across == 7)) {
            for (int dy = 1; dy <= 5; dy++) set(chunk, x, deck + dy, z, dy == 1 || dy == 4 ? MOULDING : STONE);
        }
        if (rib && across == 4) {
            set(chunk, x, deck + 4, z, HANGING_LANTERN);
        }
        if (gate <= 2) gate(chunk, x, deck, z, side, across, gate, ladder);
    }

    private static void gate(LevelChunk chunk, int x, int deck, int z, int side, int across, int gate, boolean ladder) {
        if (across <= 2) {
            // A stepped arch clears the center lane and frames both gallery entrances.
            int soffit = across == 2 ? 3 : across == 1 ? 4 : 5;
            for (int dy = soffit; dy <= 6; dy++) set(chunk, x, deck + dy, z, dy == 6 ? RED_BRICKS : BRICKS);
            if (gate == 0 && across == 0) set(chunk, x, deck + 7, z, LIGHT);
            return;
        }

        boolean backing = gate == 0 && across == 6;
        if (backing || across == 7 || across == 6 && gate == 2) {
            for (int dy = 1; dy <= 10; dy++) set(chunk, x, deck + dy, z, dy == 6 || dy == 9 ? MOULDING : STONE);
        } else if (gate == 2 || across == 3) {
            for (int dy = 6; dy <= 9; dy++) {
                if (dy != 7 || gate != 0) set(chunk, x, deck + dy, z, BRICKS);
            }
        }
        if (!ladder) set(chunk, x, deck + 10, z, RED_BRICKS);
        if (across == 3 || across == 7 || gate == 2) {
            set(chunk, x, deck + 11, z, BRICKS);
            if ((across + gate) % 2 == 1) set(chunk, x, deck + 12, z, RED_BRICKS);
        }
        if (gate == 1 && across == 4) set(chunk, x, deck + 11, z, LANTERN);
        if (ladder) {
            var rungs = Blocks.LADDER.defaultBlockState()
                    .setValue(LadderBlock.FACING, side > 0 ? Direction.NORTH : Direction.SOUTH);
            for (int dy = 1; dy <= 10; dy++) set(chunk, x, deck + dy, z, rungs);
        }
    }
}
