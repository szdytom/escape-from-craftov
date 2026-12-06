package dev.craftov;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.craftov.RaidLayout.Point;
import static dev.craftov.SnowLayout.FLOOR;

final class SnowWallSentries {
    private static final int POST_SPACING = 5;
    private static final int ACTIVATION_RANGE = 96;

    record Lane(double x, double z, double nx, double nz, double halfWidth, double depth) {
        boolean contains(double targetX, double targetZ) {
            double dx = targetX - x;
            double dz = targetZ - z;
            double forward = dx * nx + dz * nz;
            double across = dx * nz - dz * nx;
            return forward >= 0 && forward <= depth && Math.abs(across) <= halfWidth;
        }

        CompoundTag save() {
            var tag = new CompoundTag();
            tag.putDouble("X", x);
            tag.putDouble("Z", z);
            tag.putDouble("NX", nx);
            tag.putDouble("NZ", nz);
            tag.putDouble("HalfWidth", halfWidth);
            tag.putDouble("Depth", depth);
            return tag;
        }

        static boolean contains(CompoundTag tag, double targetX, double targetZ) {
            return new Lane(tag.getDouble("X"), tag.getDouble("Z"), tag.getDouble("NX"), tag.getDouble("NZ"),
                    tag.getDouble("HalfWidth"), tag.getDouble("Depth")).contains(targetX, targetZ);
        }
    }

    record Post(Point anchor, Lane lane, CinderSentries.Tier tier) {}
    record Plan(List<Point> markers, List<Post> posts) {}
    private record Mount(BlockPos pos, Direction facing, Post post) {}

    private final SnowLayout layout;
    private final List<Mount> pending = new ArrayList<>();

    SnowWallSentries(SnowLayout layout) {
        this.layout = layout;
    }

    static Plan plan(SnowRings rings) {
        var wall = rings.inner;
        var gates = rings.gates.stream().filter(gate -> gate.ring() == 2).toList();
        double area = 0;
        for (int edge = 0; edge < wall.size(); edge++) {
            var start = wall.get(edge);
            var end = wall.get((edge + 1) % wall.size());
            area += (double) start.x() * end.z() - (double) end.x() * start.z();
        }
        double outward = Math.signum(area);
        var markers = new ArrayList<Point>();
        var posts = new ArrayList<Post>();
        int sample = 1;
        double travelled = 0;
        for (int edge = 0; edge < wall.size(); edge++) {
            var start = wall.get(edge);
            var end = wall.get((edge + 1) % wall.size());
            double dx = end.x() - start.x();
            double dz = end.z() - start.z();
            double length = Math.hypot(dx, dz);
            if (length == 0) continue;
            double nx = outward * dz / length;
            double nz = -outward * dx / length;
            for (; sample * POST_SPACING < travelled + length; sample++) {
                double fraction = (sample * POST_SPACING - travelled) / length;
                double x = start.x() + dx * fraction;
                double z = start.z() + dz * fraction;
                var anchor = new Point((int) Math.round(x), (int) Math.round(z));
                if (gates.stream().anyMatch(gate -> gate.near(anchor.x(), anchor.z(), 13))) continue;
                markers.add(anchor);
                if (sample % 2 == 0) {
                    posts.add(new Post(anchor, new Lane(x + 0.5, z + 0.5, nx, nz, 5.75, 27),
                            CinderSentries.Tier.SNOW_WALL));
                }
            }
            travelled += length;
        }
        for (var gate : gates) {
            var center = gate.center();
            int dx = gate.outward().dx;
            int dz = gate.outward().dz;
            int shoulder = gate.width() / 2 + 3;
            for (int side : new int[]{1, -1}) {
                var anchor = new Point(center.x() + side * shoulder * dz, center.z() - side * shoulder * dx);
                posts.add(new Post(anchor, new Lane(center.x() + 0.5, center.z() + 0.5, side * dx, side * dz,
                        gate.width() / 2.0 + 3, 24), CinderSentries.Tier.SNOW_GATE));
            }
        }
        return new Plan(List.copyOf(markers), List.copyOf(posts));
    }

    void build(ServerLevel level) {
        var plan = plan(layout.rings);
        for (var marker : plan.markers()) {
            int top = SnowSurface.wallTop(layout, marker.x(), marker.z());
            var cap = new BlockPos(marker.x(), top + 1, marker.z());
            level.setBlock(cap, Blocks.POLISHED_DEEPSLATE_WALL.defaultBlockState(), Block.UPDATE_ALL);
        }
        var used = new HashSet<BlockPos>();
        for (var post : plan.posts()) {
            var mount = install(level, post, used);
            if (mount != null) pending.add(mount);
            else Craftov.LOG.warn("No Frostfield {} mount at {}", post.tier(), post.anchor());
        }
        if (pending.size() != plan.posts().size()) {
            Craftov.LOG.warn("Mounted {} of {} Frostfield wall sentries", pending.size(), plan.posts().size());
        }
    }

    private Mount install(ServerLevel level, Post post, HashSet<BlockPos> used) {
        var lane = post.lane();
        for (int side : new int[]{0, -1, 1, -2, 2}) {
            var anchor = new Point(post.anchor().x() + (int) Math.round(lane.nz() * side),
                    post.anchor().z() - (int) Math.round(lane.nx() * side));
            if (layout.rings.wallRing(anchor.x(), anchor.z()) != 2
                    || layout.wall(anchor.x(), anchor.z()) == SnowRings.PORTAL) continue;
            var mount = install(level, post, anchor, used);
            if (mount != null) return mount;
        }
        return null;
    }

    private Mount install(ServerLevel level, Post post, Point anchor, HashSet<BlockPos> used) {
        var lane = post.lane();
        int top = SnowSurface.wallTop(layout, anchor.x(), anchor.z());
        var facing = Direction.getNearest(lane.nx(), 0, lane.nz());
        for (int step = 1; step <= 8; step++) {
            int x = anchor.x() + (int) Math.round(lane.nx() * step);
            int z = anchor.z() + (int) Math.round(lane.nz() * step);
            if (layout.rings.wallRing(x, z) == 2) continue;
            int base = Math.max(FLOOR, layout.ground(x, z));
            int ceiling = Math.max(top + 2, Math.min(top + 8, base + 4));
            for (int y = Math.min(top - 1, base + 5); y <= ceiling; y++) {
                var mount = new BlockPos(x, y, z);
                if (y <= base + 2 || !level.isEmptyBlock(mount) || !level.isEmptyBlock(mount.below())
                        || !level.isEmptyBlock(mount.above()) || !used.add(mount)) continue;
                // The overhang keeps the gun outside the wall core.
                for (int height = top + 1; height <= y; height++) {
                    var pillar = new BlockPos(anchor.x(), height, anchor.z());
                    if (level.isEmptyBlock(pillar) || level.getBlockState(pillar).is(Blocks.SNOW)) {
                        level.setBlock(pillar, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                for (var point : RaidRoutes.raster(List.of(anchor, new Point(x, z)))) {
                    var support = new BlockPos(point.x(), y + 1, point.z());
                    if (level.isEmptyBlock(support) || level.getBlockState(support).is(Blocks.SNOW)) {
                        level.setBlock(support, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                return new Mount(mount, facing, post);
            }
        }
        return null;
    }

    void activate(ServerLevel level, List<ServerPlayer> players) {
        if (pending.isEmpty() || players.isEmpty()) return;
        var iterator = pending.iterator();
        while (iterator.hasNext()) {
            var mount = iterator.next();
            var center = Vec3.atBottomCenterOf(mount.pos());
            if (players.stream().noneMatch(player -> player.distanceToSqr(center) < ACTIVATION_RANGE * ACTIVATION_RANGE)
                    || !level.isPositionEntityTicking(mount.pos())) continue;
            iterator.remove();
            if (!RaidSentries.canMount(level, mount.pos(), Direction.UP)) continue;
            var post = mount.post();
            RaidSentries.place(level, mount.pos(), Direction.UP, mount.facing().toYRot(),
                    Craftov.id(post.tier().loadouts.getFirst()),
                    turret -> CinderSentries.configureWall(turret, post.tier(), mount.facing(), post.lane()));
        }
    }
}
