package dev.craftov;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

final class RaidWildlife {
    private static final String HOME = "craftov_wildlife_home";
    private static final String FLEE_UNTIL = "craftov_wildlife_flee_until";
    private static final String BEAR_ATTACKER = "craftov_bear_attacker";
    private static final String BEAR_ANGER_UNTIL = "craftov_bear_anger_until";
    private static final String BEAR_SEEN_AT = "craftov_bear_seen_at";
    private static final String BEAR_RETURNING = "craftov_bear_returning";
    private static final int BEAR_RANGE = 42;
    private static final int LAND_HEARING = 30;
    private static final int WATER_HEARING = 14;

    private final List<WildlifeLayout.Group> pending;

    RaidWildlife(RaidDestination destination, RaidLayout.Layout layout, long seed) {
        pending = new ArrayList<>(WildlifeLayout.plan(destination, layout, seed));
    }

    void activate(ServerLevel level, RaidDestination destination, List<ServerPlayer> active) {
        var groups = pending.iterator();
        while (groups.hasNext()) {
            var group = groups.next();
            var anchor = group.anchor();
            if (active.stream().noneMatch(player -> player.distanceToSqr(Vec3.atCenterOf(anchor)) < 104 * 104)
                    || !level.isPositionEntityTicking(anchor)
                    || !level.isPositionEntityTicking(anchor.offset(-5, 0, -5))
                    || !level.isPositionEntityTicking(anchor.offset(-5, 0, 5))
                    || !level.isPositionEntityTicking(anchor.offset(5, 0, -5))
                    || !level.isPositionEntityTicking(anchor.offset(5, 0, 5))) continue;
            spawn(level, destination, group);
            groups.remove();
        }
    }

    private static void spawn(ServerLevel level, RaidDestination destination, WildlifeLayout.Group group) {
        int remaining = group.size();
        var placed = new ArrayList<BlockPos>();
        var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.withDefaultNamespace(group.species().name().toLowerCase(Locale.ROOT)));
        for (var pos : BlockPos.withinManhattan(group.anchor(), 5, 2, 5)) {
            if (!level.isPositionEntityTicking(pos) || !spawnable(level, group.species(), pos)
                    || placed.stream().anyMatch(other -> other.closerThan(pos, 1.8))) continue;
            if (!(type.create(level) instanceof Mob mob)) return;
            mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360, 0);
            if (!level.noCollision(mob)) continue;
            mob.getPersistentData().putLong(HOME, pos.asLong());
            mob.setPersistenceRequired();
            if (mob instanceof Rabbit rabbit) {
                rabbit.setVariant(destination == RaidDestination.SNOW
                        ? (remaining % 2 == 0 ? Rabbit.Variant.WHITE_SPLOTCHED : Rabbit.Variant.WHITE)
                        : (remaining % 2 == 0 ? Rabbit.Variant.BROWN : Rabbit.Variant.SALT));
            } else if (mob instanceof Fox fox && destination == RaidDestination.SNOW) {
                fox.setVariant(Fox.Type.SNOW);
            }
            if (level.addFreshEntity(mob)) {
                placed.add(pos.immutable());
                if (--remaining == 0) return;
            }
        }
    }

    private static boolean spawnable(ServerLevel level, WildlifeLayout.Species species, BlockPos pos) {
        if (species.aquatic()) {
            return level.getFluidState(pos).is(FluidTags.WATER) && level.getFluidState(pos.below()).is(FluidTags.WATER);
        }
        if (species == WildlifeLayout.Species.STRIDER) {
            return level.isEmptyBlock(pos) && level.getFluidState(pos.below()).is(FluidTags.LAVA);
        }
        return level.getFluidState(pos).isEmpty() && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    static boolean isWildlife(Entity entity) { return entity.getPersistentData().contains(HOME); }

    private static BlockPos home(Mob mob) { return BlockPos.of(mob.getPersistentData().getLong(HOME)); }

    static void configure(Mob mob) {
        int radius = 30;
        if (mob instanceof PolarBear) radius = mob.getPersistentData().hasUUID(BEAR_ATTACKER) ? BEAR_RANGE : 18;
        mob.restrictTo(home(mob), radius);
        if (mob instanceof Fox || mob instanceof PolarBear || mob.getType() == EntityType.CAT) {
            mob.targetSelector.removeAllGoals(goal -> true);
        }
        if (mob instanceof Fox) mob.setCanPickUpLoot(false);
        if (mob instanceof Goat) {
            mob.getBrain().setMemory(MemoryModuleType.RAM_COOLDOWN_TICKS, Integer.MAX_VALUE);
            mob.getBrain().eraseMemory(MemoryModuleType.RAM_TARGET);
        }
        if (mob instanceof PathfinderMob animal && mob.getType() != EntityType.STRIDER
                && !(mob instanceof PolarBear || mob instanceof Frog || mob instanceof Goat)
                && mob.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof GunfireFleeGoal)) {
            mob.goalSelector.addGoal(0, new GunfireFleeGoal(animal));
        }
    }

    static void gunfire(ServerLevel level, Vec3 point) { scare(level, point, LAND_HEARING, false); }

    static void waterImpact(ServerLevel level, Vec3 point) { scare(level, point, WATER_HEARING, true); }

    private static void scare(ServerLevel level, Vec3 point, int range, boolean aquatic) {
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(BlockPos.containing(point)).inflate(range),
                animal -> isWildlife(animal) && animal.isAlive() && animal.distanceToSqr(point) <= range * range)) {
            if (aquatic) {
                if (mob instanceof Squid squid) {
                    if (!startFleeing(squid)) continue;
                    var destination = swimAway(squid, point);
                    if (destination != null) {
                        var direction = destination.subtract(squid.position()).normalize().scale(0.40);
                        squid.setMovementVector((float) direction.x, (float) direction.y, (float) direction.z);
                    }
                } else if (mob.getType() == EntityType.SALMON) signalGoal(mob, point);
            } else if (mob instanceof Frog frog) {
                if (frog.isInWater() || !startFleeing(frog)) continue;
                var nearWater = BlockPos.findClosestMatch(frog.blockPosition(), 9, 3,
                        pos -> level.hasChunkAt(pos) && level.getFluidState(pos).is(FluidTags.WATER));
                if (nearWater.isPresent()) runTo(frog, Vec3.atCenterOf(nearWater.get()));
                else runTo(frog, LandRandomPos.getPosAway(frog, 10, 4, point));
            } else if (mob instanceof Goat goat) {
                if (startFleeing(goat)) runTo(goat, LandRandomPos.getPosAway(goat, 10, 4, point));
            } else if (mob.getType() != EntityType.SALMON) {
                signalGoal(mob, point);
            }
        }
    }

    private static boolean startFleeing(Mob mob) {
        var data = mob.getPersistentData();
        long now = mob.level().getGameTime();
        if (now < data.getLong(FLEE_UNTIL)) return false;
        data.putLong(FLEE_UNTIL, now + 36);
        return true;
    }

    private static void runTo(PathfinderMob mob, Vec3 destination) {
        if (destination == null) return;
        mob.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(destination, 1.8F, 0));
    }

    private static void signalGoal(Mob mob, Vec3 point) {
        for (var wrapped : mob.goalSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof GunfireFleeGoal goal) goal.signal(point);
        }
    }

    private static Vec3 swimAway(Mob mob, Vec3 point) {
        Vec3 away = mob.position().subtract(point).multiply(1, 0, 1).normalize();
        if (away.lengthSqr() < 0.1) away = new Vec3(1, 0, 0).yRot(mob.getRandom().nextFloat() * 6.28F);
        var level = mob.level();
        for (int length : new int[]{7, 4, 2}) {
            for (float angle : new float[]{0, 0.65F, -0.65F, 1.35F, -1.35F}) {
                Vec3 target = mob.position().add(away.yRot(angle).scale(length));
                for (int depth : new int[]{-1, 0}) {
                    BlockPos pos = BlockPos.containing(target.add(0, depth, 0));
                    if (level.hasChunkAt(pos) && level.getFluidState(pos).is(FluidTags.WATER)) return Vec3.atCenterOf(pos);
                }
            }
        }
        return null;
    }

    static void provoke(PolarBear bear, LivingEntity attacker) {
        if (!validTarget(bear, attacker)) return;
        var data = bear.getPersistentData();
        long now = bear.level().getGameTime();
        data.putUUID(BEAR_ATTACKER, attacker.getUUID());
        data.putLong(BEAR_ANGER_UNTIL, now + 360);
        data.putLong(BEAR_SEEN_AT, now);
        data.putBoolean(BEAR_RETURNING, true);
        bear.restrictTo(home(bear), BEAR_RANGE);
        bear.getNavigation().stop();
        bear.setTarget(attacker);
    }

    static void tickBear(ServerLevel level, PolarBear bear) {
        if ((level.getGameTime() + bear.getId()) % 5 != 0 || !bear.isAlive()) return;
        var data = bear.getPersistentData();
        long now = level.getGameTime();
        var home = home(bear);
        if (data.hasUUID(BEAR_ATTACKER)) {
            var entity = level.getEntity(data.getUUID(BEAR_ATTACKER));
            if (entity instanceof LivingEntity target && validTarget(bear, target)
                    && now < data.getLong(BEAR_ANGER_UNTIL) && bear.position().distanceToSqr(Vec3.atCenterOf(home)) < BEAR_RANGE * BEAR_RANGE) {
                if (bear.getSensing().hasLineOfSight(target)) data.putLong(BEAR_SEEN_AT, now);
                if (now - data.getLong(BEAR_SEEN_AT) < 120) {
                    if (bear.getTarget() != target) bear.setTarget(target);
                    return;
                }
            }
            data.remove(BEAR_ATTACKER);
            bear.stopBeingAngry();
            bear.restrictTo(home, 18);
            bear.getNavigation().stop();
        }
        if (data.getBoolean(BEAR_RETURNING)) {
            if (bear.distanceToSqr(Vec3.atBottomCenterOf(home)) <= 7 * 7) data.remove(BEAR_RETURNING);
            else if (bear.getNavigation().isDone()) bear.getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.05);
        }
    }

    private static boolean validTarget(PolarBear bear, LivingEntity target) {
        return target.isAlive() && target.level() == bear.level()
                && (target instanceof YardGunner || target instanceof ServerPlayer player
                        && !player.isCreative() && !player.isSpectator() && !Craftov.isDowned(player))
                && Vec3.atCenterOf(home(bear)).distanceToSqr(target.position()) < BEAR_RANGE * BEAR_RANGE;
    }

    static void drops(LivingDropsEvent event, Mob mob) {
        event.getDrops().clear();
        if (!event.isRecentlyHit() && !(event.getSource().getEntity() instanceof YardGunner)) return;
        var type = mob.getType();
        boolean cooked = mob.isOnFire();
        var random = mob.getRandom();
        if (type == EntityType.SHEEP) {
            drop(event, mob, cooked ? Items.COOKED_MUTTON : Items.MUTTON, 1);
            drop(event, mob, Items.WHITE_WOOL, 1);
        } else if (type == EntityType.COW) {
            drop(event, mob, cooked ? Items.COOKED_BEEF : Items.BEEF, 1);
            drop(event, mob, Items.LEATHER, 1);
        } else if (type == EntityType.PIG) {
            drop(event, mob, cooked ? Items.COOKED_PORKCHOP : Items.PORKCHOP, 1);
        } else if (type == EntityType.CHICKEN) {
            drop(event, mob, cooked ? Items.COOKED_CHICKEN : Items.CHICKEN, 1);
            drop(event, mob, Items.FEATHER, 1);
        } else if (type == EntityType.RABBIT) {
            drop(event, mob, cooked ? Items.COOKED_RABBIT : Items.RABBIT, 1);
            drop(event, mob, Items.RABBIT_HIDE, 1);
            if (random.nextInt(12) == 0) drop(event, mob, Items.RABBIT_FOOT, 1);
        } else if (type == EntityType.SALMON) {
            drop(event, mob, cooked ? Items.COOKED_SALMON : Items.SALMON, 1);
        } else if (type == EntityType.SQUID) {
            drop(event, mob, Items.INK_SAC, random.nextInt(1, 3));
        } else if (type == EntityType.GOAT) {
            drop(event, mob, cooked ? Items.COOKED_MUTTON : Items.MUTTON, 1);
        } else if (type == EntityType.STRIDER) {
            if (random.nextInt(3) == 0) drop(event, mob, Items.STRING, 1);
        } else if (type == EntityType.POLAR_BEAR) {
            drop(event, mob, cooked ? Items.COOKED_COD : Items.COD, random.nextInt(1, 3));
        }
    }

    private static void drop(LivingDropsEvent event, Mob mob, Item item, int count) {
        var drop = new ItemEntity(mob.level(), mob.getX(), mob.getY() + 0.3, mob.getZ(), new ItemStack(item, count));
        drop.setDefaultPickUpDelay();
        event.getDrops().add(drop);
    }

    private static final class GunfireFleeGoal extends Goal {
        private final PathfinderMob mob;
        private Vec3 threat;
        private Path escape;
        private long expires;

        GunfireFleeGoal(PathfinderMob mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        void signal(Vec3 point) {
            long now = mob.level().getGameTime();
            if (now < expires) return;
            threat = point;
            expires = now + 50;
            if (mob instanceof Fox fox) {
                fox.setSitting(false);
            }
        }

        @Override
        public boolean canUse() {
            if (threat == null || mob.level().getGameTime() >= expires) return false;
            Vec3 destination = mob.getType() == EntityType.SALMON ? swimAway(mob, threat)
                    : LandRandomPos.getPosAway(mob, 12, 3, threat);
            escape = destination == null ? null : mob.getNavigation().createPath(BlockPos.containing(destination), 0);
            return escape != null && escape.canReach();
        }

        @Override
        public void start() {
            threat = null;
            mob.getNavigation().moveTo(escape, 1.75);
        }

        @Override
        public boolean canContinueToUse() { return mob.level().getGameTime() < expires && !mob.getNavigation().isDone(); }

        @Override
        public void stop() { mob.getNavigation().stop(); }
    }
}
