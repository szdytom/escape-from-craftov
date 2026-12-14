package dev.craftov;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
        checkTotemTiming();

        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();
        checkTotemSlots();
        var casualty = new RaidMapPlayers.Marker(new UUID(0, 3), "Casualty", 10.5, 58.25, 11.5, false, true, 1700);
        var graceCasualty = new RaidMapPlayers.Marker(casualty.player(), casualty.name(), 10.5, 58.25, 11.5, false, true, 0);
        var dead = new RaidMapPlayers.Marker(new UUID(0, 4), "Eliminated", 12, 72, 13, true, false, 0);
        checkPacket(new RaidMapPlayers(List.of(casualty, dead), null, RaidMapPlayers.NO_TOTEM, null));
        checkPacket(new RaidMapPlayers(List.of(casualty), null, 0, new RaidLayout.Point(120, 340)));
        checkPacket(new RaidMapPlayers(List.of(graceCasualty, dead),
                new RaidMapPlayers.Rescue(casualty.player(), 45, 180), 12, null));
        var squad = new java.util.ArrayList<RaidMapPlayers.Marker>();
        for (int index = 0; index < RaidMapPlayers.MAX_PLAYERS; index++) {
            squad.add(new RaidMapPlayers.Marker(new UUID(0, 10 + index), "Member " + index,
                    index, 60 + index, index, false, false, 0));
        }
        checkPacket(new RaidMapPlayers(List.copyOf(squad), null, RaidMapPlayers.NO_TOTEM, null));
        checkPlayerCountLimit(squad);
        checkLegacyPacket(casualty);
        System.out.println("Validated raid revival and totem timing, interruption, eligible slots and HUD packets.");
    }

    private static void checkTotemTiming() {
        var revive = new RaidRevive(100, 0);
        require(revive.setTotemHeld(true, 110) && revive.totemTicks(110) == 30, "Totem starts with a 30-tick hold");
        require(!revive.setTotemHeld(true, 120) && revive.totemTicks(120) == 20, "Duplicate starts preserve progress");
        require(!revive.canCompleteTotem(139) && revive.canCompleteTotem(140), "Totem requires a full 1.5-second hold");
        require(revive.setTotemHeld(false, 139) && !revive.canCompleteTotem(140), "Release cancels the hold");
        require(revive.setTotemHeld(true, 141) && revive.totemTicks(141) == 30, "A new hold starts at zero progress");

        var atDeadline = new RaidRevive(100, 0);
        require(atDeadline.setTotemHeld(true, 1899) && !atDeadline.shouldEliminate(1900),
                "A hold begun before expiry can finish after the window");
        require(atDeadline.canCompleteTotem(1929), "An ongoing hold keeps its original duration after expiry");
        require(atDeadline.setTotemHeld(false, 1901) && atDeadline.shouldEliminate(1901)
                && !atDeadline.setTotemHeld(true, 1901), "Release after expiry prevents another hold");

        var concurrent = new RaidRevive(100, 0);
        require(concurrent.start(RESCUER, 110) && concurrent.setTotemHeld(true, 150),
                "A teammate rescue and totem hold can proceed concurrently");
        require(concurrent.canCompleteTotem(180) && !concurrent.canComplete(180),
                "Totem can complete first while a teammate is still rescuing");
        concurrent.setTotemHeld(false, 181);
        require(concurrent.canComplete(200), "Canceling the hold preserves teammate rescue progress");
    }

    private static void checkTotemSlots() {
        var inventory = new Inventory(null);
        var backpack = new ItemStack(Items.TOTEM_OF_UNDYING);
        var offhand = new ItemStack(Items.TOTEM_OF_UNDYING);
        inventory.armor.set(0, new ItemStack(Items.TOTEM_OF_UNDYING));
        require(RaidTotem.find(inventory).isEmpty(), "Armor slots are ineligible");
        inventory.setItem(Inventory.INVENTORY_SIZE - 1, backpack);
        require(RaidTotem.find(inventory) == backpack, "Totem in the last backpack slot is eligible");
        inventory.setItem(Inventory.SLOT_OFFHAND, offhand);
        require(RaidTotem.find(inventory) == offhand, "Offhand takes priority over backpack");
        inventory.setItem(Inventory.SLOT_OFFHAND, ItemStack.EMPTY);
        inventory.setItem(1, offhand);
        require(RaidTotem.find(inventory) == offhand, "An unselected hotbar slot is eligible");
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

    private static void checkPlayerCountLimit(List<RaidMapPlayers.Marker> fullSquad) {
        var oversized = new java.util.ArrayList<>(fullSquad);
        oversized.add(new RaidMapPlayers.Marker(new UUID(0, 100), "Extra", 0, 60, 0, false, false, 0));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            RaidMapPlayers.CODEC.encode(buffer, new RaidMapPlayers(List.copyOf(oversized), null,
                    RaidMapPlayers.NO_TOTEM, null));
            boolean rejected = false;
            try {
                RaidMapPlayers.CODEC.decode(buffer);
            } catch (DecoderException expected) {
                rejected = true;
            }
            require(rejected, "Map HUD packets reject more than 32 players");
        } finally {
            buffer.release();
        }
    }

    private static void checkLegacyPacket(RaidMapPlayers.Marker marker) {
        var waypoint = new RaidLayout.Point(120, 340);
        var rescue = new RaidMapPlayers.Rescue(marker.player(), 45, 180);
        var packet = new RaidMapPlayers(List.of(marker), rescue, 12, waypoint);
        var expected = new FriendlyByteBuf(Unpooled.buffer());
        var actual = new FriendlyByteBuf(Unpooled.buffer());
        try {
            expected.writeVarInt(1);
            expected.writeUUID(marker.player());
            expected.writeUtf(marker.name(), 64);
            expected.writeDouble(marker.x());
            expected.writeDouble(marker.z());
            expected.writeBoolean(marker.dead());
            expected.writeBoolean(marker.downed());
            expected.writeVarInt(marker.downedTicks());
            expected.writeBoolean(true);
            expected.writeUUID(rescue.target());
            expected.writeVarInt(rescue.remainingTicks());
            expected.writeVarInt(rescue.durationTicks());
            expected.writeByte(packet.totemTicks());
            expected.writeBoolean(true);
            expected.writeVarInt(waypoint.x());
            expected.writeVarInt(waypoint.z());
            RaidMapPlayers.Legacy.CODEC.encode(actual, new RaidMapPlayers.Legacy(packet));
            require(actual.equals(expected), "Legacy HUD packet retains its exact wire format");
            var decoded = RaidMapPlayers.Legacy.CODEC.decode(expected).players();
            var legacyMarker = new RaidMapPlayers.Marker(marker.player(), marker.name(), marker.x(), Double.NaN,
                    marker.z(), marker.dead(), marker.downed(), marker.downedTicks());
            require(decoded.equals(new RaidMapPlayers(List.of(legacyMarker), rescue, 12, waypoint)) && !expected.isReadable(),
                    "Legacy HUD packets use unknown elevation and retain rescue, totem, and waypoint state");
        } finally {
            expected.release();
            actual.release();
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
