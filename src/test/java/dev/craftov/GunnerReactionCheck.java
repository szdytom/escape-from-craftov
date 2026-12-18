package dev.craftov;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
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
        checkGarrisonScouts();
        checkFireSlots();
        checkPlayerHearing();
        require(GunnerHearing.firstConsumptionSoundTick(32, 32) == 24
                        && GunnerHearing.firstConsumptionSoundTick(32, 24) == 24
                        && GunnerHearing.firstConsumptionSoundTick(32, 16) == 16
                        && GunnerHearing.firstConsumptionSoundTick(32, 8) == 8
                        && GunnerHearing.firstConsumptionSoundTick(32, 3) == 1,
                "Consumption noise must fire once at the first reachable use sound, including for fast medication");
        checkFootsteps();
        checkNoiseMemory();
        CrossbowAimCheck.checkAim();
        CrossbowLoadoutCheck.check();
        checkAlert();
        checkContactSounds();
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
        checkWarningShots();
        checkSnowDirectFire();
        GunnerTacticsCheck.check();
        GunnerCombatCheck.check();
        CombatSightCheck.check();
        System.out.println("Validated gunner hearing, footsteps, contact priority, reaction, ammunition loot budgets, suppression aim, automatic fire, warning shots, combat readiness, gunner tactics, shared sight, aim points and sentry DPS.");
    }

    private static void checkContactSounds() {
        var sounds = new GunnerContactSounds<String>();
        var contact = sounds.observe("first", 100);
        require(contact.canFire(100, false), "A distant contact should not delay fire");
        require(contact.voice(104) && !contact.voice(105), "Closing in before the first shot should cue one grunt");
        require(!contact.raise(109) && contact.raise(110), "The gun cue should leave room for the grunt");
        require(!contact.canFire(113, true) && contact.canFire(114, true), "Both cues should precede the first shot");
        contact.fired();

        var other = sounds.observe("second", 115);
        require(other.raise(115) && !other.canFire(118, true) && other.canFire(119, true),
                "A player who entered range without a grunt should hear the gun cue before the shot");
        sounds.forgetExpired(139);
        require(sounds.observe("first", 139) == contact && !contact.voice(139) && !contact.raise(139),
                "Switching targets and reacquiring earlier contact should not repeat the cues");
        sounds.forgetExpired(179);
        require(sounds.observe("first", 179).voice(179), "A new encounter after losing sight should cue again");
    }

    private static void checkShotHearing() {
        require(YardGunner.shotHearingRange(49, 0) == 49, "An unsuppressed shot should keep the patrol's hearing range");
        require(YardGunner.shotHearingRange(49, 22) == 27, "SOCOM suppression should cut patrol hearing by 22 blocks");
        require(YardGunner.shotHearingRange(66, 22) == 44, "A marksman should hear the same shot from farther away");
        require(YardGunner.shotHearingRange(36, 40) == 0, "Suppression beyond a gunner's hearing range should mute the shot");
    }

    private static void checkGarrisonScouts() {
        int[] expected = {0, 0, 1, 1, 2, 2, 2};
        for (int guards = 0; guards < expected.length; guards++) {
            require(RaidServer.gunfireScouts(guards) == expected[guards],
                    "Wrong gunshot scout count for " + guards + " guards");
        }
    }

    private static void checkFireSlots() {
        var firstPlayer = new GunnerFireSlots<Integer>();
        var secondPlayer = new GunnerFireSlots<Integer>();
        require(firstPlayer.claim(11, 100, gunner -> true) && firstPlayer.claim(21, 100, gunner -> true),
                "Two gunners can engage one player");
        require(!firstPlayer.claim(31, 100, gunner -> false),
                "Even an immediate loss of sight cannot admit a third gunner in the same tick");
        require(secondPlayer.claim(31, 100, gunner -> true), "A second player has their own firing slots");
        require(firstPlayer.claim(31, 101, gunner -> gunner != 11),
                "A waiting gunner can replace a gunner that loses sight or reloads");
        require(firstPlayer.claim(21, 115, gunner -> true) && !firstPlayer.available(41, 119, gunner -> true),
                "A gunner can renew a slot and keep it across shots");
        require(firstPlayer.available(41, 121, gunner -> true),
                "A gunner that stops attempting shots releases their slot");

        var snow = new GunnerFireSlots<Integer>(true);
        require(snow.claim(1, 100, gunner -> true) && snow.claim(2, 100, gunner -> true)
                        && snow.claim(3, 100, gunner -> true, true),
                "Frostfield admits two primary shooters and another suppression source");
        require(!snow.claim(3, 100, gunner -> true) && !snow.claim(4, 100, gunner -> true, true),
                "The third source cannot use direct fire, and there is no fourth slot");
        require(snow.claim(3, 101, gunner -> gunner != 1)
                        && snow.claim(4, 101, gunner -> true, true)
                        && !snow.claim(4, 101, gunner -> true),
                "The extra source can move into a vacated primary spot without growing the budget");
    }

    private static void checkPlayerHearing() {
        Vec3 source = new Vec3(0.5, 1.5, 0.5);
        var firstWall = new BlockPos(8, 1, 0);
        var secondWall = new BlockPos(16, 1, 0);
        var stone = Blocks.STONE.defaultBlockState();
        var wall = new AcousticRoom(Map.of(firstWall, stone));
        var twoWalls = new AcousticRoom(Map.of(firstWall, stone, secondWall, stone));
        var sprint = GunnerHearing.Sound.SPRINT;
        var reload = GunnerHearing.Sound.RELOAD;
        double reloadRange = reload.rangeFor(49);
        Vec3 listener = source.add(24, 0, 0);
        require(sprint.investigates(GunnerHearing.strength(wall, source, source.add(36, 0, 0), sprint.rangeFor(49))),
                "A patrol should investigate a sprint from 36 blocks behind one wall");
        require(reload.investigates(GunnerHearing.strength(wall, source, listener, reloadRange)),
                "A patrol should investigate a reload from 24 blocks behind one wall");
        require(GunnerHearing.strength(twoWalls, source, listener, reloadRange) < 0,
                "A second solid wall should conceal that same reload");
        require(GunnerHearing.strength(EmptyBlockGetter.INSTANCE, source, source.add(0, 20, 0), reloadRange)
                        < GunnerHearing.strength(EmptyBlockGetter.INSTANCE, source, source.add(20, 0, 0), reloadRange),
                "Sound should carry less far between floors");
        var door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        var closed = new AcousticRoom(Map.of(firstWall, door));
        var open = new AcousticRoom(Map.of(firstWall, door.setValue(DoorBlock.OPEN, true)));
        require(GunnerHearing.strength(closed, source, listener, reloadRange)
                        < GunnerHearing.strength(open, source, listener, reloadRange),
                "Closing a door should muffle the sound through its opening");
        require(reload.rangeFor(36) < reloadRange && reloadRange < reload.rangeFor(66),
                "Listener type should affect player sound range");
        require(firstShot(1.0, reload.alert) < firstShot(1.0, 0),
                "Hearing a reload should prepare the gunner to confirm and aim after sight is established");
    }

    private static void checkFootsteps() {
        var feet = new GunnerHearing.Footsteps();
        for (int tick = 0; tick < 8; tick++) {
            require(feet.sample(new Vec3(tick * 0.25, 0, 0), tick, true, false, false)
                            == (tick == 7 ? GunnerHearing.Sound.WALK : null),
                    "Walking steps should be paced by actual ground distance");
        }
        require(feet.sample(new Vec3(60, 0, 0), 8, true, false, true) == null, "Teleport should not produce a step");
        for (int tick = 9; tick <= 14; tick++) {
            require(feet.sample(new Vec3(60 + (tick - 8) * 0.4, 0, 0), tick, true, false, true)
                            == (tick == 14 ? GunnerHearing.Sound.SPRINT : null),
                    "Sprinting should produce its own step sound");
        }
        require(feet.sample(new Vec3(62.5, 1.5, 0), 15, false, false, false) == null,
                "Airborne travel should not produce footsteps");
        require(feet.sample(new Vec3(62.6, 0, 0), 16, true, false, false) == GunnerHearing.Sound.LAND,
                "A drop should produce a sound on landing");
        require(feet.sample(new Vec3(62.8, 0, 0), 19, true, true, false) == null,
                "A gap in raid ticks should reset step sampling");
        for (int tick = 20; tick <= 37; tick++) {
            require(feet.sample(new Vec3(62.8 + (tick - 19) * 0.095, 0, 0), tick, true, true, false)
                            == (tick == 37 ? GunnerHearing.Sound.CROUCH : null),
                    "Crouched movement should produce quieter footsteps");
        }
    }

    private static void checkNoiseMemory() {
        var source = new UUID(0, 1);
        var other = new UUID(0, 2);
        var cue = new GunnerHearing.Contact(source, CORNER, true, 12, 101, 200);
        require(cue.replaceableBy(source, 4, 102), "More footsteps should update the same sound source");
        require(!cue.replaceableBy(other, 4, 102), "A weak second source should not redirect a fresh investigation");
        require(cue.replaceableBy(other, 18, 102), "A stronger second source can redirect the gunner");
        require(!cue.canFollow(123, true, 100) && cue.canFollow(124, true, 100),
                "A fresh combat contact should briefly take priority over later noises");
        require(!cue.canFollow(140, true, 102), "An old sound should not override a more recent combat contact");
        require(cue.canFollow(199, false, 0) && !cue.canFollow(200, false, 0), "A noise cue should expire");
    }

    private record AcousticRoom(Map<BlockPos, BlockState> blocks) implements BlockGetter {
        @Override
        public BlockState getBlockState(BlockPos pos) {
            return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public int getHeight() {
            return 384;
        }

        @Override
        public int getMinBuildHeight() {
            return -64;
        }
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
        double roundsPerSecond = 20 / 5.85;
        for (double[] sample : new double[][] {{0, 8.5}, {12, 8.5}, {23.9, 8.5}, {24.1, 7.5},
                {41, 7.5}, {49.9, 7.5}, {50.1, 4}, {70, 4}, {80, 4}}) {
            double distance = sample[0];
            double damage = sample[1];
            double share = SentryDamageBudget.directShare(distance, damage);
            double originalDps = 18 - 13 * Math.clamp((distance - 12) / 58, 0, 1);
            require(share > 0 && share < 1, "Sentries should use both direct shots and suppression across their range");
            require(Math.abs(share * damage * roundsPerSecond - originalDps * 2 / 3) < 1.0e-6,
                    "Bridge sentry DPS should be two-thirds of its original value at " + distance + " blocks");
        }
        for (var tier : CinderSentries.Tier.values()) {
            if (tier == CinderSentries.Tier.SNOW_ROCKET) continue;
            double nearShare = SentryDamageBudget.buildingDirectShare(tier, 8, 10, 6);
            double farShare = SentryDamageBudget.buildingDirectShare(tier, tier.range, 10, 6);
            require(Math.abs(nearShare * 200 / 6 - tier.nearDps * 2 / 3) < 1.0e-6
                            && Math.abs(farShare * 200 / 6 - tier.farDps * 2 / 3) < 1.0e-6,
                    tier + " sentry DPS should be two-thirds of its original near and far values");
        }
        require(SentryDamageBudget.directShare(12, 1) == 2.0 / 3.0
                        && SentryDamageBudget.buildingDirectShare(CinderSentries.Tier.FREIGHT, 8, 1, 6) == 2.0 / 3.0,
                "Sentries whose original direct share was capped at one should still reduce their share by a third");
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
        var fire = new GunnerFire();
        for (int round = 0; round < 6; round++) {
            fire.fired(time, 73, GunnerFire.Burst.COMPACT, false);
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
        var engagements = new WarningShots<String>();
        var opening = engagements.forShot("opening", 0, () -> 0.99, true);
        double openingShare = opening.directShare(0.33);
        require(Math.abs(openingShare - 0.33) < 1.0e-9 && opening.wantsDirect(openingShare),
                "An automatic gunner should not be forced to miss the opening shot");
        var engagement = engagements.forShot("player", 0, () -> 0.37, true);
        for (int round = 0; round < 104; round++) {
            double share = engagement.directShare(0.33);
            boolean direct = engagement.wantsDirect(share) && fire.hasDirectSlot(time, 0);
            require(!direct || !previousDirect, "Suppression fire should space out direct shots");
            if (direct) directs++;
            engagement.fired(share, direct);
            fire.fired(time, 73, GunnerFire.Burst.NONE, direct);
            previousDirect = direct;
            time += 73;
        }
        require(directs == 34, "Direct-shot budgeting should converge on the requested share from the first shot");
        var limited = new GunnerFire();
        limited.fired(0, 50, GunnerFire.Burst.NONE, true);
        limited.fired(100, 50, GunnerFire.Burst.NONE, true);
        limited.fired(200, 50, GunnerFire.Burst.NONE, true);
        limited.interruptBurst();
        require(!limited.hasDirectSlot(999, 3) && limited.hasDirectSlot(1000, 3),
                "Interrupting a burst should preserve the limit until the oldest shot leaves the window");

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

    private static void checkWarningShots() {
        var warnings = new WarningShots<String>();
        var first = warnings.forShot("first", 100, () -> 0.99);
        require(!first.wantsDirect(first.directShare(1)), "The first shot must suppress even with high credit");
        for (double expected : new double[] {0, 0.1, 0.2, 0.3, 0.4, 0.4}) {
            double share = first.directShare(0.4);
            require(Math.abs(share - expected) < 1e-9, "Unexpected direct share during the warning shots");
            first.fired(share, first.wantsDirect(share));
        }

        var second = warnings.forShot("second", 120, () -> 0.75);
        require(second.directShare(1) == 0, "A different target should start with a warning shot");
        second.skipped(second.directShare(1), false);
        require(second.directShare(1) == 0, "A blocked first shot must not advance the opening");
        second.fired(second.directShare(0.4), false);
        double share = second.directShare(0.4);
        for (int i = 0; i < 3; i++) second.skipped(share, false);
        require(!second.wantsDirect(share) && second.directShare(0.4) == share,
                "A blocked opening shot must not accumulate credit or advance the opening");

        var sentry = warnings.forShot("sentry target", 120, () -> 0.9);
        for (int round = 0; round < 4; round++) sentry.fired(0, false);
        share = sentry.directShare(0.2);
        require(sentry.wantsDirect(share), "The fifth shot should be able to use the full direct share");
        sentry.skipped(share, true);
        require(!sentry.wantsDirect(share) && sentry.directShare(0.2) == share,
                "At full share a blocked sentry slot should still spend its direct credit");

        warnings.observe("first", 139);
        require(warnings.forShot("first", 178, () -> 0) == first && first.directShare(1) == 1,
                "Seeing the same target again before expiry should preserve progress without a shot");
        warnings.observe("first", 218);
        require(warnings.forShot("first", 218, () -> 0).directShare(1) == 0,
                "A target seen again at 40 ticks must start a fresh opening");
        warnings.forgetExpired(218, target -> target.equals("first"));
        require(!warnings.tracking("first") && !warnings.tracking("second"),
                "An ended contact and an expired contact must both be removed");
        warnings.forShot("first", 218, () -> 0);
        warnings.clear();
        require(!warnings.tracking("first"), "Clearing a sentry's contacts must discard the opening progress");
    }

    private static void checkSnowDirectFire() {
        double near = GunnerFire.snowDirectShare(3, 0.25, 0.60);
        double mid = GunnerFire.snowDirectShare(15, 0.25, 0.60);
        double far = GunnerFire.snowDirectShare(30, 0.25, 0.60);
        require(near == 0.60 && Math.abs(mid - 0.425) < 1e-9 && far == 0.25,
                "Frostfield direct share must interpolate between its close and distant values");

        var warnings = new WarningShots<String>();
        var contact = warnings.forShot("player", 0, () -> 0.5, true);
        require(contact.directShare(near) == near && contact.wantsDirect(near) && !contact.wantsDirect(far),
                "Frostfield soldiers and sentries must apply distance to the first shot");
        contact.fired(near, true);
        var returning = warnings.forShot("player", 40, () -> 0.9, true);
        require(returning != contact && returning.directShare(far) == far && returning.wantsDirect(far),
                "Frostfield must also use the full share when a target returns after losing contact");

        require(Math.abs(GunnerFire.scaledDirectShare(0.40, 1.35) - 0.54) < 1e-9
                        && GunnerFire.scaledDirectShare(0.40, 1.0) == 0.40
                        && GunnerFire.scaledDirectShare(0.70, 1.35) == 0.80,
                "Squad direct-fire scaling must raise the share and clamp it at 80%");
        require(GunnerFire.directLimitFor(64, 3, 0.72) == 12,
                "Scaled direct-fire limits must follow the raised share");

        var fire = new GunnerFire(true);
        int limit = GunnerFire.snowDirectLimit(64, 3, near);
        require(limit == 10, "The close-range direct-fire limit must allow the calculated share for a fast gun");
        for (int i = 0; i < limit; i++) fire.fired(i * 64L, 64, GunnerFire.Burst.NONE, true);
        require(!fire.hasDirectSlot(999, limit) && fire.hasDirectSlot(1000, limit),
                "Frostfield must track more than eight direct rounds in its firing window");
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
        int[][] sentryRanges = {{19, 20, 30}, {20, 20, 30}, {21, 21, 31}, {30, 30, 45}};
        for (int draw = 0; draw < 128; draw++) {
            for (int[] range : sentryRanges) {
                int budget = RaidConfig.sentryAmmoBudget(range[0], rolls);
                require(budget == expected.nextIntBetweenInclusive(range[1], range[2]),
                        "Unexpected sentry ammunition loot for magazine " + range[0]);
            }
            require(RaidConfig.ammoBudget(RaidConfig.WeaponStyle.ROCKET, 1, 1, rolls)
                            == expected.nextIntBetweenInclusive(2, 4), "Rocket budget should be uniform from 2 to 4");
            require(RaidConfig.crossbowArrowBudget(rolls) == expected.nextIntBetweenInclusive(8, 12),
                    "Arrow budget should be uniform from 8 to 12");
        }
    }

    private static void checkLoadedAmmoLoot() {
        require(RaidConfig.looseRoundCount(20, 0, false) == 20, "Empty gun should drop the entire roll loose");
        require(RaidConfig.looseRoundCount(20, 6, true) == 13, "Count both magazine and chamber");
        require(RaidConfig.looseRoundCount(20, 6, false) == 14, "Only count an occupied chamber");
        require(RaidConfig.looseRoundCount(2, 0, true) == 1, "A loaded launcher accounts for its rocket");
        require(RaidConfig.looseRoundCount(20, 24, true) == 0, "Excess loaded rounds leave no loose drop");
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
        require(reaction.aim(PLAYER, 24, WARMUP, 1.0), "Brief occlusion should keep a completed aim ready");
        require(reaction.canFireAtLastKnown(PLAYER, 24), "Brief occlusion should allow firing at the last position");
        require(CORNER.equals(reaction.lastPosition(PLAYER, 24)), "The last visible position should be remembered");
        require(reaction.hasLock(PLAYER, NEARBY, 24), "A nearby player should retain their lock");
        for (int tick = 24; tick < 29; tick++) {
            require(reaction.observe(PLAYER, NEARBY, tick, 1.0), "Quick reacquisition should keep confirmation");
            require(reaction.aim(PLAYER, tick, WARMUP, 1.0), "Brief occlusion should not repeat weapon warmup");
        }
        reaction.observe(PLAYER, NEARBY, 29, 1.0);
        require(reaction.aim(PLAYER, 29, WARMUP, 1.0), "Quick reacquisition should remain aimed");
        reaction.resetAim();
        require(!reaction.aim(PLAYER, 29, WARMUP, 1.0), "Interrupting combat should reset weapon aim");
    }

    private static void checkNewSightline() {
        var flanked = aimedReaction();
        require(!flanked.hasLock(PLAYER, OTHER_CORNER, 24), "A flank should lose the positional tracking range");
        require(flanked.observe(PLAYER, OTHER_CORNER, 24, 1.0), "An engaged gunner should not re-confirm a new position");
        require(flanked.aim(PLAYER, 24, WARMUP, 1.0), "An engaged gunner should not re-warmup for a new position");
        var expired = aimedReaction();
        require(expired.hasLock(PLAYER, CORNER, 36), "The lock window should include its last tick");
        require(expired.subject(37) == null, "The visual memory should expire after the lock window");
        require(!expired.canFireAtLastKnown(PLAYER, 37), "Blind fire should stop after the brief loss window");
        require(expired.lastPosition(PLAYER, 37) == null, "The last position should expire with the brief loss window");
        var differentPlayer = aimedReaction();
        require(differentPlayer.observe(new Object(), CORNER, 24, 1.0)
                        && differentPlayer.aim(differentPlayer.subject(24), 24, WARMUP, 1.0),
                "An engaged gunner should switch to a new target without repeating warmup");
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
