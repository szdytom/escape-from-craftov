package dev.craftov;

import com.entropy.tacz_turrets.registry.EntityTypeRegistry;
import com.entropy.tacz_turrets.turret.TurretEntity;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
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

    static void placeBridge(ServerLevel level, RaidLayout.Layout layout, CinderBridge bridge) {
        var crossing = bridge.crossing();
        int center = (crossing.west().x() + crossing.east().x()) / 2;
        var loadout = Craftov.id(center == layout.terrain().river(crossing.west().z()) ? "bridge_uzi" : "bridge_vector");
        for (var mount : bridge.mounts(layout)) {
            BlockPos pos = mount.pos();
            var support = pos.relative(mount.support());
            if (!level.isEmptyBlock(pos)
                    || !level.getBlockState(support).isFaceSturdy(level, support, mount.support().getOpposite())) {
                throw new IllegalStateException("Invalid fortress sentry mount at " + pos);
            }
            var turret = EntityTypeRegistry.SENTRY.get().create(level);
            if (turret == null) throw new IllegalStateException("Could not create fortress sentry at " + pos);
            var origin = Vec3.atBottomCenterOf(pos);
            turret.moveTo(origin.x, origin.y, origin.z, mount.yaw(), 0);
            turret.setYHeadRot(mount.yaw());
            turret.setYBodyRot(mount.yaw());
            turret.setAttachFace(mount.support());
            turret.setLoadout(loadout);
            turret.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
            turret.setInfiniteAmmo(true);
            turret.setPersistenceRequired();
            if (turret.getGunStack().isEmpty() || !level.addFreshEntity(turret)) {
                throw new IllegalStateException("Could not deploy fortress sentry with " + loadout + " at " + pos);
            }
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
                                Map<ResourceLocation, Integer> durability) {
        var table = turret.getPersistentData().getBoolean(BLAST_BREACH) ? BLAST_SALVAGE : SALVAGE;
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

        var weapon = turret.getGunStack().copy();
        if (weapon.isEmpty()) {
            // Vanilla empties the equipment slot if another loadout already dropped the gun.
            weapon = event.getDrops().stream().map(ItemEntity::getItem)
                    .filter(stack -> IGun.getIGunOrNull(stack) != null)
                    .findFirst().orElse(ItemStack.EMPTY).copy();
        }
        var gun = IGun.getIGunOrNull(weapon);
        if (gun == null) return loot;

        gun.setCurrentAmmoCount(weapon, 0);
        gun.setBulletInBarrel(weapon, false);
        var random = turret.getRandom();
        var condition = GunDurability.condition(weapon, durability);
        if (condition != null) {
            int maximum = condition.maximum();
            int remaining = random.nextIntBetweenInclusive(Math.ceilDiv(maximum, 2), maximum * 3 / 4);
            GunDurability.set(weapon, new GunDurability.Condition(maximum, remaining));
        }
        loot.add(weapon);
        TimelessAPI.getCommonGunIndex(gun.getGunId(weapon)).ifPresent(index -> loot.add(AmmoItemBuilder.create()
                .setId(index.getGunData().getAmmoId()).setCount(random.nextIntBetweenInclusive(18, 24)).build()));
        return loot;
    }

    private static ResourceKey<LootTable> lootTable(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, Craftov.id(path));
    }

    private RaidSentries() {}
}
