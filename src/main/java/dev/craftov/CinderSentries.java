package dev.craftov;

import com.entropy.tacz_turrets.turret.TurretEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class CinderSentries {
    private static final String DEFENSE = "craftov_cinder_building_sentry";
    private static final double SECTOR_COS = Math.cos(Math.toRadians(55));
    private static final Tier[] TIERS = Tier.values();

    record Mount(BlockPos offset, Direction facing) {}

    enum Tier {
        FREIGHT(10, 12, 24, 1.0, List.of("building_uzi", "building_mp5")),
        BONDED(13, 15, 30, 1.35, List.of("building_vector", "building_g36k")),
        CITADEL(15, 17, 30, 1.35, List.of("building_m4"));

        final double farDps;
        final double nearDps;
        final int range;
        final double reloadSpeed;
        final List<String> loadouts;

        Tier(double farDps, double nearDps, int range, double reloadSpeed, List<String> loadouts) {
            this.farDps = farDps;
            this.nearDps = nearDps;
            this.range = range;
            this.reloadSpeed = reloadSpeed;
            this.loadouts = loadouts;
        }

        static Tier forRole(RaidLayout.Role role) {
            return switch (role) {
                case FREIGHT -> FREIGHT;
                case BONDED -> BONDED;
                case HIGH -> CITADEL;
                default -> null;
            };
        }
    }

    static void place(ServerLevel level, RaidConfig.District district, RaidLayout.Layout layout, long seed) {
        var choices = new Random(seed ^ 0x43a835abd4375327L);
        for (var building : layout.buildings()) {
            var tier = Tier.forRole(building.role());
            if (tier == null) continue;
            var random = new Random(choices.nextLong());
            if (tier != Tier.CITADEL && !random.nextBoolean()) continue;

            var module = district.modules().get(building.role()).get(building.variant());
            if (module.sentryMounts().isEmpty()) continue;
            var rotation = ArenaWorld.rotation(building.front());
            var mounts = new ArrayList<Mount>();
            for (var mount : module.sentryMounts()) {
                var offset = mount.offset();
                var pos = ArenaWorld.at(building, offset.getX(), offset.getY(), offset.getZ());
                if (RaidSentries.canMount(level, pos, Direction.UP)) {
                    mounts.add(new Mount(pos, rotation.rotate(mount.facing())));
                }
            }
            if (mounts.isEmpty()) {
                throw new IllegalStateException("No usable sentry mounts in " + module.structure() + " at " + building.door());
            }

            var mount = mounts.get(random.nextInt(mounts.size()));
            var loadout = Craftov.id(tier.loadouts.get(random.nextInt(tier.loadouts.size())));
            var bounds = tier == Tier.CITADEL
                    ? RaidLayout.Rect.between(building.at(0, 0),
                            building.at(building.size().width() - 1, building.size().depth() / 2))
                    : building.bounds();
            var defense = new CompoundTag();
            defense.putByte("Tier", (byte) tier.ordinal());
            defense.putByte("Facing", (byte) mount.facing().get2DDataValue());
            defense.putIntArray("Bounds", new int[] {bounds.minX(), bounds.minZ(), bounds.maxX(), bounds.maxZ()});
            RaidSentries.place(level, mount.offset(), Direction.UP, mount.facing().toYRot(), loadout,
                    turret -> turret.getPersistentData().put(DEFENSE, defense));
        }
    }

    public static boolean isBuildingSentry(TurretEntity turret) {
        return turret.getPersistentData().contains(DEFENSE);
    }

    static Tier tier(TurretEntity turret) {
        if (!isBuildingSentry(turret)) return null;
        int index = turret.getPersistentData().getCompound(DEFENSE).getByte("Tier");
        return index >= 0 && index < TIERS.length ? TIERS[index] : Tier.FREIGHT;
    }

    public static double reloadSpeed(TurretEntity turret) {
        var tier = tier(turret);
        return tier == null ? 1.0 : tier.reloadSpeed;
    }

    public static boolean permitsTarget(TurretEntity turret, LivingEntity target) {
        if (!isBuildingSentry(turret)) return true;
        if (!(target instanceof Player) || turret.getAttachFace() != Direction.UP) return false;

        var defense = turret.getPersistentData().getCompound(DEFENSE);
        int[] bounds = defense.getIntArray("Bounds");
        double x = target.getX();
        double z = target.getZ();
        if (bounds.length != 4 || x < bounds[0] || z < bounds[1] || x >= bounds[2] || z >= bounds[3]) return false;

        double dx = x - turret.getX();
        double dz = z - turret.getZ();
        var facing = Direction.from2DDataValue(defense.getByte("Facing"));
        return dx * facing.getStepX() + dz * facing.getStepZ() >= Math.hypot(dx, dz) * SECTOR_COS;
    }

    private CinderSentries() {}
}
