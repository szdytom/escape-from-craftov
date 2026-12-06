package dev.craftov;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class FieldTrader extends WanderingTrader {
    private static final String TENT_FLOOR = "TentFloor";
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Craftov.ID);
    static final DeferredHolder<EntityType<?>, EntityType<FieldTrader>> TYPE = ENTITIES.register("field_trader",
            () -> EntityType.Builder.of(FieldTrader::new, MobCategory.MISC).sized(0.6F, 1.95F).fireImmune()
                    .clientTrackingRange(8).build("craftov:field_trader"));
    private BoundingBox tentFloor;

    private FieldTrader(EntityType<? extends WanderingTrader> type, Level level) {
        super(type, level);
        setInvulnerable(true);
    }

    static void register(IEventBus bus) {
        ENTITIES.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) -> event.put(TYPE.get(), Mob.createMobAttributes()
                .add(Attributes.JUMP_STRENGTH, 0).build()));
    }

    static FieldTrader create(ServerLevel level, TraderCamp camp, Manufacturing manufacturing, TeamData team, long seed) {
        var trader = TYPE.get().create(level);
        if (trader == null) throw new IllegalStateException("Could not create the field trader");
        var pos = camp.traderPosition();
        var front = camp.front();
        float yaw = Direction.getNearest(front.dx, 0, front.dz).toYRot();
        trader.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        trader.tentFloor = camp.tentFloor();
        TraderStock.addManufacturing(trader.getOffers(), manufacturing, team, seed);
        return trader;
    }

    static FieldTrader snow(ServerLevel level, BlockPos pos, TeamData team, long seed, int squad) {
        var trader = TYPE.get().create(level);
        if (trader == null) throw new IllegalStateException("Could not create the Frostfield trader");
        trader.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        trader.offers = TraderStock.snow(team, seed, squad);
        return trader;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new TradeWithPlayerGoal(this));
        goalSelector.addGoal(1, new RandomStrollGoal(this, 0.35, RandomStrollGoal.DEFAULT_INTERVAL, false) {
            @Override
            protected Vec3 getPosition() {
                if (tentFloor == null || isTrading()) return null;
                for (int attempt = 0; attempt < 6; attempt++) {
                    var pos = new BlockPos(
                            random.nextIntBetweenInclusive(tentFloor.minX(), tentFloor.maxX()), tentFloor.minY(),
                            random.nextIntBetweenInclusive(tentFloor.minZ(), tentFloor.maxZ()));
                    if (!pos.equals(blockPosition()) && level().isEmptyBlock(pos) && level().isEmptyBlock(pos.above())) {
                        return Vec3.atBottomCenterOf(pos);
                    }
                }
                return null;
            }

            @Override
            public boolean canContinueToUse() {
                return !isTrading() && super.canContinueToUse();
            }
        });
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            public boolean canCutCorner(PathType type) {
                return false;
            }

            @Override
            protected Path createPath(Set<BlockPos> targets, int padding, boolean above, int reach, float range) {
                if (tentFloor == null || isTrading()) return null;
                // Require an exact destination and keep even recalculated paths on the tent floor.
                var path = super.createPath(targets, padding, above, 0, range);
                if (path == null || !path.canReach()) return null;
                for (int i = 0; i < path.getNodeCount(); i++) {
                    if (!tentFloor.isInside(path.getNodePos(i))) return null;
                }
                return path;
            }
        };
    }

    @Override
    protected float tickHeadTurn(float yaw, float animation) {
        var customer = getTradingPlayer();
        if (customer != null) {
            lookAt(customer, getHeadRotSpeed(), getMaxHeadXRot());
            setYHeadRot(getYRot());
        }
        // Clients get the yaw through entity tracking, while the customer is known only on the server.
        setYBodyRot(getYRot());
        return animation;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (tentFloor != null) {
            BoundingBox.CODEC.encodeStart(NbtOps.INSTANCE, tentFloor).result()
                    .ifPresent(value -> tag.put(TENT_FLOOR, value));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        tentFloor = tag.contains(TENT_FLOOR) ? BoundingBox.CODEC.parse(NbtOps.INSTANCE, tag.get(TENT_FLOOR))
                .result().orElse(null) : null;
    }

    @Override
    protected void updateTrades() {
        offers.addAll(TraderStock.create(random));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }
}
