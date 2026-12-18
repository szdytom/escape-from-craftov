package dev.craftov;

import com.tacz.guns.config.common.AmmoConfig;
import com.tacz.guns.config.util.AmmoBlockConfigRead;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Shared sight, TaCZ-compatible bullet blocking and posture-aware aim points for gunners and sentries.
 *
 * <p>Bullet pass-through and destruction deliberately use TaCZ's own block tag and configuration
 * readers only. No hard-coded block classes are allowed to re-enable a block removed by a data pack,
 * and an empty DestroyBlocks list is never treated as "destroy everything".</p>
 */
public final class CombatSight {
    public enum BulletPath { CLEAR, BREAKABLE_GLASS, BLOCKED }

    public record BulletHit(BlockPos pos, BlockState state, BlockHitResult hit, boolean breakableGlass) {}

    private static final TagKey<Block> TACZ_BULLET_IGNORE =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("tacz", "bullet_ignore"));
    private static final TagKey<Block> GLASS_BLOCKS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "glass_blocks"));
    private static final TagKey<Block> GLASS_PANES =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "glass_panes"));

    /** Visual transparency only; breakability is decided solely by TaCZ's configured DestroyBlocks list. */
    public static boolean isGlass(BlockState state) {
        if (inTag(state, GLASS_BLOCKS) || inTag(state, GLASS_PANES)) return true;
        var block = state.getBlock();
        return block instanceof TransparentBlock || block == Blocks.GLASS_PANE || block instanceof StainedGlassPaneBlock;
    }

    /** True when TaCZ's actual #tacz:bullet_ignore tag contains this block. */
    public static boolean isBulletIgnored(BlockState state) {
        return inTag(state, TACZ_BULLET_IGNORE);
    }

    /** True when TaCZ's PassThroughBlocks configuration (block IDs and tags) lets bullets pass. */
    public static boolean canPassThroughBullet(BlockState state) {
        try {
            return AmmoBlockConfigRead.canPassThrough(state);
        } catch (Throwable configUnavailable) {
            return false;
        }
    }

    public static boolean isBreakableGlass(BlockGetter level, BlockPos pos, BlockState state) {
        return isBreakableBlock(level, pos, state);
    }

    public static boolean isBreakableBlock(BlockGetter level, BlockPos pos, BlockState state) {
        boolean enabled = true;
        double threshold = 1.0;
        try {
            enabled = AmmoConfig.DESTROY_GLASS.get();
            threshold = AmmoConfig.DESTROY_BLOCK_HARDNESS_THRESHOLD.get();
        } catch (Throwable configUnavailable) {
            // Match TaCZ's shipped defaults until the config spec is loaded; the actual
            // DestroyBlocks list below is still authoritative, including when it is empty.
        }
        boolean listed;
        try {
            listed = AmmoBlockConfigRead.canDestroy(state);
        } catch (Throwable configUnavailable) {
            return false;
        }
        return isBreakable(level, pos, state, enabled, threshold, listed);
    }

    static boolean isBreakable(BlockGetter level, BlockPos pos, BlockState state,
                               boolean enabled, double threshold, boolean listed) {
        if (!enabled || !listed) return false;
        float hardness = state.getDestroySpeed(level, pos);
        return hardness >= 0 && hardness <= threshold;
    }

    public static boolean hasSight(BlockGetter level, Vec3 from, Vec3 to, Entity observer) {
        if (level == null || from == null || to == null) return false;
        CollisionContext context = observer == null ? CollisionContext.empty() : CollisionContext.of(observer);
        Boolean blocked = BlockGetter.traverseBlocks(from, to, context, (ctx, pos) -> {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || isGlass(state)) return null;
            VoxelShape shape = state.getCollisionShape(level, pos, ctx);
            if (shape.isEmpty()) return null;
            return shape.clip(from, to, pos) != null ? Boolean.TRUE : null;
        }, ctx -> Boolean.FALSE);
        return !Boolean.TRUE.equals(blocked);
    }

    public static boolean hasSightTo(BlockGetter level, Vec3 from, LivingEntity target, Entity observer) {
        if (target == null) return false;
        for (int i = 0; i < 5; i++) {
            double fraction = switch (i) {
                case 0 -> 0.82;
                case 1 -> 0.65;
                case 2 -> 0.48;
                case 3 -> 0.30;
                default -> 0.14;
            };
            if (hasSight(level, from, boxPoint(target.getBoundingBox(), fraction, 0), observer)) return true;
        }
        return false;
    }

    public static BulletHit firstBulletHit(BlockGetter level, Vec3 from, Vec3 to, Entity shooter) {
        if (level == null || from == null || to == null) return null;
        CollisionContext context = shooter == null ? CollisionContext.empty() : CollisionContext.of(shooter);
        return BlockGetter.traverseBlocks(from, to, context, (ctx, pos) -> {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || isBulletIgnored(state) || canPassThroughBullet(state)) return null;
            VoxelShape shape = state.getCollisionShape(level, pos, ctx);
            if (shape.isEmpty()) return null;
            BlockHitResult hit = shape.clip(from, to, pos);
            if (hit == null) return null;
            return new BulletHit(pos.immutable(), state, hit, isBreakableBlock(level, pos, state));
        }, ctx -> null);
    }

    public static BulletPath bulletPath(BlockGetter level, Vec3 from, Vec3 to, Entity shooter) {
        BulletHit hit = firstBulletHit(level, from, to, shooter);
        if (hit == null) return BulletPath.CLEAR;
        return hit.breakableGlass() ? BulletPath.BREAKABLE_GLASS : BulletPath.BLOCKED;
    }

    /**
     * Whether a remembered position can still be engaged by TaCZ bullet rules. Breakable blocks are
     * accepted because the bullet can break them; hard walls, closed doors and trapdoors are not.
     */
    public static boolean canShootKnownPosition(BlockGetter level, Vec3 from, Vec3 knownPosition, Entity shooter) {
        return bulletPath(level, from, knownPosition, shooter) != BulletPath.BLOCKED;
    }

    public static boolean clearBulletPath(BlockGetter level, Vec3 from, Vec3 to, Entity shooter) {
        return bulletPath(level, from, to, shooter) != BulletPath.BLOCKED;
    }

    public static Vec3 aimPoint(LivingEntity target, Vec3 from, BlockGetter level, Entity observer) {
        return aimPoint(target.getBoundingBox(), from, level, observer);
    }

    public static Vec3 aimPoint(AABB box, Vec3 from, BlockGetter level, Entity observer) {
        double height = box.maxY - box.minY;
        double width = box.maxX - box.minX;
        double preferred = height <= 0.9 ? 0.45 : height <= 1.6 ? 0.64 : 0.68;
        Vec3 fallback = boxPoint(box, preferred, 0);
        if (level == null || from == null) return fallback;
        double[] fractions = {preferred, 0.88, 0.75, 0.55, 0.32, 0.16};
        double[] horizontal = {0, 0.22, -0.22};
        for (double fraction : fractions) {
            for (double side : horizontal) {
                Vec3 point = boxPoint(box, fraction, side * width);
                if (!hasSight(level, from, point, observer)) continue;
                if (bulletPath(level, from, point, observer) == BulletPath.BLOCKED) continue;
                return point;
            }
        }
        return fallback;
    }

    private static Vec3 boxPoint(AABB box, double heightFraction, double xOffset) {
        double x = (box.minX + box.maxX) * 0.5 + xOffset;
        double z = (box.minZ + box.maxZ) * 0.5;
        double height = box.maxY - box.minY;
        double y = Math.min(box.maxY - 1.0e-4, box.minY + height * heightFraction);
        return new Vec3(x, y, z);
    }

    private static boolean inTag(BlockState state, TagKey<Block> tag) {
        try {
            return state.is(tag);
        } catch (RuntimeException unboundTags) {
            return false;
        }
    }

    private CombatSight() {}
}
