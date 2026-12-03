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
        var revive = new RaidRevive(100);
        require(revive.downedTicks(100) == 1800 && revive.downedTicks(1900) == 0, "90-second rescue window");
        require(revive.start(RESCUER, 110), "First rescuer can start");
        require(!revive.start(RESCUER, 120) && !revive.start(SECOND_RESCUER, 120),
                "Duplicate clicks and a second rescuer cannot change the active rescue");
        require(revive.rescuer().equals(RESCUER) && revive.rescueTicks(120) == 80, "Original progress is preserved");
        require(!revive.canComplete(199) && revive.canComplete(200), "4.5 seconds to rescue");
        require(RaidRevive.REVIVED_HEALTH == 4, "Revived player has two hearts");

        revive.interrupt();
        require(!revive.canComplete(300) && revive.start(SECOND_RESCUER, 300), "Interrupt releases the casualty");
        require(revive.rescueTicks(300) == 90 && !revive.canComplete(389) && revive.canComplete(390),
                "A new rescue starts at zero progress");
        revive.interrupt();
        require(revive.start(RESCUER, 1810), "Rescue can start near the deadline");
        require(!revive.canComplete(1900) && !revive.canComplete(1901), "Expiry wins even when completion is on the same tick");
        revive.interrupt();
        require(!revive.start(SECOND_RESCUER, 1900), "An expired casualty cannot start a rescue");

        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();
        var casualty = new RaidMapPlayers.Marker(new UUID(0, 3), "Casualty", 10.5, 11.5, false, 1700);
        var dead = new RaidMapPlayers.Marker(new UUID(0, 4), "Eliminated", 12, 13, true, 0);
        var markers = List.of(casualty, dead);
        checkPacket(new RaidMapPlayers(markers, new RaidMapPlayers.Rescue(casualty.player(), 70)));
        checkPacket(new RaidMapPlayers(markers, null));
        System.out.println("Validated raid revival timing, interruption, concurrency and HUD packets.");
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
