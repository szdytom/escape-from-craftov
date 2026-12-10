package dev.searchablecrates;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

public final class LootBag extends Entity {
    public static final int LARGE_CAPACITY = 54;
    private static final EntityDataAccessor<Boolean> SEARCHED =
            SynchedEntityData.defineId(LootBag.class, EntityDataSerializers.BOOLEAN);
    private SearchContents search = createSearch(LootCrate.CAPACITY);

    LootBag(EntityType<? extends LootBag> type, Level level) {
        super(type, level);
        setInvulnerable(true);
    }

    static boolean spawn(ServerLevel level, Vec3 position, float yaw, Component title, List<ItemStack> stacks) {
        var contents = stacks.stream().filter(stack -> !stack.isEmpty()).toList();
        if (contents.isEmpty()) return true;
        if (contents.size() > LARGE_CAPACITY || contents.stream().anyMatch(stack -> stack.getCount() > stack.getMaxStackSize())) {
            return false;
        }
        var bag = new LootBag(SearchableCrates.LOOT_BAG.get(), level);
        bag.setYRot(yaw);
        bag.setCustomName(title);
        if (contents.size() > LootCrate.CAPACITY) bag.search = bag.createSearch(LARGE_CAPACITY);
        bag.search.replace(contents);

        double width = bag.getBbWidth();
        double height = bag.getBbHeight();
        double halfHeight = height / 2;
        Vec3 center = position.add(0, halfHeight + 0.125, 0);
        var nearby = AABB.ofSize(center, 1.25, 1.5, 1.25);
        var free = level.findFreePosition(bag, Shapes.create(nearby), center, width, height, width)
                // The wider bag may have to settle just outside an open doorway.
                .or(() -> level.findFreePosition(bag, Shapes.create(nearby.inflate(0.5, 0, 0.5)),
                        center, width, height, width));
        if (free.isEmpty()) return false;
        bag.setPos(free.get().subtract(0, halfHeight, 0));
        return level.addFreshEntity(bag);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SEARCHED, false);
    }

    private SearchContents createSearch(int capacity) {
        return new SearchContents(capacity, () -> entityData.set(SEARCHED, true));
    }

    boolean hasSearchedLoot() {
        return entityData.get(SEARCHED);
    }

    @Override
    public boolean isPickable() {
        return isAlive();
    }

    @Override
    public boolean canCollideWith(Entity other) {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (search.items.isEmpty() && level.players().stream().noneMatch(
                player -> player.containerMenu instanceof CrateMenu menu && menu.isViewing(search))) {
            discard();
            return;
        }

        applyGravity();
        move(MoverType.SELF, getDeltaMovement().add(separation(level)));
        setDeltaMovement(getDeltaMovement().multiply(0.4, onGround() ? 0 : 0.98, 0.4));
    }

    private Vec3 separation(ServerLevel level) {
        Vec3 push = Vec3.ZERO;
        for (var other : level.getEntitiesOfClass(LootBag.class, getBoundingBox(), bag -> bag != this)) {
            Vec3 away = new Vec3(getX() - other.getX(), 0, getZ() - other.getZ());
            if (away.horizontalDistanceSqr() < 1e-6) {
                int first = Math.min(getId(), other.getId());
                int second = Math.max(getId(), other.getId());
                double angle = Math.floorMod(31 * first + second, 16) * Math.PI / 8;
                double sign = getId() < other.getId() ? 1 : -1;
                away = new Vec3(sign * Math.cos(angle), 0, sign * Math.sin(angle));
            }
            push = push.add(away.normalize().scale(0.065));
        }
        if (push.horizontalDistanceSqr() > 0.0144) push = push.normalize().scale(0.12);
        AABB bounds = getBoundingBox();
        if (push.horizontalDistanceSqr() < 1e-6 || level.noCollision(this, bounds.move(push))) return push;

        // In a narrow doorway the direct push can run into the wall on both sides.
        Vec3 alongWall = new Vec3(-push.z, 0, push.x);
        if (level.noCollision(this, bounds.move(alongWall))) return alongWall;
        alongWall = alongWall.reverse();
        return level.noCollision(this, bounds.move(alongWall)) ? alongWall : push;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer && canOpen(serverPlayer) && player.hasLineOfSight(this)) {
            CrateMenu.open(serverPlayer, search, SearchContents.DEFAULT_SEARCH_TICKS, this::canOpen, getDisplayName(), true);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private boolean canOpen(ServerPlayer player) {
        return isAlive() && player.isAlive() && !player.isSpectator() && player.level() == level()
                && player.canInteractWithEntity(getBoundingBox(), 0);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        int capacity = tag.getBoolean("Large") ? LARGE_CAPACITY : LootCrate.CAPACITY;
        search = createSearch(capacity);
        search.load(tag, registryAccess());
        // Bags saved before the beam marker stored their completed searches as RevealedSlots.
        entityData.set(SEARCHED, tag.contains("Searched", Tag.TAG_BYTE) ? tag.getBoolean("Searched") : search.revealed > 0);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putBoolean("Large", search.items.getContainerSize() == LARGE_CAPACITY);
        tag.putBoolean("Searched", hasSearchedLoot());
        search.save(tag, registryAccess());
    }
}
