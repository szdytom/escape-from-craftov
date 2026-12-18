package dev.craftov;

import com.entropy.tacz_turrets.turret.TurretEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

public final class CinderSentries {
    private static final String DEFENSE = "craftov_cinder_building_sentry";
    private static final double SECTOR_COS = Math.cos(Math.toRadians(55));
    private static final Tier[] TIERS = Tier.values();

    record Mount(BlockPos offset, Direction facing) {}

    enum Tier {
        FREIGHT(10, 12, 24, 1.0, List.of("building_uzi", "building_mp5")),
        BONDED(13, 15, 30, 1.35, List.of("building_vector", "building_g36k")),
        CITADEL(15, 17, 30, 1.35, List.of("building_m4")),
        SNOW_PATROL(8, 10, 24, 1.0, List.of("snow_mp5")),
        SNOW_SUPPLY(13, 16, 30, 1.2, List.of("snow_mk18")),
        SNOW_RESEARCH(15, 19, 30, 1.35, List.of("snow_qbz")),
        SNOW_ELITE(15, 19, 30, 1.35, List.of("snow_pkm")),
        SNOW_WALL(6, 9, 25, 1.0, List.of("snow_wall")),
        SNOW_GATE(9, 12, 24, 1.0, List.of("snow_gate")),
        SNOW_MACHINE_GUN(14, 18, 30, 0.95, List.of("snow_pkm")),
        SNOW_ROCKET(0, 0, 24, 1.0, List.of("snow_rpg")),
        SNOW_STAIR(4, 6, 32, 1.4, List.of("snow_stair"));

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
            RaidSentries.place(level, mount.offset(), Direction.UP, mount.facing().toYRot(), loadout,
                    turret -> configure(turret, tier, mount.facing(), bounds));
        }
    }

    static void configure(TurretEntity turret, Tier tier, Direction facing, RaidLayout.Rect bounds) {
        var defense = new CompoundTag();
        defense.putByte("Tier", (byte) tier.ordinal());
        defense.putByte("Facing", (byte) facing.get2DDataValue());
        defense.putIntArray("Bounds", new int[] {bounds.minX(), bounds.minZ(), bounds.maxX(), bounds.maxZ()});
        turret.getPersistentData().put(DEFENSE, defense);
        if (tier.ordinal() < Tier.SNOW_PATROL.ordinal()) return;
        var maximum = turret.getAttribute(Attributes.MAX_HEALTH);
        maximum.setBaseValue(snowHealth(turret, maximum.getBaseValue()));
        turret.setHealth(turret.getMaxHealth());
        if (tier == Tier.SNOW_ROCKET) turret.getPersistentData().putInt("craftov_rockets", 3);
    }

    public static double snowHealth(TurretEntity turret, double defaultHealth) {
        var tier = tier(turret);
        if (tier == null) return defaultHealth;
        return switch (tier) {
            case SNOW_PATROL -> 54;
            case SNOW_SUPPLY -> 88;
            case SNOW_RESEARCH -> 108;
            case SNOW_ELITE -> 200;
            case SNOW_WALL -> 54;
            case SNOW_GATE -> 76;
            case SNOW_MACHINE_GUN -> 128;
            case SNOW_ROCKET -> 84;
            case SNOW_STAIR -> 76;
            default -> defaultHealth;
        };
    }

    static void configureWall(TurretEntity turret, Tier tier, Direction facing, SnowWallSentries.Lane lane) {
        configure(turret, tier, facing, RaidLayout.Rect.between(
                new RaidLayout.Point(turret.getBlockX(), turret.getBlockZ()),
                new RaidLayout.Point(turret.getBlockX(), turret.getBlockZ())).expand(tier.range));
        var defense = turret.getPersistentData().getCompound(DEFENSE);
        defense.put("Lane", lane.save());
    }

    static void configureStair(TurretEntity turret, SnowMetro.StairDefense stair) {
        var position = stair.sentry();
        var anchor = new RaidLayout.Point(position.getX(), position.getZ());
        configure(turret, Tier.SNOW_STAIR, stair.facing(), RaidLayout.Rect.between(anchor, anchor).expand(32));
        var defense = turret.getPersistentData().getCompound(DEFENSE);
        var lane = stair.lane();
        var coordinates = new CompoundTag();
        coordinates.putDouble("MinX", lane.minX);
        coordinates.putDouble("MinY", lane.minY);
        coordinates.putDouble("MinZ", lane.minZ);
        coordinates.putDouble("MaxX", lane.maxX);
        coordinates.putDouble("MaxY", lane.maxY);
        coordinates.putDouble("MaxZ", lane.maxZ);
        defense.put("Stair", coordinates);
    }

    static void configureRoom(TurretEntity turret, Tier tier, Direction facing, RaidLayout.Rect bounds, int floor) {
        configure(turret, tier, facing, bounds);
        turret.getPersistentData().getCompound(DEFENSE).putInt("RoomFloor", floor);
    }

    public static boolean snow(TurretEntity turret) {
        var tier = tier(turret);
        return tier != null && tier.ordinal() >= Tier.SNOW_PATROL.ordinal();
    }

    public static boolean stair(TurretEntity turret) { return tier(turret) == Tier.SNOW_STAIR; }

    static boolean wallSalvage(TurretEntity turret) {
        return tier(turret) == Tier.SNOW_WALL;
    }

    static boolean lightSnowSalvage(TurretEntity turret) {
        var tier = tier(turret);
        return tier == Tier.SNOW_PATROL || tier == Tier.SNOW_SUPPLY || tier == Tier.SNOW_RESEARCH || tier == Tier.SNOW_STAIR;
    }

    public static boolean rocket(TurretEntity turret) {
        return tier(turret) == Tier.SNOW_ROCKET;
    }

    public static int rockets(TurretEntity turret) {
        return turret.getPersistentData().getInt("craftov_rockets");
    }

    static void spendRocket(TurretEntity turret) {
        turret.getPersistentData().putInt("craftov_rockets", Math.max(0, rockets(turret) - 1));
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
        return permitsPosition(turret, target.getX(), target.getY(), target.getZ());
    }

    /** Firing-arc/bounds check using a remembered point instead of a live target position. */
    public static boolean permitsPosition(TurretEntity turret, double x, double y, double z) {
        if (!isBuildingSentry(turret)) return true;
        if (turret.getAttachFace() != Direction.UP) return false;

        var defense = turret.getPersistentData().getCompound(DEFENSE);
        var tier = tier(turret);
        if (defense.contains("Stair")) {
            var bounds = defense.getCompound("Stair");
            return new AABB(bounds.getDouble("MinX"), bounds.getDouble("MinY"), bounds.getDouble("MinZ"),
                    bounds.getDouble("MaxX"), bounds.getDouble("MaxY"), bounds.getDouble("MaxZ")).contains(x, y, z);
        }
        if (defense.contains("Lane")) {
            return SnowWallSentries.Lane.contains(defense.getCompound("Lane"), x, z)
                    && y - turret.getY() >= -13 && y - turret.getY() <= 4;
        }
        if (tier == Tier.SNOW_ROCKET && turret.distanceToSqr(x, y, z) < 8 * 8) return false;
        int[] bounds = defense.getIntArray("Bounds");
        if (bounds.length != 4 || x < bounds[0] || z < bounds[1] || x >= bounds[2] || z >= bounds[3]) return false;
        if (defense.contains("RoomFloor")) {
            int floor = defense.getInt("RoomFloor");
            if (y < floor || y >= floor + SnowLaboratory.LEVEL_STEP) return false;
        } else if (tier.ordinal() >= Tier.SNOW_PATROL.ordinal() && Math.abs(y - turret.getY()) > 5) {
            return false;
        }

        double dx = x - turret.getX();
        double dz = z - turret.getZ();
        var facing = Direction.from2DDataValue(defense.getByte("Facing"));
        return dx * facing.getStepX() + dz * facing.getStepZ() >= Math.hypot(dx, dz) * SECTOR_COS;
    }

    private CinderSentries() {}
}
