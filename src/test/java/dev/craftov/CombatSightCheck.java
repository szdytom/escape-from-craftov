package dev.craftov;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class CombatSightCheck {
    private static final Vec3 EYE = new Vec3(0.5, 1.62, 0.5);
    private static final Vec3 TARGET = new Vec3(4.5, 1.62, 0.5);
    private static final TagKey<Block> BULLET_IGNORE =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("tacz", "bullet_ignore"));

    static void check() {
        checkBlockRulesAndDataTags();
        checkConfigPassThroughAndDestroy();
        checkSightAndBullets();
        checkKnowledgeTool();
        checkAimPoints();
        checkSentryResponseAndMemory();
        checkIndependentSentrySlots();
        System.out.println("Validated shared sight, TaCZ tag/config bullet rules, posture aim points, sentry memory and slots.");
    }

    private static void checkBlockRulesAndDataTags() {
        bindTag(Blocks.OAK_LEAVES, BULLET_IGNORE, false, () -> {
            require(!CombatSight.isBulletIgnored(Blocks.OAK_LEAVES.defaultBlockState()),
                    "Leaves must not be hard-coded into TaCZ bullet_ignore when a data pack removes them");
            var leaves = new BlocksRoom(Map.of(new BlockPos(2, 1, 0), Blocks.OAK_LEAVES.defaultBlockState()));
            require(CombatSight.bulletPath(leaves, EYE, TARGET, null) == CombatSight.BulletPath.BLOCKED,
                    "Leaves removed from bullet_ignore must collide with bullets");
        });
        bindTag(Blocks.OAK_LEAVES, BULLET_IGNORE, true, () -> {
            require(CombatSight.isBulletIgnored(Blocks.OAK_LEAVES.defaultBlockState()),
                    "Leaves in the actual TaCZ bullet_ignore tag should be ignored");
            var leaves = new BlocksRoom(Map.of(new BlockPos(2, 1, 0), Blocks.OAK_LEAVES.defaultBlockState()));
            require(CombatSight.bulletPath(leaves, EYE, TARGET, null) == CombatSight.BulletPath.CLEAR,
                    "TaCZ ignores leaves for bullet collision");
        });
        bindTag(Blocks.IRON_BARS, BULLET_IGNORE, false, () -> {
            require(!CombatSight.isBulletIgnored(Blocks.IRON_BARS.defaultBlockState()),
                    "Iron bars must follow the actual TaCZ bullet_ignore tag, not a hard-coded class");
        });

        require(CombatSight.isGlass(Blocks.GLASS.defaultBlockState()), "Glass must be transparent glass");
        require(CombatSight.isGlass(Blocks.GLASS_PANE.defaultBlockState()), "Glass panes must be glass");
        require(!CombatSight.isBulletIgnored(Blocks.GLASS_PANE.defaultBlockState()),
                "Glass panes are not in bullet_ignore");
    }

    private static void checkConfigPassThroughAndDestroy() {
        setAmmoBlockLists(Set.of(Blocks.STONE), List.of(), Set.of(), List.of(), () -> {
            var stone = new BlocksRoom(Map.of(new BlockPos(2, 1, 0), Blocks.STONE.defaultBlockState()));
            require(CombatSight.bulletPath(stone, EYE, TARGET, null) == CombatSight.BulletPath.CLEAR,
                    "Blocks listed in PassThroughBlocks must let TaCZ bullets pass");
        });

        setAmmoBlockLists(Set.of(), List.of(), Set.of(), List.of(), () -> {
            var glass = new BlocksRoom(Map.of(new BlockPos(2, 1, 0), Blocks.GLASS.defaultBlockState()));
            require(!CombatSight.isBreakableBlock(glass, new BlockPos(2, 1, 0), Blocks.GLASS.defaultBlockState()),
                    "An empty DestroyBlocks list must not be treated as enabling glass destruction");
            require(CombatSight.bulletPath(glass, EYE, TARGET, null) == CombatSight.BulletPath.BLOCKED,
                    "Unlisted glass must stop bullets when DestroyBlocks is empty");
        });

        setAmmoBlockLists(Set.of(), List.of(), Set.of(Blocks.GLASS), List.of(), () -> {
            require(AmmoBlockConfigReadForTests.canDestroy(Blocks.GLASS.defaultBlockState()),
                    "Configured DestroyBlocks must be visible through TaCZ's block-list reader");
            require(CombatSight.isBreakable(EmptyBlockGetter.INSTANCE, new BlockPos(2, 1, 0),
                            Blocks.GLASS.defaultBlockState(), true, 1.0, true),
                    "Listed low-hardness glass should be breakable when TaCZ destruction is enabled");
            require(!CombatSight.isBreakable(EmptyBlockGetter.INSTANCE, new BlockPos(2, 1, 0),
                            Blocks.GLASS.defaultBlockState(), true, 1.0, false),
                    "Unlisted blocks must stay unbreakable");
            var glass = new BlocksRoom(Map.of(new BlockPos(2, 1, 0), Blocks.GLASS.defaultBlockState()));
            require(CombatSight.isBreakableBlock(glass, new BlockPos(2, 1, 0), Blocks.GLASS.defaultBlockState()),
                    "Configured listed glass should be breakable through the public TaCZ config path");
            require(CombatSight.bulletPath(glass, EYE, TARGET, null) == CombatSight.BulletPath.BREAKABLE_GLASS,
                    "Listed breakable glass should report a breakable bullet hit");
        });
    }

    private static void checkSightAndBullets() {
        var glass = new BlocksRoom(Map.of(new BlockPos(2, 1, 0), Blocks.GLASS.defaultBlockState()));
        require(CombatSight.hasSight(glass, EYE, TARGET, null), "Transparent glass must not block sight");

        var stone = new BlocksRoom(Map.of(new BlockPos(2, 1, 0), Blocks.STONE.defaultBlockState()));
        require(!CombatSight.hasSight(stone, EYE, TARGET, null), "Hard walls must block sight");
        require(CombatSight.bulletPath(stone, EYE, TARGET, null) == CombatSight.BulletPath.BLOCKED,
                "Hard walls must stop bullets");
        require(!CombatSight.canShootKnownPosition(stone, EYE, TARGET, null),
                "A known position behind a hard wall is not shootable");

        var leaves = new BlocksRoom(Map.of(new BlockPos(2, 1, 0), Blocks.OAK_LEAVES.defaultBlockState()));
        require(!CombatSight.hasSight(leaves, EYE, TARGET, null),
                "Leaves hide the current target so only a known position can be suppressed");

        var doorState = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        var door = new BlocksRoom(Map.of(new BlockPos(2, 1, 0), doorState));
        require(!CombatSight.hasSight(door, EYE, TARGET, null), "A closed solid door blocks sight");
        require(CombatSight.bulletPath(door, EYE, TARGET, null) == CombatSight.BulletPath.BLOCKED,
                "A closed solid door blocks bullets");

        var trapdoor = new BlocksRoom(Map.of(new BlockPos(2, 1, 0), Blocks.OAK_TRAPDOOR.defaultBlockState()));
        Vec3 low = new Vec3(0.5, 1.08, 0.5);
        Vec3 lowTarget = new Vec3(4.5, 1.08, 0.5);
        require(!CombatSight.hasSight(trapdoor, low, lowTarget, null), "A closed trapdoor blocks sight");
        require(CombatSight.bulletPath(trapdoor, low, lowTarget, null) == CombatSight.BulletPath.BLOCKED,
                "A closed trapdoor blocks bullets");

        var bars = new BlocksRoom(Map.of(new BlockPos(2, 1, 0), Blocks.IRON_BARS.defaultBlockState()));
        require(!CombatSight.hasSight(bars, EYE, TARGET, null), "An iron bar post blocks that sightline");
        Vec3 gap = new Vec3(0.5, 1.62, 0.18);
        require(CombatSight.hasSight(bars, gap, TARGET, null), "Iron bars must allow sight through gaps");
        bindTag(Blocks.IRON_BARS, BULLET_IGNORE, true, () -> {
            require(CombatSight.bulletPath(bars, EYE, TARGET, null) == CombatSight.BulletPath.CLEAR,
                    "TaCZ bullets pass through iron bars present in bullet_ignore");
        });
    }

    private static void checkKnowledgeTool() {
        require(CombatSight.canShootKnownPosition(EmptyBlockGetter.INSTANCE, EYE, TARGET, null),
                "A remembered position with a clear range is shootable");
    }

    private static void checkAimPoints() {
        Vec3 from = new Vec3(-4, 1.62, 0.3);
        var standingBox = new AABB(0, 0, 0, 0.6, 1.8, 0.6);
        var crouchBox = new AABB(0, 0, 0, 0.6, 1.5, 0.6);
        var proneBox = new AABB(0, 0, 0, 0.6, 0.6, 0.6);
        Vec3 standing = CombatSight.aimPoint(standingBox, from, EmptyBlockGetter.INSTANCE, null);
        Vec3 crouch = CombatSight.aimPoint(crouchBox, from, EmptyBlockGetter.INSTANCE, null);
        Vec3 prone = CombatSight.aimPoint(proneBox, from, EmptyBlockGetter.INSTANCE, null);
        require(standing.y > crouch.y && crouch.y > prone.y,
                "Aim height must follow the actual standing, crouching and prone hitbox");
        require(prone.y < 0.45, "A prone target must not keep the old overly high fixed aim point");
        require(standing.y < 1.45 && standing.y > 0.9, "Standing aim should stay on the torso");

        var upperCover = new BlocksRoom(Map.of(new BlockPos(-2, 1, 0), Blocks.STONE.defaultBlockState()));
        Vec3 exposed = CombatSight.aimPoint(standingBox, from, upperCover, null);
        require(exposed.y < 1.0, "An exposed lower body should be chosen when the upper body is behind cover");
    }

    private static void checkSentryResponseAndMemory() {
        require(SentryFire.lockOnTicks(true, false, false, false, false, 20) == 4,
                "M1 automatic building sentries should acquire targets quickly");
        require(SentryFire.lockOnTicks(false, true, false, false, false, 20) == 4,
                "Automatic bridge sentries should acquire targets quickly");
        require(SentryFire.lockOnTicks(true, false, true, false, false, 20) == 4,
                "M3 ordinary automatic gun sentries should also acquire targets quickly");
        require(SentryFire.lockOnTicks(true, false, true, true, false, 20) == 6,
                "Special Frostfield stair sentries keep their own lock-on timing");
        require(SentryFire.lockOnTicks(true, false, true, false, true, 20) == 20,
                "RPG sentries keep their original lock-on warning timing");

        var memory = new SentryMemory<String>(30);
        memory.seen("player", new Vec3(1, 2, 3), new Vec3(1, 2.5, 3), 100);
        require(memory.active(130) && !memory.active(131),
                "Lost-sight suppression should only last for a short window");
        require(memory.matches("player") && memory.aim().y == 2.5,
                "Lost-sight memory should keep the last known aim point, not a live position");

        var warnings = new WarningShots<String>();
        var engagement = warnings.forShot("player", 100, () -> 0.2, true);
        require(engagement.directShare(0.5) == 0.5, "Sentries must not be forced through warning-only opening shots");
        engagement.fired(0.5, false);
        memory.seen("player", new Vec3(2, 2, 3), new Vec3(2, 2.5, 3), 120);
        warnings.observe("player", 120);
        var reacquired = warnings.forShot("player", 120, () -> 0.9, true);
        require(reacquired == engagement, "Re-detecting a target must not reset its engagement progress");
        require(reacquired.directShare(0.5) == 0.5,
                "Re-detecting a target must keep the same direct-fire share state");
    }

    private static void checkIndependentSentrySlots() {
        var gunners = new GunnerFireSlots<String>(false);
        var sentries = new GunnerFireSlots<String>(false);
        require(gunners.claim("gunner1", 100, g -> true) && gunners.claim("gunner2", 100, g -> true)
                        && !gunners.claim("gunner3", 100, g -> true),
                "Regular gunner slots still cap at two per player");
        require(sentries.claim("sentry1", 100, g -> true) && sentries.claim("sentry2", 100, g -> true),
                "Sentry slots are independent from regular gunner slots and can fire concurrently");
        require(!sentries.claim("sentry3", 100, g -> true),
                "Independent sentry slots still keep their own per-player limit");
    }

    private static void bindTag(Block block, TagKey<Block> tag, boolean present, Runnable body) {
        var holder = block.builtInRegistryHolder();
        try {
            Method bind = holder.getClass().getDeclaredMethod("bindTags", Collection.class);
            bind.setAccessible(true);
            List<TagKey<Block>> original = holder.tags().toList();
            Set<TagKey<Block>> tags = new LinkedHashSet<>(original);
            if (present) tags.add(tag);
            else tags.remove(tag);
            bind.invoke(holder, tags);
            body.run();
            bind.invoke(holder, original);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Could not bind test block tag", failure);
        }
    }

    private static void setAmmoBlockLists(Set<Block> passBlocks, List<TagKey<Block>> passTags,
                                          Set<Block> destroyBlocks, List<TagKey<Block>> destroyTags,
                                          Runnable body) {
        try {
            Class<?> listClass = Class.forName("com.tacz.guns.config.util.AmmoBlockConfigRead$BlockList");
            Constructor<?> constructor = listClass.getDeclaredConstructors()[0];
            constructor.setAccessible(true);
            Object pass = constructor.newInstance(passBlocks, passTags);
            Object destroy = constructor.newInstance(destroyBlocks, destroyTags);
            Class<?> config = Class.forName("com.tacz.guns.config.util.AmmoBlockConfigRead");
            Field passField = config.getDeclaredField("passThroughBlocks");
            Field destroyField = config.getDeclaredField("destroyBlocks");
            passField.setAccessible(true);
            destroyField.setAccessible(true);
            Object oldPass = passField.get(null);
            Object oldDestroy = destroyField.get(null);
            passField.set(null, pass);
            destroyField.set(null, destroy);
            try {
                body.run();
            } finally {
                passField.set(null, oldPass);
                destroyField.set(null, oldDestroy);
            }
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Could not configure TaCZ block lists for test", failure);
        }
    }

    private static final class AmmoBlockConfigReadForTests {
        private static boolean canDestroy(BlockState state) {
            return com.tacz.guns.config.util.AmmoBlockConfigRead.canDestroy(state);
        }
    }

    private record BlocksRoom(Map<BlockPos, BlockState> blocks) implements BlockGetter {
        @Override
        public BlockState getBlockState(BlockPos pos) {
            return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public int getHeight() {
            return 384;
        }

        @Override
        public int getMinBuildHeight() {
            return -64;
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private CombatSightCheck() {}
}
