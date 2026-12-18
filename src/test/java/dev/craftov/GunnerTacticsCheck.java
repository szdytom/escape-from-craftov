package dev.craftov;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class GunnerTacticsCheck {
    private GunnerTacticsCheck() {}

    static void check() {
        checkNearMiss();
        checkThreatAlert();
        checkCrossfire();
        checkCover();
        checkPosture();
    }

    private static void checkNearMiss() {
        var body = new AABB(-0.3, 0, -0.3, 0.3, 1.95, 0.3);
        require(GunnerThreat.isNearMiss(new Vec3(1.2, 1.0, 2), new Vec3(1.2, 1.0, -2), body, 1.6),
                "A bullet grazing within the near-miss radius should alert");
        require(!GunnerThreat.isNearMiss(new Vec3(0.1, 1.0, 2), new Vec3(0.1, 1.0, -2), body, 1.6),
                "A bullet hitting the body is a hit, not a near miss");
        require(!GunnerThreat.isNearMiss(new Vec3(3.0, 1.0, 2), new Vec3(3.0, 1.0, -2), body, 1.6),
                "A distant bullet should not alert");
        require(Math.abs(GunnerThreat.segmentDistanceSqr(new Vec3(2, 1, -2), new Vec3(2, 1, 2), body)
                - 1.7 * 1.7) < 1.0e-4, "Near-miss distance should use the continuous bullet segment");
    }

    private static void checkThreatAlert() {
        var threat = new GunnerThreat();
        var point = new Vec3(10, 2, 0);
        threat.hit(point, false, 100);
        require(threat.active(100) && threat.urgent(100) && threat.source(100) == point,
                "A hit should immediately mark its source as urgent");
        require(threat.active(130) && !threat.urgent(130), "Urgent self-protection should settle into ordinary alert");
        require(!threat.active(200) && threat.source(200) == null, "Threat memory should expire");

        var near = new GunnerThreat();
        near.nearMiss(point, false, 10);
        require(near.active(10) && near.urgent(10), "A near miss should alert immediately");
        require(!near.urgent(30) && near.active(30), "Near-miss urgency should be shorter than memory");

        var casualty = new GunnerThreat();
        casualty.casualty(point, true, 50);
        require(casualty.active(50) && casualty.rival() && casualty.urgent(50),
                "A teammate's death should alert and mark the attacker");

        var alarm = new GunnerThreat();
        alarm.receivedAlarm(point, false, 20);
        require(alarm.active(20) && !alarm.urgent(20), "A radio alarm should alert without forcing an evade");
    }

    private static void checkCrossfire() {
        var target = Vec3.ZERO;
        var ally = new Vec3(10, 0, 0);
        var sameAngle = new Vec3(8, 0, 1);
        var otherAngle = new Vec3(0, 0, 10);
        require(GunnerCrossfire.angularSeparation(target, ally, sameAngle) < 28,
                "Gunners on nearly the same ray should be detected as sharing an angle");
        require(GunnerCrossfire.crowded(sameAngle, target, List.of(ally), 28, 2.4),
                "The same-angle candidate should be crowded");
        require(!GunnerCrossfire.crowded(otherAngle, target, List.of(ally), 28, 2.4),
                "A crossfire angle should remain available");
        require(GunnerCrossfire.pick(List.of(sameAngle, otherAngle), target, List.of(ally), 28, 2.4) == 1,
                "Crossfire candidate selection should avoid an occupied angle");
        require(GunnerCrossfire.chooseSide(new Vec3(10, 0, 0), target,
                List.of(new Vec3(8, 0, 2)), 1) == -1,
                "A gunner should move away from the ally sharing its side");

        var rotated = GunnerCrossfire.rotateAround(new Vec3(10, 0, 0), target, 90);
        require(rotated.distanceTo(new Vec3(0, 0, 10)) < 1.0e-6, "Flank rotation should preserve range");
        var orbit = GunnerCrossfire.orbitPoint(new Vec3(10, 0, 0), target, 1, 90, 6, 30);
        require(orbit.distanceTo(new Vec3(0, 0, 10)) < 1.0e-6, "Orbit flanking should pick the requested side");
    }

    private static void checkCover() {
        var standable = new HashSet<BlockPos>();
        var hidden = new HashSet<BlockPos>();
        var origin = BlockPos.ZERO;
        var nearHidden = origin.offset(0, 0, 1);
        var cornerCover = origin.offset(0, 0, 3);
        var cornerPeek = cornerCover.offset(1, 0, 0);
        standable.add(nearHidden);
        standable.add(cornerCover);
        standable.add(cornerPeek);
        hidden.add(nearHidden);
        hidden.add(cornerCover);
        var probe = new GunnerCover.Probe() {
            @Override public boolean standable(BlockPos pos) {
                return standable.contains(pos);
            }

            @Override public boolean blocked(BlockPos pos, double eyeHeight) {
                return hidden.contains(pos);
            }
        };
        var coverOnly = GunnerCover.find(probe, origin, 4, 1.65, 1.65, false, 24);
        require(coverOnly != null && coverOnly.cover().equals(nearHidden),
                "Cover search should choose the nearest hard cover");
        var withPeek = GunnerCover.find(probe, origin, 4, 1.65, 1.65, true, 24);
        require(withPeek != null && withPeek.cover().equals(cornerCover)
                        && withPeek.peek() != null && withPeek.peek().equals(cornerPeek),
                "Wall-corner cover should prefer a hidden tile with an adjacent peek tile");
        require(GunnerCover.searchOrder(origin, 3, 8).size() == 8
                        && GunnerCover.searchOrder(origin, 3, 8).getFirst().equals(origin),
                "Cover search must be bounded and ordered from nearby tiles");

        var open = new GunnerCover.Probe() {
            @Override public boolean standable(BlockPos pos) {
                return true;
            }

            @Override public boolean blocked(BlockPos pos, double eyeHeight) {
                return false;
            }
        };
        require(GunnerCover.find(open, origin, 4, 1.65, 1.65, true, 24) == null,
                "Open ground should not count as hard cover");
    }

    private static void checkPosture() {
        require(GunnerPosture.proneQuota(0) == 1 && GunnerPosture.proneQuota(2) == 1
                        && GunnerPosture.proneQuota(6) == 2,
                "Prone quota must keep most squad members standing");
        var prone = GunnerPosture.dimensions(true);
        var standing = GunnerPosture.dimensions(false);
        require(prone.height() < standing.height() * 0.5F && prone.eyeHeight() < prone.height()
                        && prone.width() == standing.width(),
                "Prone must synchronize a low hitbox and eye height without shrinking width");

        var posture = new GunnerPosture();
        var enter = new GunnerPosture.Situation(true, true, true, false, 20 * 20,
                false, false, true, 2, 0, true, false, 0);
        require(posture.update(enter), "A distant sniper with a free quota should prone");
        require(!new GunnerPosture().update(new GunnerPosture.Situation(true, true, true, false, 20 * 20,
                        false, false, true, 2, 1, true, false, 0)),
                "The quota must stop every squad member from going prone");

        var hurt = new GunnerPosture.Situation(true, true, true, false, 20 * 20,
                false, true, true, 2, 0, true, false, 10);
        require(posture.update(hurt) == false, "Getting hit should stand the gunner back up");

        posture.sync(false);
        var lowCover = new GunnerPosture.Situation(true, true, false, true, 11 * 11,
                false, false, true, 0, 0, true, true, 100);
        require(posture.update(lowCover), "A distant low-cover shooter should be allowed to prone");
        var close = new GunnerPosture.Situation(true, true, false, true, 6 * 6,
                false, false, true, 0, 0, true, true, 200);
        require(!posture.update(close), "A close target should make the gunner stand");

        posture.sync(true);
        posture.requestStand();
        var blockedStand = new GunnerPosture.Situation(true, true, true, false, 20 * 20,
                false, false, false, 2, 0, true, false, 20);
        require(posture.update(blockedStand), "A gunner without headroom must remain prone instead of getting stuck");
        var freeStand = new GunnerPosture.Situation(true, true, true, false, 20 * 20,
                false, false, true, 2, 0, true, false, 21);
        require(!posture.update(freeStand), "The gunner should stand as soon as there is room");

        require(!new GunnerPosture().update(new GunnerPosture.Situation(true, false, true, false, 20 * 20,
                false, false, true, 0, 0, true, false, 300)),
                "Prone must not start without a target");

        var movingPosture = new GunnerPosture();
        movingPosture.update(enter);
        var moving = new GunnerPosture.Situation(true, true, true, false, 20 * 20,
                true, false, true, 0, 0, true, false, 12);
        require(!movingPosture.update(moving), "A prone gunner should stand before moving");
        var tooSoon = new GunnerPosture.Situation(true, true, true, false, 20 * 20,
                false, false, true, 0, 0, true, false, 13);
        require(!movingPosture.update(tooSoon), "Standing up should have a short cooldown before going prone again");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
