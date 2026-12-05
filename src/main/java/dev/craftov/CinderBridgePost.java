package dev.craftov;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

final class CinderBridgePost {
    private static final int START_BUFFER = 84;
    record Station(BlockPos cover, List<BlockPos> route, BlockPos entrance, RaidLayout.Rect area) {}

    private record Site(BlockPos cover, BlockPos firing, BlockPos sidestep, BlockPos wall, BlockPos outerWall, int sight) {
        boolean betterThan(Site other) {
            return other == null || sight > other.sight
                    || (sight == other.sight && sidestep != null && other.sidestep == null);
        }
    }

    static Station place(ServerLevel level, RaidLayout.Layout layout, RaidLayout.Crossing crossing,
                         boolean west, BlockPos start, List<ArenaWorld.Exit> exits) {
        var terrain = layout.terrain();
        var end = west ? crossing.west() : crossing.east();
        int forward = west ? 1 : -1;
        Site best = null;
        // Use a level footing on the irregular bank, with enough elevation to clear the bridge railing.
        for (int back = 2; back <= 13; back++) {
            int x = end.x() - forward * back;
            for (int side : new int[] {-1, 1}) {
                for (int extra = 0; extra <= 6; extra++) {
                    int z = end.z() + side * (crossing.kind().radius + extra);
                    var site = site(level, layout, end, x, z, forward, side, start, exits);
                    if (site != null && site.betterThan(best)) best = site;
                }
            }
            if (best != null && best.sight() == 3 && best.sidestep() != null) break;
        }
        if (best == null || best.sight() == 0) return null;
        build(level, terrain, best.firing(), false);
        build(level, terrain, best.cover(), false);
        build(level, terrain, best.wall(), true);
        build(level, terrain, best.outerWall(), true);
        var cover = best.cover();
        var route = List.of(cover, best.firing());
        if (best.sidestep() != null) {
            build(level, terrain, best.sidestep(), false);
            route = List.of(cover, best.firing(), best.sidestep());
        }
        var area = new RaidLayout.Rect(west ? cover.getX() - 8 : Math.max(end.x() + 1, cover.getX() - 8),
                cover.getZ() - 8, west ? Math.min(end.x(), cover.getX() + 9) : cover.getX() + 9, cover.getZ() + 9);
        return new Station(cover, route, ArenaWorld.deckPosition(layout, end.x(), end.z()), area);
    }

    private static Site site(ServerLevel level, RaidLayout.Layout layout, RaidLayout.Point end, int x, int z,
                             int forward, int side, BlockPos start, List<ArenaWorld.Exit> exits) {
        var terrain = layout.terrain();
        var firing = new BlockPos(x, 0, z);
        var sidestep = firing.offset(0, 0, -side);
        var cover = firing.offset(0, 0, side);
        var wall = cover.offset(forward, 0, 0);
        var outerWall = wall.offset(0, 0, side);
        var columns = List.of(firing, cover, wall, outerWall);
        int high = RaidTerrain.WATER;
        int low = RaidTerrain.TOP;
        for (var column : columns) {
            int cx = column.getX();
            int cz = column.getZ();
            int floor = terrain.ground(cx, cz);
            if (!canSite(terrain, column)) return null;
            high = Math.max(high, floor);
            low = Math.min(low, floor);
        }
        // The long-range sector faces the bridge. Keep the shore posts outside the deployment shelter.
        if (!RaidEncounters.allowed(cover.atY(high + 1), start, exits, START_BUFFER)
                || !RaidEncounters.allowed(firing.atY(high + 1), start, exits, START_BUFFER)) return null;

        Site best = null;
        int sidestepFloor = terrain.ground(sidestep.getX(), sidestep.getZ());
        boolean canSidestep = canSite(terrain, sidestep)
                && RaidEncounters.allowed(sidestep.atY(high + 1), start, exits, START_BUFFER);
        for (int feet = high + 1; feet <= Math.min(high + 4, low + 6); feet++) {
            boolean clear = true;
            for (var column : columns) {
                if (!canBuild(level, terrain, column.atY(feet))) {
                    clear = false;
                    break;
                }
            }
            if (!clear) break;
            int sight = sight(level, layout, firing.atY(feet), end, forward);
            var step = sidestep.atY(feet);
            if (!canSidestep || feet <= sidestepFloor || feet > sidestepFloor + 6
                    || !canBuild(level, terrain, step) || sight(level, layout, step, end, forward) < sight) step = null;
            var candidate = new Site(cover.atY(feet), firing.atY(feet), step, wall.atY(feet), outerWall.atY(feet), sight);
            if (candidate.betterThan(best)) best = candidate;
            if (sight == 3 && (step != null || !canSidestep)) break;
        }
        return best;
    }

    private static boolean canSite(RaidTerrain terrain, BlockPos pos) {
        int x = pos.getX();
        int z = pos.getZ();
        return terrain.ground(x, z) > RaidTerrain.WATER && !terrain.lava(x, z)
                && !terrain.road(x, z) && !terrain.yard(x, z);
    }

    private static int sight(ServerLevel level, RaidLayout.Layout layout, BlockPos firing, RaidLayout.Point end,
                             int forward) {
        var eye = Vec3.atBottomCenterOf(firing).add(0, 1.62, 0);
        int visible = 0;
        for (int distance : new int[] {12, 30, 50}) {
            var deck = ArenaWorld.deckPosition(layout, end.x() + distance * forward, end.z());
            var target = Vec3.atBottomCenterOf(deck).add(0, 1.25, 0);
            if (level.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                    CollisionContext.empty()))
                    .getType() == HitResult.Type.MISS) visible++;
        }
        return visible;
    }

    private static boolean canBuild(ServerLevel level, RaidTerrain terrain, BlockPos wall) {
        int floor = terrain.ground(wall.getX(), wall.getZ());
        for (int y = floor + 1; y <= wall.getY() + 1; y++) {
            var state = level.getBlockState(wall.atY(y));
            if (!state.canBeReplaced() || !state.getFluidState().isEmpty()) return false;
        }
        return true;
    }

    private static void build(ServerLevel level, RaidTerrain terrain, BlockPos column, boolean wall) {
        for (int y = terrain.ground(column.getX(), column.getZ()); y <= column.getY() + 1; y++) {
            var block = wall || y < column.getY() ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.AIR;
            level.setBlockAndUpdate(column.atY(y), block.defaultBlockState());
        }
    }

    private CinderBridgePost() {}
}
