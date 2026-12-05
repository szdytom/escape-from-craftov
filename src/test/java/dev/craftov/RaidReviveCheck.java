package dev.craftov;

import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.LoadingModList;

public final class RaidReviveCheck {
    private static final UUID RESCUER = new UUID(0, 1);
    private static final UUID SECOND_RESCUER = new UUID(0, 2);

    public static void main(String[] args) {
        var revive = new RaidRevive(100, 0);
        require(revive.downedTicks(100) == 1800 && revive.downedTicks(1900) == 0, "90-second rescue window");
        require(revive.start(RESCUER, 110), "First rescuer can start");
        require(!revive.start(RESCUER, 120) && !revive.start(SECOND_RESCUER, 120),
                "Duplicate clicks and a second rescuer cannot change the active rescue");
        require(revive.rescuer().equals(RESCUER) && revive.rescueTicks(120) == 80, "Original progress is preserved");
        require(!revive.canComplete(199) && revive.canComplete(200), "4.5 seconds to rescue");
        require(RaidRevive.REVIVED_HEALTH == 4, "Revived player has two hearts");

        revive.interrupt();
        require(!revive.canComplete(300) && !revive.shouldEliminate(300) && revive.start(SECOND_RESCUER, 300),
                "Interruption before expiry leaves the casualty available for another rescue");
        require(revive.rescueTicks(300) == 90 && !revive.canComplete(389) && revive.canComplete(390),
                "A new rescue starts at zero progress");
        revive.interrupt();
        require(!revive.shouldEliminate(1899) && revive.shouldEliminate(1900), "Expiry eliminates an unattended casualty");
        require(!revive.start(SECOND_RESCUER, 1900), "An expired casualty cannot start a rescue");

        var atDeadline = new RaidRevive(100, 0);
        require(atDeadline.start(RESCUER, 1810), "A rescue can start 90 ticks before the deadline");
        require(!atDeadline.shouldEliminate(1900) && atDeadline.canComplete(1900),
                "A rescue can complete on the expiry tick");

        var inGrace = new RaidRevive(100, 0);
        require(inGrace.start(RESCUER, 1855), "A rescue can start shortly before the deadline");
        require(!inGrace.shouldEliminate(1900) && inGrace.rescueTicks(1900) == 45,
                "A rescue keeps its progress when the countdown reaches zero");
        require(!inGrace.start(SECOND_RESCUER, 1900) && !inGrace.canComplete(1944) && inGrace.canComplete(1945),
                "Only the original rescue can complete after expiry, on its original schedule");

        var interrupted = new RaidRevive(100, 0);
        require(interrupted.start(RESCUER, 1899), "A rescue can start on the last tick");
        require(!interrupted.shouldEliminate(1900), "The casualty remains downed at expiry during a rescue");
        interrupted.interrupt();
        require(interrupted.shouldEliminate(1900) && !interrupted.canComplete(1989)
                        && !interrupted.start(SECOND_RESCUER, 1900),
                "Interruption at expiry eliminates the casualty and prevents a new rescue");

        checkRepeatedDowns();

        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();
        var casualty = new RaidMapPlayers.Marker(new UUID(0, 3), "Casualty", 10.5, 11.5, false, true, 1700);
        var graceCasualty = new RaidMapPlayers.Marker(casualty.player(), casualty.name(), 10.5, 11.5, false, true, 0);
        var dead = new RaidMapPlayers.Marker(new UUID(0, 4), "Eliminated", 12, 13, true, false, 0);
        checkPacket(new RaidMapPlayers(List.of(casualty, dead), null));
        checkPacket(new RaidMapPlayers(List.of(graceCasualty, dead), new RaidMapPlayers.Rescue(casualty.player(), 45, 180)));
        System.out.println("Validated raid revival timing, interruption, concurrency and HUD packets.");
    }

    private static void checkRepeatedDowns() {
        int[] windows = {1800, 1500, 1200, 900, 900};
        int[] durations = {90, 120, 150, 180, 180};
        for (int previousDowns = 0; previousDowns < windows.length; previousDowns++) {
            int now = 100;
            int deadline = now + windows[previousDowns];
            int duration = durations[previousDowns];
            var revive = new RaidRevive(now, previousDowns);
            require(revive.downedTicks(now) == windows[previousDowns] && revive.downedTicks(deadline) == 0,
                    "The rescue window shrinks with repeated downs to a minimum of 45 seconds");
            require(revive.start(RESCUER, now) && revive.durationTicks() == duration && revive.rescueTicks(now) == duration,
                    "The rescue duration grows with repeated downs to a maximum of 9 seconds");
            revive.interrupt();
            int restart = deadline - 1;
            require(revive.start(SECOND_RESCUER, restart) && revive.rescueTicks(restart) == duration,
                    "Rescue attempts use the same duration throughout a down");
            require(!revive.shouldEliminate(deadline) && !revive.canComplete(restart + duration - 1)
                            && revive.canComplete(restart + duration),
                    "A late rescue can finish after the window at every duration");
        }
    }

    private static void checkPacket(RaidMapPlayers packet) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            RaidMapPlayers.CODEC.encode(buffer, packet);
            require(RaidMapPlayers.CODEC.decode(buffer).equals(packet) && !buffer.isReadable(), "Round-trip revival HUD packet");
        } finally {
            buffer.release();
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
