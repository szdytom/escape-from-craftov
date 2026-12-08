package dev.craftov;

import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

final class SnowDefenseRuntimeCheck {
    static void verify(ServerLevel level, SnowArena snow, SnowLayout layout, ArenaWorld.Site site) {
        int[] totals = {320, 390, 450, 500};
        for (int squad = 1; squad <= 4; squad++) {
            var encounters = squad == 4 ? site.encounters() : snow.encounters(level, site.spawn(), site.exits(), squad);
            require(encounters.size() == totals[squad - 1], "Wrong total for squad of " + squad + ": " + encounters.size());
            verifyRoster(encounters, layout, squad);
        }
        verifyStairs(level, snow, layout);
        var commander = site.encounters().stream().filter(encounter -> encounter.duty() == RaidEncounters.Duty.SNOW_COMMANDER)
                .findFirst().orElseThrow();
        var boss = commander.create(level);
        boss.setOnGround(true);
        require(boss.getMaxHealth() == 240, "Wrong commander health");
        var retreat = boss.getNavigation().createPath(commander.objective(), 0);
        require(retreat != null && retreat.canReach(), "Commander cannot reach the second position");
        for (int group : new int[]{SnowDefense.WEST_RESERVE, SnowDefense.EAST_RESERVE}) {
            var encounter = site.encounters().stream().filter(member -> member.group() == group).findFirst().orElseThrow();
            var guard = encounter.create(level);
            guard.setOnGround(true);
            for (var rally : snow.reinforcementRoute(group, 0)) {
                var path = guard.getNavigation().createPath(rally, 0);
                require(path != null && path.canReach(), "Reserve squad cannot reach " + rally + " from " + guard.blockPosition());
                var arrival = Vec3.atBottomCenterOf(rally);
                guard.setPos(arrival.x, arrival.y, arrival.z);
            }
        }
        Craftov.LOG.info("Validated Frostfield seed {}: 320/390/450/500 guards, stair fire lanes, commander retreat and both reserves", layout.seed);
    }

    private static void verifyRoster(List<RaidEncounters.Encounter> encounters, SnowLayout layout, int squad) {
        var groups = encounters.stream().collect(Collectors.groupingBy(RaidEncounters.Encounter::group, Collectors.counting()));
        require(groups.values().stream().allMatch(size -> size >= 2 && size <= 5), "Invalid squad size");
        require(groups.get(SnowDefense.COMMAND) == 5, "Missing commander escorts");
        require(encounters.stream().map(RaidEncounters.Encounter::pos).distinct().count() == encounters.size(), "Overlapping posts");
        var staffing = RaidStaffing.forSquad(squad).snowSites;
        int[] expected = {staffing.outer(), staffing.middle(), staffing.deep(), staffing.interior()};
        int[] actual = new int[4];
        for (var encounter : encounters) {
            actual[encounter.duty().laboratory() ? 3 : layout.region(encounter.pos().getX(), encounter.pos().getZ())]++;
        }
        require(java.util.Arrays.equals(expected, actual), "Wrong regional distribution: " + java.util.Arrays.toString(actual));
        if (squad == 4) {
            long elites = encounters.stream().filter(encounter -> encounter.duty().elite()).count();
            require(elites >= 12 && elites <= 16, "Wrong number of elite guards: " + elites);
            require(groups.get(SnowDefense.STAIR) == 5 && groups.get(SnowDefense.COURTYARD) == 4
                    && groups.get(SnowDefense.STATION_PATROL) == 3, "Wrong research station roster");
        }
    }

    private static void verifyStairs(ServerLevel level, SnowArena snow, SnowLayout layout) {
        var metro = new SnowMetro(layout.stations.getLast());
        var stair = snow.stairDefense();
        require(RaidSentries.canMount(level, stair.sentry(), Direction.UP), "Invalid station sentry mount");
        var muzzle = Vec3.atBottomCenterOf(stair.sentry()).add(0, 0.6, 0);
        int exposed = 0;
        for (int along = -10; along <= -4; along++) {
            for (int side = 18; side <= 22; side++) {
                int floor = SnowLayout.FLOOR - (along + 11) / 2;
                var feet = Vec3.atBottomCenterOf(metro.at(along, floor + 1, side));
                var eye = feet.add(0, 1.62, 0);
                if (stair.lane().contains(feet) && unobstructed(level, muzzle, eye)) exposed++;
            }
        }
        require(exposed >= 4, "Station sentry does not cover enough upper steps: " + exposed);
        require(!stair.lane().contains(Vec3.atBottomCenterOf(metro.at(6, SnowLayout.FLOOR - 5, 20))),
                "Station sentry can target the lower landing");
    }

    private static boolean unobstructed(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                CollisionContext.empty())).getType() == HitResult.Type.MISS;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private SnowDefenseRuntimeCheck() {}
}
