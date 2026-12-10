package dev.craftov;

import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

final class RoomNavigation extends GroundPathNavigation {
    private final Supplier<BoundingBox> floor;

    RoomNavigation(Mob mob, Level level, Supplier<BoundingBox> floor) {
        super(mob, level);
        this.floor = floor;
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        nodeEvaluator = new WalkNodeEvaluator() {
            @Override
            public int getNeighbors(Node[] neighbors, Node node) {
                var bounds = floor.get();
                int count = super.getNeighbors(neighbors, node);
                int inside = 0;
                for (int i = 0; i < count; i++) {
                    var neighbor = neighbors[i];
                    if (bounds.isInside(neighbor.x, neighbor.y, neighbor.z)) neighbors[inside++] = neighbor;
                }
                return inside;
            }
        };
        nodeEvaluator.setCanPassDoors(true);
        return new PathFinder(nodeEvaluator, maxVisitedNodes);
    }

    @Override
    public boolean canCutCorner(PathType type) {
        return false;
    }

    @Override
    protected Path createPath(Set<BlockPos> targets, int padding, boolean above, int reach, float range) {
        var bounds = floor.get();
        if (bounds == null || !bounds.isInside(mob.blockPosition())) return null;
        // Require the exact destination and keep even recalculated paths inside the room.
        var path = super.createPath(targets, padding, above, 0, range);
        return path != null && path.canReach() && bounds.isInside(path.getNodePos(0)) ? path : null;
    }
}
