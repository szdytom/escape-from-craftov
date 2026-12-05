package dev.craftov;

import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.LoadingModList;

public final class GunnerReactionCheck {
    private static final Object PLAYER = new Object();
    private static final Vec3 CORNER = new Vec3(1, 2, 3);
    private static final Vec3 NEARBY = CORNER.add(5, 0, 0);
    private static final Vec3 OTHER_CORNER = CORNER.add(6, 0, 0);
    private static final int WARMUP = 12;

    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();
        checkShotHearing();
        checkAlert();
        require(firstShot(1.0, 0) == 20, "A calm patrol should need 8 ticks to confirm and 12 to aim");
        require(firstShot(1.0, 100) == 15, "Alert should shorten confirmation and aiming");
        require(firstShot(0.85, 0) > 20 && firstShot(1.1, 0) < 20, "Reaction speed should grade first shots");
        checkPartialConfirmation();
        checkPartialAim();
        checkReaim();
        checkNewSightline();
        checkAmmoBudgets();
        checkLoadedAmmoLoot();
        checkBridgeDirectShotChance();
        checkSentryDamageBudget();
        checkBridgeSuppression();
        checkAutomaticSuppression();
        checkAutomaticFire();
        System.out.println("Validated gunner hearing, reaction, ammunition loot budgets, suppression aim, automatic fire and sentry DPS.");
    }

    private static void checkShotHearing() {
        require(YardGunner.shotHearingRange(49, 0) == 49, "An unsuppressed shot should keep the patrol's hearing range");
        require(YardGunner.shotHearingRange(49, 22) == 27, "SOCOM suppression should cut patrol hearing by 22 blocks");
        require(YardGunner.shotHearingRange(66, 22) == 44, "A marksman should hear the same shot from farther away");
        require(YardGunner.shotHearingRange(36, 40) == 0, "Suppression beyond a gunner's hearing range should mute the shot");
    }

    private static void checkBridgeDirectShotChance() {
        for (double[] sample : new double[][] {{8, 0.60}, {15, 0.60}, {25, 0.50},
                {35, 0.40}, {45.5, 0.295}, {55, 0.20}, {70, 0.20}}) {
            double chance = BridgeSuppressionAim.directShotChance(sample[0]);
            require(Math.abs(chance - sample[1]) < 1.0e-9,
                    "Unexpected bridge sentry direct-shot chance at " + sample[0] + " blocks");
        }
    }

    private static void checkSentryDamageBudget() {
        require(SentryDamageBudget.targetDps(0) == 18 && SentryDamageBudget.targetDps(12) == 18
                        && SentryDamageBudget.targetDps(41) == 11.5 && SentryDamageBudget.targetDps(70) == 5
                        && SentryDamageBudget.targetDps(80) == 5,
                "Sentry damage should taper linearly between its near and far budgets");
        double roundsPerSecond = 20 / 5.85;
        for (double[] sample : new double[][] {{12, 8.5}, {23.9, 8.5}, {24.1, 7.5}, {49.9, 7.5},
                {50.1, 4}, {70, 4}}) {
            double distance = sample[0];
            double damage = sample[1];
            double share = SentryDamageBudget.directShare(distance, damage);
            require(share > 0 && share < 1, "Sentries should use both direct shots and suppression across their range");
            require(Math.abs(share * damage * roundsPerSecond - SentryDamageBudget.targetDps(distance)) < 1.0e-6,
                    "UZI damage falloff should be accounted for at " + distance + " blocks");
        }
    }

    private static void checkBridgeSuppression() {
        var muzzle = new Vec3(0, 4, 0);
        // Cover the slowest and fastest bridge-sentry rounds, and both strafe directions.
        for (var aim : List.of(new BridgeSuppressionAim(9.0, 0.15, 0.98),
                new BridgeSuppressionAim(17.5, 0.15, 0.985))) {
            for (int distance : new int[] {8, 35, 69}) {
                for (int side : new int[] {-1, 1}) {
                    var eye = new Vec3(distance, side < 0 ? 1.27 : 1.62, 0);
                    var hitbox = new AABB(distance - 0.3, 0, -0.3, distance + 0.3, eye.y + 0.18, 0.3);
                    var motion = new Vec3(0, 0, side * 0.24);
                    var pass = BridgeSuppressionAim.passingPoint(muzzle, eye, -side * 0.85);
                    var velocity = aim.direction(muzzle, pass, motion).normalize().scale(aim.speed()).add(motion);
                    var position = muzzle;
                    boolean nearMiss = false;
                    for (int tick = 0; tick < 20 && position.x < eye.x; tick++) {
                        var end = position.add(velocity);
                        require(hitbox.clip(position, end).isEmpty(), "A suppression round should miss the target hitbox");
                        if (end.x >= eye.x) {
                            var crossing = position.lerp(end, (eye.x - position.x) / velocity.x);
                            nearMiss = crossing.distanceToSqr(pass) < 0.05 * 0.05
                                    && crossing.distanceToSqr(eye) < 1.5 * 1.5;
                        }
                        position = end;
                        velocity = velocity.scale(aim.drag()).add(0, -aim.gravity(), 0);
                    }
                    require(nearMiss, "A strafe shot must pass within suppression range at " + distance + " blocks");
                }
            }
        }
    }

    private static void checkAutomaticSuppression() {
        var muzzle = new Vec3(0, 4, 0);
        // Cover the slowest and fastest bridge-sentry rounds, and both strafe directions.
        for (var aim : List.of(new SuppressionAim(9.0, 0.15, 0.98),
                new SuppressionAim(17.5, 0.15, 0.985))) {
            for (int distance : new int[] {8, 35, 69}) {
                for (int side : new int[] {-1, 0, 1}) {
                    var eye = new Vec3(distance, side < 0 ? 1.27 : 1.62, 0);
                    var hitbox = new AABB(distance - 0.3, 0, -0.3, distance + 0.3, eye.y + 0.18, 0.3);
                    var motion = new Vec3(0, 0, side * 0.24);
                    var pass = SuppressionAim.passingPoint(muzzle, eye, 0.85, side);
                    var trajectory = aim.trajectory(muzzle, pass, motion);
                    require(trajectory != null, "The round should reach the passing point");
                    var velocity = aim.initialVelocity(trajectory, motion);
                    var position = muzzle;
                    boolean nearMiss = false;
                    for (int tick = 0; tick < Math.ceil(trajectory.travelTicks() + 0.08); tick++) {
                        var end = position.add(velocity);
                        require(!SuppressionAim.crosses(hitbox, position, end),
                                "A suppression round should miss the target hitbox");
                        double fraction = eye.subtract(position).dot(velocity) / velocity.lengthSqr();
                        if (fraction > 0 && fraction <= 1) {
                            var crossing = position.lerp(end, fraction);
                            nearMiss |= crossing.distanceToSqr(eye) < 1.5 * 1.5;
                        }
                        position = end;
                        velocity = aim.nextVelocity(velocity);
                    }
                    require(nearMiss, "A strafe shot must pass within suppression range at " + distance + " blocks");
                }
            }
        }
    }

    private static void checkAutomaticFire() {
        require(GunnerFire.Style.choose(34) == GunnerFire.Style.SWEEP
                        && GunnerFire.Style.choose(35) == GunnerFire.Style.BURSTS,
                "The 35th percentile should separate continuous fire and bursts");
        long time = 100;
        var fire = new GunnerFire(0.37);
        for (int round = 0; round < 6; round++) {
            fire.fired(time, 73, GunnerFire.Burst.COMPACT, 0.33, fire.direct(0.33, time, 0));
            long gap = round == 5 ? 350 : 73;
            require(!fire.ready(time + gap - 1) && fire.ready(time + gap), "Unexpected MP5A5 shot interval");
            time += gap;
        }
        require(fire.shotTime(time + 500) == time + 451, "A stall should not make up a backlog of shots");
        require(GunnerFire.Burst.RIFLE.duration(5, 80) == 720
                        && GunnerFire.Burst.SUPPORT.duration(9, 100) == 1250,
                "Rifle and support bursts should use their own pause after the final shot");
        boolean previousDirect = false;
        int directs = 0;
        for (int round = 0; round < 100; round++) {
            boolean direct = fire.direct(0.33, time, 0);
            require(!direct || !previousDirect, "Suppression fire should space out direct shots");
            if (direct) directs++;
            fire.fired(time, 73, GunnerFire.Burst.NONE, 0.33, direct);
            previousDirect = direct;
            time += 73;
        }
        require(directs == 33, "Direct-shot budgeting should converge on the requested share");
        var limited = new GunnerFire(0.99);
        int directInSecond = 0;
        for (long shot = 0; shot < 1000; shot += 50) {
            boolean direct = limited.direct(0.40, shot, 3);
            if (direct) directInSecond++;
            limited.fired(shot, 50, GunnerFire.Burst.NONE, 0.40, direct);
        }
        require(directInSecond == 3 && limited.direct(0.40, 1000, 3),
                "The direct-shot limit should free a slot as soon as the oldest shot leaves the window");

        var smg = GunnerFire.magazinePlan(30, 73, GunnerFire.Burst.COMPACT, 73, 5, 3, 34, 1);
        require(smg.reloadTicks() == 34 && smg.directShare() < 0.40, "An MP5A5 should keep its regular reload");
        var support = GunnerFire.magazinePlan(40, 100, GunnerFire.Burst.SUPPORT, 100, 4, 5, 64, 1);
        require(support.reloadTicks() < 64 && support.directShare() <= 0.40,
                "A slower support burst should shorten its reload to stay within the direct-shot limit");
        var lowerDamage = GunnerFire.magazinePlan(30, 73, GunnerFire.Burst.COMPACT, 73, 5, 3, 34, 1.20);
        require(lowerDamage.directShare() > smg.directShare(), "Lower full-auto damage should allow more direct shots");
        var fastPistol = GunnerFire.magazinePlan(20, 50, GunnerFire.Burst.NONE, 50, 5, 3, 34, 1);
        require(fastPistol.directLimit() > 3, "A fixed three-shot limit would cut the fast pistol's calculated DPS");

    }

    private static void checkAmmoBudgets() {
        var random = RandomSource.create(68217L);
        for (int[] example : new int[][] {{30, 64, 15, 30}, {5, 64, 10, 20}, {19, 64, 10, 20},
                {20, 64, 10, 20}, {21, 64, 11, 21}, {19, 8, 8, 8}, {75, 60, 38, 60}, {100, 24, 24, 24}}) {
            int actualMin = Integer.MAX_VALUE;
            int actualMax = 0;
            for (int draw = 0; draw < 512; draw++) {
                int count = RaidConfig.ammoBudget(RaidConfig.WeaponStyle.STANDARD, example[0], example[1], random);
                actualMin = Math.min(count, actualMin);
                actualMax = Math.max(count, actualMax);
            }
            require(actualMin == example[2] && actualMax == example[3],
                    "Unexpected ammunition loot range for magazine " + example[0] + " with cap " + example[1]);
        }

        var expected = RandomSource.create(485L);
        var rolls = RandomSource.create(485L);
        var crossbow = new ItemStack(Items.CROSSBOW);
        var loadout = new RaidConfig.Crossbow(1);
        int[][] sentryRanges = {{19, 20, 30}, {20, 20, 30}, {21, 21, 31}, {30, 30, 45}};
        for (int draw = 0; draw < 128; draw++) {
            for (int[] range : sentryRanges) {
                int budget = RaidConfig.sentryAmmoBudget(range[0], rolls);
                require(budget == expected.nextIntBetweenInclusive(range[1], range[2]),
                        "Unexpected sentry ammunition loot for magazine " + range[0]);
            }
            require(RaidConfig.ammoBudget(RaidConfig.WeaponStyle.ROCKET, 1, 1, rolls)
                            == expected.nextIntBetweenInclusive(2, 4), "Rocket budget should be uniform from 2 to 4");
            require(loadout.lootAmmo(crossbow, rolls).getCount() == expected.nextIntBetweenInclusive(8, 12),
                    "Arrow budget should be uniform from 8 to 12");
        }
    }

    private static void checkLoadedAmmoLoot() {
        require(RaidConfig.looseRoundCount(20, 0, false) == 20, "Empty gun should drop the entire roll loose");
        require(RaidConfig.looseRoundCount(20, 6, true) == 13, "Count both magazine and chamber");
        require(RaidConfig.looseRoundCount(20, 6, false) == 14, "Only count an occupied chamber");
        require(RaidConfig.looseRoundCount(2, 0, true) == 1, "A loaded launcher accounts for its rocket");
        require(RaidConfig.looseRoundCount(20, 24, true) == 0, "Excess loaded rounds leave no loose drop");

        var crossbow = new ItemStack(Items.CROSSBOW);
        var loadout = new RaidConfig.Crossbow(1);
        int budget = loadout.lootAmmo(crossbow, RandomSource.create(42)).getCount();
        var charged = ChargedProjectiles.of(new ItemStack(Items.ARROW));
        crossbow.set(DataComponents.CHARGED_PROJECTILES, charged);
        var arrows = loadout.lootAmmo(crossbow, RandomSource.create(42));
        require(arrows.is(Items.ARROW) && arrows.getCount() == budget - 1
                        && crossbow.get(DataComponents.CHARGED_PROJECTILES) == charged,
                "A charged arrow stays in the crossbow and counts toward the arrow roll");
    }

    private static void checkAlert() {
        var reaction = new GunnerReaction<>();
        reaction.raiseAlert(40, 0);
        reaction.raiseAlert(25, 8);
        require(reaction.alertAt(48) == 40, "A report should extend a stronger alert through the quiet period");
        require(reaction.alertAt(50) == 39 && reaction.alertAt(128) == 0, "Alert should decay at half a point per tick");

        reaction.raiseAlert(80, 150);
        reaction.fired(151);
        require(reaction.alertAt(151) == 92, "A successful shot should build on an existing alert");
        reaction.fired(152);
        require(reaction.alertAt(152) == 100, "Sustained fire should cap at full alert");
        require(reaction.alertAt(392) == 0, "Full alert should decay to zero after the quiet period");
    }

    private static int firstShot(double speed, int alert) {
        var reaction = new GunnerReaction<>();
        reaction.raiseAlert(alert, 0);
        for (int tick = 0; tick <= 40; tick++) {
            reaction.observe(PLAYER, CORNER, tick, speed);
            if (reaction.aim(PLAYER, tick, WARMUP, speed)) return tick;
        }
        throw new AssertionError("Gunner never became ready to fire");
    }

    private static void checkPartialConfirmation() {
        var reaction = new GunnerReaction<>();
        for (int tick = 0; tick <= 4; tick++) {
            require(!reaction.observe(PLAYER, CORNER, tick, 1.0), "Confirmation should take time");
        }
        reaction.raiseAlert(40, 6);
        require(!reaction.aim(PLAYER, 7, WARMUP, 1.0), "A gunshot should not confirm an unseen player");
        for (int tick = 8; tick < 11; tick++) {
            require(!reaction.observe(PLAYER, NEARBY, tick, 1.0), "Hidden ticks must not count toward confirmation");
        }
        require(reaction.observe(PLAYER, NEARBY, 11, 1.0), "Nearby reappearance should resume confirmation");
    }

    private static void checkPartialAim() {
        var reaction = new GunnerReaction<>();
        for (int tick = 0; tick < 24; tick++) {
            if (tick >= 14 && tick <= 17) continue;
            reaction.observe(PLAYER, CORNER, tick, 1.0);
            require(!reaction.aim(PLAYER, tick, WARMUP, 1.0), "Hidden ticks must not count toward aiming");
        }
        reaction.observe(PLAYER, CORNER, 24, 1.0);
        require(reaction.aim(PLAYER, 24, WARMUP, 1.0), "Nearby reappearance should resume a partial aim");
    }

    private static void checkReaim() {
        var reaction = aimedReaction();
        require(!reaction.aim(PLAYER, 24, WARMUP, 1.0), "A stale observation should not allow firing");
        require(reaction.hasLock(PLAYER, NEARBY, 24), "A nearby player should retain their lock");
        for (int tick = 24; tick < 29; tick++) {
            require(reaction.observe(PLAYER, NEARBY, tick, 1.0), "Quick reacquisition should keep confirmation");
            require(!reaction.aim(PLAYER, tick, WARMUP, 1.0), "An already aimed gunner should still take time to reaim");
        }
        reaction.observe(PLAYER, NEARBY, 29, 1.0);
        require(reaction.aim(PLAYER, 29, WARMUP, 1.0), "Quick reaim should finish after five visible ticks");
        reaction.resetAim();
        require(!reaction.aim(PLAYER, 29, WARMUP, 1.0), "Interrupting combat should reset weapon aim");
    }

    private static void checkNewSightline() {
        var flanked = aimedReaction();
        require(!flanked.hasLock(PLAYER, OTHER_CORNER, 24), "A flank should lose the tracking range");
        require(!flanked.observe(PLAYER, OTHER_CORNER, 24, 1.0), "A flank should need a fresh confirmation");
        var expired = aimedReaction();
        require(expired.hasLock(PLAYER, CORNER, 36), "The lock window should include its last tick");
        require(expired.subject(37) == null, "The visual memory should expire after the lock window");
        require(!expired.observe(PLAYER, CORNER, 37, 1.0), "Long occlusion should require fresh confirmation");
        var differentPlayer = aimedReaction();
        require(!differentPlayer.observe(new Object(), CORNER, 24, 1.0), "A new player should need their own confirmation");
    }

    private static GunnerReaction<Object> aimedReaction() {
        var reaction = new GunnerReaction<>();
        for (int tick = 0; tick <= 20; tick++) {
            reaction.observe(PLAYER, CORNER, tick, 1.0);
            reaction.aim(PLAYER, tick, WARMUP, 1.0);
        }
        return reaction;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
