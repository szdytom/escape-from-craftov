package dev.craftov.mixin;

import dev.craftov.Craftov;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(FishingHook.class)
abstract class FishingHookMixin extends Projectile {
    protected FishingHookMixin(EntityType<? extends Projectile> type, Level level) {
        super(type, level);
    }

    @Override
    public boolean fireImmune() {
        return super.fireImmune() || craftov$lavaFishing();
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/material/FluidState;is(Lnet/minecraft/tags/TagKey;)Z"), require = 2)
    private boolean craftov$allowBobbingInLava(FluidState fluid, TagKey<Fluid> tag) {
        return fluid.is(tag) || fluid.is(FluidTags.LAVA) && craftov$lavaFishing();
    }

    @Redirect(method = "catchingFish", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/world/level/block/Block;)Z"))
    private boolean craftov$showApproachInLava(BlockState state, Block block) {
        return state.is(block) || state.is(Blocks.LAVA) && craftov$lavaFishing();
    }

    @ModifyArg(method = "catchingFish", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"),
            index = 0)
    private ParticleOptions craftov$lavaParticles(ParticleOptions particles) {
        return craftov$lavaFishing() ? ParticleTypes.FLAME : particles;
    }

    @Redirect(method = "retrieve", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"))
    private ObjectArrayList<ItemStack> craftov$rollRaidFishingLoot(LootTable vanilla, LootParams params) {
        var loot = Craftov.fishingDrops((FishingHook) (Object) this, params.getLuck());
        return loot == null ? vanilla.getRandomItems(params) : new ObjectArrayList<>(loot);
    }

    @Redirect(method = "retrieve", at = @At(value = "INVOKE", ordinal = 0, target =
            "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean craftov$landLavaCatch(Level level, Entity item) {
        if (craftov$lavaFishing() && getOwner() instanceof Player player) {
            // The default spawn point is inside the fluid. Land the catch beside the angler.
            item.setPos(player.getX(), player.getY() + 0.35, player.getZ());
            item.setDeltaMovement(Vec3.ZERO);
        }
        return level.addFreshEntity(item);
    }

    @Redirect(method = "retrieve", at = @At(value = "INVOKE", ordinal = 1, target =
            "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean craftov$skipFishingExperience(Level level, Entity entity) {
        return !(entity instanceof ExperienceOrb) && level.addFreshEntity(entity);
    }

    @Unique
    private boolean craftov$lavaFishing() {
        return Craftov.lavaFishing((FishingHook) (Object) this);
    }
}
