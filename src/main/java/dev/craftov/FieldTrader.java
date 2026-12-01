package dev.craftov;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class FieldTrader extends WanderingTrader {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Craftov.ID);
    static final DeferredHolder<EntityType<?>, EntityType<FieldTrader>> TYPE = ENTITIES.register("field_trader",
            () -> EntityType.Builder.of(FieldTrader::new, MobCategory.MISC).sized(0.6F, 1.95F).fireImmune()
                    .clientTrackingRange(8).build("craftov:field_trader"));

    private FieldTrader(EntityType<? extends WanderingTrader> type, Level level) {
        super(type, level);
        setInvulnerable(true);
    }

    static void register(IEventBus bus) {
        ENTITIES.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) -> event.put(TYPE.get(), Mob.createMobAttributes().build()));
    }

    static FieldTrader create(ServerLevel level, TraderCamp camp, Manufacturing manufacturing, TeamData team, long seed) {
        var trader = TYPE.get().create(level);
        if (trader == null) throw new IllegalStateException("Could not create the field trader");
        var pos = camp.traderPosition();
        var front = camp.front();
        float yaw = Direction.getNearest(front.dx, 0, front.dz).toYRot();
        trader.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        TraderStock.addManufacturing(trader.getOffers(), manufacturing, team, seed);
        return trader;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new TradeWithPlayerGoal(this));
        goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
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
