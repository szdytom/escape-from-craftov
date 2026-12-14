package dev.craftov;

import com.entropy.tacz_turrets.registry.EntityTypeRegistry;
import com.entropy.tacz_turrets.turret.TurretEntity;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

final class RaidSentries {
    private static final String BLAST_BREACH = "craftov_sentry_blast_breach";
    private static final ResourceKey<LootTable> SALVAGE = lootTable("sentry/salvage");
    private static final ResourceKey<LootTable> BLAST_SALVAGE = lootTable("sentry/blast_salvage");
    private static final ResourceKey<LootTable> WALL_SALVAGE = lootTable("sentry/snow_wall");

    static void placeArmory(ServerLevel level, RaidConfig.District district, RaidLayout.Building armory) {
        var module = district.modules().get(armory.role()).get(armory.variant());
        var rotation = ArenaWorld.rotation(armory.front());
        var bounds = armory.bounds();
        var loadout = Craftov.id("building_uzi");
        for (var mount : module.sentryMounts()) {
            var offset = mount.offset();
            var pos = ArenaWorld.at(armory, offset.getX(), offset.getY(), offset.getZ());
            var facing = rotation.rotate(mount.facing());
            place(level, pos, Direction.UP, facing.toYRot(), loadout,
                    turret -> CinderSentries.configure(turret, CinderSentries.Tier.FREIGHT, facing, bounds));
        }
    }

    static void placeBridge(ServerLevel level, RaidLayout.Layout layout, CinderBridge bridge) {
        var loadout = Craftov.id(bridge.deep(layout) ? "bridge_vector" : "bridge_uzi");
        for (var mount : bridge.mounts(layout)) {
            var lane = bridge.fireLane(layout, mount);
            place(level, mount.pos(), mount.support(), mount.facing().toYRot(), loadout,
                    turret -> SentryFire.configureBridge(turret, lane));
        }
    }

    static boolean canMount(ServerLevel level, BlockPos pos, Direction face) {
        var support = pos.relative(face);
        return level.isEmptyBlock(pos) && Block.isFaceFull(level.getBlockState(support).getCollisionShape(level, support),
                face.getOpposite());
    }

    static void place(ServerLevel level, BlockPos pos, Direction face, float yaw, ResourceLocation loadout,
                      Consumer<TurretEntity> configure) {
        if (!canMount(level, pos, face)) throw new IllegalStateException("Invalid sentry mount at " + pos);
        var turret = EntityTypeRegistry.SENTRY.get().create(level);
        if (turret == null) throw new IllegalStateException("Could not create sentry at " + pos);
        var origin = Vec3.atBottomCenterOf(pos);
        turret.moveTo(origin.x, origin.y, origin.z, yaw, 0);
        turret.setYHeadRot(yaw);
        turret.setYBodyRot(yaw);
        turret.setAttachFace(face);
        turret.setLoadout(loadout);
        turret.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
        turret.setInfiniteAmmo(true);
        turret.setPersistenceRequired();
        configure.accept(turret);
        if (Craftov.npcHealthScale() != 1.0) {
            int health = Math.max(1, (int) Math.round(turret.getMaxHealth() * Craftov.npcHealthScale()));
            turret.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
            turret.setHealth(health);
        }
        if (turret.getGunStack().isEmpty()) {
            throw new IllegalStateException("Sentry loadout " + loadout + " has no gun at " + pos);
        }
        if (!Craftov.addArenaPlacement(level, turret)) {
            throw new IllegalStateException("Could not deploy sentry with " + loadout + " at " + pos);
        }
    }

    static void registerCapabilities(RegisterCapabilitiesEvent event) {
        // TACZ Turrets 4.6.0 registers its ammo inventory capability only for the player turret.
        event.registerEntity(Capabilities.ItemHandler.ENTITY, EntityTypeRegistry.SENTRY.get(),
                (turret, side) -> turret.getInventory());
    }

    static void breach(TurretEntity turret) {
        var data = turret.getPersistentData();
        data.putBoolean(BLAST_BREACH, true);
        try {
            turret.kill();
        } finally {
            data.remove(BLAST_BREACH);
        }
    }

    static List<ItemStack> loot(ServerLevel level, TurretEntity turret, LivingDropsEvent event,
                                RaidConfig.Rules rules) {
        var table = CinderSentries.wallSalvage(turret) ? WALL_SALVAGE
                : turret.getPersistentData().getBoolean(BLAST_BREACH) ? BLAST_SALVAGE : SALVAGE;
        var source = event.getSource();
        var context = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, turret)
                .withParameter(LootContextParams.ORIGIN, turret.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, source)
                .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, source.getEntity())
                .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, source.getDirectEntity())
                .create(LootContextParamSets.ENTITY);
        var loot = new ArrayList<ItemStack>(level.getServer().reloadableRegistries().getLootTable(table)
                .getRandomItems(context));
        if (CinderSentries.wallSalvage(turret)) return loot;

        var weapon = turret.getGunStack().copy();
        if (weapon.isEmpty()) {
            // Vanilla empties the equipment slot if another loadout already dropped the gun.
            weapon = event.getDrops().stream().map(ItemEntity::getItem)
                    .filter(stack -> IGun.getIGunOrNull(stack) != null)
                    .findFirst().orElse(ItemStack.EMPTY).copy();
        }
        var gun = IGun.getIGunOrNull(weapon);
        if (gun == null) return loot;

        var random = turret.getRandom();
        if (CinderSentries.lightSnowSalvage(turret)) {
            TimelessAPI.getCommonGunIndex(gun.getGunId(weapon)).ifPresent(index -> rules.addLoot(loot,
                    new RaidConfig.Stack(RaidConfig.Kind.AMMO, index.getGunData().getAmmoId(),
                            random.nextIntBetweenInclusive(6, 12)).create()));
            return loot;
        }
        if (CinderSentries.rocket(turret) && CinderSentries.rockets(turret) == 0) {
            gun.setCurrentAmmoCount(weapon, 0);
            gun.setBulletInBarrel(weapon, false);
        }
        var condition = GunDurability.condition(weapon, rules.gunDurability());
        if (condition != null) {
            int maximum = condition.maximum();
            int remaining = random.nextIntBetweenInclusive(Math.ceilDiv(maximum, 2), maximum * 3 / 4);
            GunDurability.set(weapon, new GunDurability.Condition(maximum, remaining));
        }
        loot.add(weapon);
        var index = TimelessAPI.getCommonGunIndex(gun.getGunId(weapon));
        if (index.isPresent()) {
            var data = index.get().getGunData();
            int budget = CinderSentries.rocket(turret) ? CinderSentries.rockets(turret)
                    : RaidConfig.sentryAmmoBudget(data.getAmmoAmount(), random);
            rules.addLoot(loot, RaidConfig.looseGunAmmo(weapon, data.getAmmoId(), budget));
        }
        return loot;
    }

    private static ResourceKey<LootTable> lootTable(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, Craftov.id(path));
    }

    private RaidSentries() {}
}
