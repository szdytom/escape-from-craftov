package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BlastFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import static dev.craftov.ArenaSurface.set;

record CinderBridge(RaidLayout.Crossing crossing, List<Partition> partitions) {
    private static final int GATE_INSET = 16;
    private static final int GALLERY_INSET = 8;
    private static final int RIB_SPACING = 8;
    private static final int ROOM_SPACING = 2 * RIB_SPACING;
    private static final int HANGING_INSET = GATE_INSET + 3;
    private static final int STANDING_INSET = 39;
    private static final int ROOF = 5;
    private static final int PIER_SPACING = 18;

    private static final BlockState STONE = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
    private static final BlockState MOULDING = Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState BRICKS = Blocks.NETHER_BRICKS.defaultBlockState();
    private static final BlockState RED_BRICKS = Blocks.RED_NETHER_BRICKS.defaultBlockState();
    private static final BlockState CRACKED = Blocks.CRACKED_NETHER_BRICKS.defaultBlockState();
    private static final BlockState LIGHT = Blocks.SHROOMLIGHT.defaultBlockState();
    private static final BlockState LANTERN = Blocks.SOUL_LANTERN.defaultBlockState();
    private static final BlockState HANGING_LANTERN = LANTERN.setValue(LanternBlock.HANGING, true);
    private static final BlockState GLASS = Blocks.GLASS.defaultBlockState();

    record Partition(int x, int opening) {}
    record Room(int west, int east) {}
    record Mount(BlockPos pos, Direction support, Direction facing) {}
    record FireLane(RaidLayout.Rect bounds, Direction facing, int deckY) {
        CompoundTag save() {
            var tag = new CompoundTag();
            tag.putIntArray("Bounds", new int[] {bounds.minX(), bounds.minZ(), bounds.maxX(), bounds.maxZ()});
            tag.putInt("Direction", facing.getStepX());
            tag.putInt("DeckY", deckY);
            return tag;
        }

        static boolean contains(CompoundTag lane, double mountX, double x, double y, double z) {
            int[] bounds = lane.getIntArray("Bounds");
            return bounds.length == 4 && (x - mountX) * lane.getInt("Direction") > 0
                    && x >= bounds[0] && x < bounds[2] && z >= bounds[1] && z < bounds[3]
                    && y >= lane.getInt("DeckY");
        }
    }
    record Furnishings(List<BlockPos> crates, List<BlockPos> pots, List<BlockPos> archives) {}

    static List<CinderBridge> in(RaidLayout.Layout layout) {
        return layout.crossings().stream().filter(c -> c.kind() == RaidLayout.RoadKind.FORTRESS_BRIDGE)
                .map(c -> plan(c, layout.terrain())).toList();
    }

    private static CinderBridge plan(RaidLayout.Crossing crossing, RaidTerrain terrain) {
        int west = crossing.west().x() + HANGING_INSET;
        int east = crossing.east().x() - HANGING_INSET;
        int z = crossing.west().z();
        var partitions = new ArrayList<Partition>();
        int side = terrain.scatter(151, west, z) < 0.5 ? -1 : 1;
        // Alternating sides keeps three consecutive openings off the same sightline.
        for (int x = west; x <= east; x += ROOM_SPACING) {
            partitions.add(new Partition(x, side * (terrain.scatter(157, x, z) < 0.5 ? 4 : 5)));
            side = -side;
        }
        return new CinderBridge(crossing, List.copyOf(partitions));
    }

    RaidLayout.Rect bounds() {
        int width = crossing.kind().radius;
        return new RaidLayout.Rect(crossing.west().x(), crossing.west().z() - width,
                crossing.east().x() + 1, crossing.east().z() + width + 1);
    }

    RaidLayout.Point cache() {
        int center = (crossing.west().x() + crossing.east().x()) / 2;
        var room = rooms().stream().filter(span -> span.west() <= center && span.east() > center)
                .findFirst().orElseThrow();
        return new RaidLayout.Point(Math.clamp(center, room.west() + 2, room.east() - 2), crossing.west().z() + 6);
    }

    List<Room> rooms() {
        var rooms = new ArrayList<Room>();
        for (int i = 1; i < partitions.size(); i++) {
            rooms.add(new Room(partitions.get(i - 1).x(), partitions.get(i).x()));
        }
        return List.copyOf(rooms);
    }

    Furnishings furnish(ServerLevel level, RaidLayout.Layout layout, Random random) {
        var crates = new ArrayList<BlockPos>();
        var pots = new ArrayList<BlockPos>();
        var archives = new ArrayList<BlockPos>();
        int z = crossing.west().z();
        var cache = cache();
        var mainCrate = ArenaWorld.deckPosition(layout, cache.x(), cache.z());
        for (var room : rooms()) {
            var spots = new ArrayList<BlockPos>();
            for (int x = room.west() + 2; x <= room.east() - 2; x += 2) {
                spots.add(ArenaWorld.deckPosition(layout, x, z - 6));
                spots.add(ArenaWorld.deckPosition(layout, x, z + 6));
            }
            spots.remove(mainCrate);
            Collections.shuffle(spots, random);
            if (random.nextBoolean()) crates.add(spots.removeLast());
            if (random.nextInt(4) != 0) pots.add(spots.removeLast());
            for (int i = random.nextInt(1, 4); i > 0; i--) {
                var pos = spots.removeLast();
                var inward = pos.getZ() < z ? Direction.SOUTH : Direction.NORTH;
                var decoration = switch (random.nextInt(10)) {
                    case 0, 1 -> Blocks.RED_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, inward);
                    case 2 -> Blocks.BLACK_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, inward);
                    case 3, 4 -> Blocks.CRAFTING_TABLE.defaultBlockState();
                    case 5, 6 -> Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlastFurnaceBlock.FACING, inward);
                    case 7, 8 -> Blocks.BONE_BLOCK.defaultBlockState();
                    default -> Blocks.GOLD_BLOCK.defaultBlockState();
                };
                if (decoration.getBlock() instanceof WallBannerBlock) pos = pos.above();
                level.setBlock(pos, decoration, Block.UPDATE_CLIENTS);
            }
            archives.add(spots.getLast());
        }
        return new Furnishings(List.copyOf(crates), List.copyOf(pots), List.copyOf(archives));
    }

    void verifyWalkways(ServerLevel level, RaidLayout.Layout layout) {
        int z = crossing.west().z();
        int from = crossing.west().x();
        int side = 0;
        for (var partition : partitions) {
            for (int x = from; x < partition.x(); x++) {
                verifyWalkway(level, ArenaWorld.deckPosition(layout, x, z + side));
            }
            for (int lane = Math.min(side, partition.opening()); lane <= Math.max(side, partition.opening()); lane++) {
                verifyWalkway(level, ArenaWorld.deckPosition(layout, partition.x() - 1, z + lane));
            }
            side = partition.opening();
            verifyWalkway(level, ArenaWorld.deckPosition(layout, partition.x(), z + side));
            from = partition.x() + 1;
        }
        for (int lane = Math.min(side, 0); lane <= Math.max(side, 0); lane++) {
            verifyWalkway(level, ArenaWorld.deckPosition(layout, from, z + lane));
        }
        for (int x = from; x <= crossing.east().x(); x++) {
            verifyWalkway(level, ArenaWorld.deckPosition(layout, x, z));
        }
        for (int lane : new int[] {-5, 5}) {
            for (int x = crossing.west().x() + GATE_INSET + 1; x <= crossing.east().x() - GATE_INSET - 1; x++) {
                verifyWalkway(level, ArenaWorld.deckPosition(layout, x, z + lane).above(ROOF));
            }
        }
    }

    private static void verifyWalkway(ServerLevel level, BlockPos feet) {
        if (!RaidEncounters.isWalkable(level, feet)) {
            throw new IllegalStateException("Blocked fortress walkway at " + feet);
        }
    }

    List<Mount> mounts(RaidLayout.Layout layout) {
        var mounts = new ArrayList<Mount>(8);
        int z = crossing.west().z();
        for (boolean west : new boolean[] {true, false}) {
            int end = west ? crossing.west().x() : crossing.east().x();
            int inward = west ? 1 : -1;
            var facing = west ? Direction.EAST : Direction.WEST;
            for (int side : new int[] {-3, 3}) {
                int x = end + inward * HANGING_INSET;
                var hanging = ArenaWorld.deckPosition(layout, x, z + side).above(9);
                mounts.add(new Mount(hanging, Direction.UP, facing));
                x = end + inward * STANDING_INSET;
                var standing = ArenaWorld.deckPosition(layout, x, z + side).above(ROOF);
                mounts.add(new Mount(standing, Direction.DOWN, facing));
            }
        }
        return List.copyOf(mounts);
    }

    FireLane fireLane(RaidLayout.Layout layout, Mount mount) {
        int deckY = ArenaWorld.deckPosition(layout, mount.pos().getX(), mount.pos().getZ()).getY();
        return new FireLane(bounds(), mount.facing(), deckY);
    }

    boolean deep(RaidLayout.Layout layout) {
        int center = (crossing.west().x() + crossing.east().x()) / 2;
        return center == layout.terrain().ridge(crossing.west().z());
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
        boolean rib = Math.floorMod(forward - HANGING_INSET, RIB_SPACING) == 0;
        if (across >= 3 && !ladder) {
            set(chunk, x, deck + ROOF, z, rib ? RED_BRICKS : BRICKS);
            if (across == 7 && forward % 3 == 0) set(chunk, x, deck + 6, z, MOULDING);
        }
        if (across <= 2 && gate > 2) set(chunk, x, deck + ROOF, z, GLASS);
        if (across == 7) {
            for (int dy = 2; dy < ROOF; dy++) set(chunk, x, deck + dy, z, STONE);
        }
        if (rib && (across == 2 || across == 7)) {
            for (int dy = 1; dy <= 5; dy++) set(chunk, x, deck + dy, z, dy == 1 || dy == 4 ? MOULDING : STONE);
        }
        if (rib && across == 4) {
            set(chunk, x, deck + 4, z, HANGING_LANTERN);
        }
        if (gate <= 2) gate(chunk, x, deck, z, side, across, gate, ladder, inset > GATE_INSET);
        if (inset == HANGING_INSET && across == 3) set(chunk, x, deck + 11, z, STONE);
        for (var partition : partitions) {
            if (partition.x() != x) continue;
            var wall = Math.abs(side - partition.opening()) <= 1 ? Blocks.AIR.defaultBlockState() : STONE;
            for (int dy = 1; dy < ROOF; dy++) set(chunk, x, deck + dy, z, wall);
            break;
        }
    }

    private static void gate(LevelChunk chunk, int x, int deck, int z, int side, int across, int gate,
                             boolean ladder, boolean inward) {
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
        if (inward && across == 5) {
            for (int dy = ROOF + 1; dy <= ROOF + 3; dy++) set(chunk, x, deck + dy, z, Blocks.AIR.defaultBlockState());
        }
        if (ladder) {
            var rungs = Blocks.LADDER.defaultBlockState()
                    .setValue(LadderBlock.FACING, side > 0 ? Direction.NORTH : Direction.SOUTH);
            for (int dy = 1; dy <= 10; dy++) set(chunk, x, deck + dy, z, rungs);
        }
    }
}
