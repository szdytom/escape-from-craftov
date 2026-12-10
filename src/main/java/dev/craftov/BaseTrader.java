package dev.craftov;

import dev.tradeui.TradeUi;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class BaseTrader extends Villager {
    private static final UUID ID = UUID.nameUUIDFromBytes("craftov:base_trader".getBytes(StandardCharsets.UTF_8));
    private static final String TAG = "craftov_base_trader";
    private static final double WALK_SPEED = 0.35;
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Craftov.ID);
    static final DeferredHolder<EntityType<?>, EntityType<BaseTrader>> TYPE = ENTITIES.register("base_trader",
            () -> EntityType.Builder.of(BaseTrader::new, MobCategory.MISC).sized(0.6F, 1.95F).eyeHeight(1.62F)
                    .clientTrackingRange(10).build("craftov:base_trader"));

    private final LinkedHashMap<ServerPlayer, AbstractContainerMenu> customers = new LinkedHashMap<>();
    private BoundingBox floor;
    private BlockPos counter;
    private float counterYaw;
    private long nextStrollAt;
    private long nextReturnAt;

    private BaseTrader(EntityType<? extends Villager> type, Level level) {
        super(type, level);
    }

    static void register(IEventBus bus) {
        ENTITIES.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) -> event.put(TYPE.get(), Villager.createAttributes().build()));
    }

    static boolean isTrader(Entity entity) {
        return entity instanceof Villager && entity.getUUID().equals(ID) && entity.getTags().contains(TAG);
    }

    static void maintain(ServerLevel level, RaidConfig.Base base) {
        var existing = level.getEntity(ID);
        if (existing instanceof BaseTrader trader && isTrader(trader)) {
            if (trader.floor == null) trader.configure(base, BaseLayout.traderFloor(base));
            if (!trader.floor.isInside(trader.blockPosition()) || trader.isPassenger()) trader.moveBehindCounter();
            return;
        }
        if (existing != null && (!isTrader(existing) || !level.areEntitiesLoaded(existing.chunkPosition().toLong()))) return;
        var floor = BaseLayout.traderFloor(base);
        if (existing == null) {
            // A saved trader can be in any of the room's chunks while their entities are still loading.
            var first = new ChunkPos(new BlockPos(floor.minX(), floor.minY(), floor.minZ()));
            var last = new ChunkPos(new BlockPos(floor.maxX(), floor.minY(), floor.maxZ()));
            for (int x = first.x; x <= last.x; x++) {
                for (int z = first.z; z <= last.z; z++) {
                    if (!level.areEntitiesLoaded(ChunkPos.asLong(x, z))) return;
                }
            }
        }
        var trader = TYPE.get().create(level);
        if (trader == null) return;
        if (existing != null) {
            trader.restoreFrom(existing);
            existing.discard();
        } else {
            trader.setUUID(ID);
            trader.addTag(TAG);
            trader.setInvulnerable(true);
            trader.setPersistenceRequired();
            trader.setCustomName(Component.translatable("shop.craftov.title"));
            trader.setCustomNameVisible(true);
        }
        trader.configure(base, floor);
        trader.moveBehindCounter();
        level.tryAddFreshEntityWithPassengers(trader);
    }

    static void openShop(Entity trader, ServerPlayer player, BaseShop shop, Predicate<ServerPlayer> access) {
        if (TradeUi.open(player, shop, access) && trader instanceof BaseTrader merchant) {
            merchant.customers.putLast(player, player.containerMenu);
            merchant.getNavigation().stop();
        }
    }

    private void configure(RaidConfig.Base base, BoundingBox floor) {
        this.floor = floor;
        counter = base.trader();
        counterYaw = BaseLayout.redesigned(base) && floor.minX() != floor.maxX() ? Direction.EAST.toYRot() : 0;
        setNoAi(false);
        setCanPickUpLoot(false);
        waitAtCounter();
    }

    private void moveBehindCounter() {
        stopRiding();
        getNavigation().stop();
        var position = Vec3.atBottomCenterOf(counter);
        moveTo(position.x, position.y, position.z, counterYaw, 0);
        setDeltaMovement(Vec3.ZERO);
        waitAtCounter();
    }

    private void waitAtCounter() {
        nextStrollAt = level().getGameTime() + random.nextIntBetweenInclusive(480, 800);
    }

    @Override
    protected void customServerAiStep() {
        // The base trader follows the shop schedule instead of the village Brain.
        customers.entrySet().removeIf(entry -> entry.getKey().containerMenu != entry.getValue()
                || !entry.getValue().stillValid(entry.getKey()));
        if (floor == null || !customers.isEmpty() || getNavigation().isInProgress() || !onGround()) return;

        long now = level().getGameTime();
        if (!blockPosition().equals(counter)) {
            if (now >= nextReturnAt) {
                nextReturnAt = now + 20;
                if (walkTo(counter)) waitAtCounter();
            }
            return;
        }

        setYRot(Mth.approachDegrees(getYRot(), counterYaw, getHeadRotSpeed()));
        setYHeadRot(getYRot());
        if (now < nextStrollAt || floor.minX() == floor.maxX() && floor.minZ() == floor.maxZ()) return;
        waitAtCounter();
        for (int attempt = 0; attempt < 6; attempt++) {
            var destination = new BlockPos(random.nextIntBetweenInclusive(floor.minX(), floor.maxX()), floor.minY(),
                    random.nextIntBetweenInclusive(floor.minZ(), floor.maxZ()));
            if (destination.distManhattan(counter) >= 2 && walkTo(destination)) {
                nextReturnAt = now + 40;
                return;
            }
        }
    }

    private boolean walkTo(BlockPos pos) {
        var path = getNavigation().createPath(Set.of(pos), 0);
        return path != null && getNavigation().moveTo(path, WALK_SPEED);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new RoomNavigation(this, level, () -> customers.isEmpty() ? floor : null);
    }

    @Override
    protected float tickHeadTurn(float yaw, float animation) {
        var customer = customers.lastEntry();
        if (customer != null) {
            lookAt(customer.getKey(), getHeadRotSpeed(), getMaxHeadXRot());
            setYHeadRot(getYRot());
        }
        setYBodyRot(getYRot());
        return animation;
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

    static void updateOldCounters(ServerLevel level, RaidConfig.Base base) {
        BlockPos armory = base.stations().get(RaidConfig.Station.ARMORER);
        if (level.getBlockState(armory).is(Blocks.SMITHING_TABLE)) {
            level.setBlockAndUpdate(armory, Blocks.SPRUCE_SLAB.defaultBlockState()
                    .setValue(SlabBlock.TYPE, SlabType.TOP));
        }
        if (level.getBlockEntity(armory.above(2)) instanceof SignBlockEntity sign
                && sign.getFrontText().getMessage(1, false).getString().equals("ARMORY")) {
            level.removeBlock(armory.above(2), false);
        }
        BlockPos supply = base.stations().get(RaidConfig.Station.QUARTERMASTER);
        if (level.getBlockState(supply).is(Blocks.CARTOGRAPHY_TABLE)) {
            level.removeBlock(supply, false);
        }
        if (level.getBlockEntity(supply.above(2)) instanceof SignBlockEntity sign
                && sign.getFrontText().getMessage(1, false).getString().equals("SUPPLY")) {
            sign.updateText(front -> front.setMessage(1, Component.translatable("shop.craftov.title"))
                    .setMessage(2, Component.empty()), true);
        }
    }
}
