package dev.craftov;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = Craftov.ID, value = Dist.CLIENT)
public final class RaidSquadHud {
    private static final int PANEL = 0xE6172124;
    private static final int BORDER = 0xFF577075;
    private static final int FRIEND = 0xFF9BDDE6;
    private static final int BAR_WIDTH = 182;
    private static final int MARKER_SPACING = 12;
    private static final float HALF_VIEW_ANGLE = 60.0F;
    private static final double AIM_RANGE = 192.0;
    private static double verticalFov = 70.0;
    private static boolean friendlyCrosshair;

    @SubscribeEvent
    static void registerHud(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, Craftov.id("squadmate_aim"), RaidSquadHud::renderAim);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void updateFov(ViewportEvent.ComputeFov event) {
        if (event.usedConfiguredFov()) verticalFov = event.getFOV();
    }

    @SubscribeEvent
    static void replaceExperienceHud(RenderGuiLayerEvent.Pre event) {
        boolean isBar = VanillaGuiLayers.EXPERIENCE_BAR.equals(event.getName());
        if (!isBar && !VanillaGuiLayers.EXPERIENCE_LEVEL.equals(event.getName())) return;
        var client = Minecraft.getInstance();
        var player = client.player;
        if (!visible(client, player) || player.jumpableVehicle() != null) return;
        var squad = RaidMapClient.players(client);
        if (squad.stream().noneMatch(marker -> isSquadmate(marker, player))) return;

        event.setCanceled(true);
        if (isBar) {
            renderLocator(event.getGuiGraphics(), client, player, squad,
                    event.getPartialTick().getGameTimeDeltaPartialTick(false));
        }
    }

    private static boolean visible(Minecraft client, LocalPlayer player) {
        return player != null && player.isAlive() && !player.isSpectator() && client.getCameraEntity() == player
                && !client.options.hideGui && client.screen == null && !client.getDebugOverlay().showDebugScreen();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    static void updateAim(RenderGuiLayerEvent.Pre event) {
        if (!VanillaGuiLayers.CROSSHAIR.equals(event.getName())) return;
        friendlyCrosshair = aimingAtSquadmate(event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }

    public static boolean replacesCrosshair() {
        return friendlyCrosshair;
    }

    private static boolean aimingAtSquadmate(float partialTick) {
        var client = Minecraft.getInstance();
        var player = client.player;
        if (!visible(client, player) || !client.options.getCameraType().isFirstPerson() || RaidReviveClient.downed()) return false;
        var squad = RaidMapClient.players(client);
        return squad.size() > 1 && aimsAtSquadmate(player, squad, partialTick);
    }

    private static void renderAim(GuiGraphics graphics, DeltaTracker delta) {
        if (!friendlyCrosshair) return;
        int x = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() / 2;
        for (int offset = -2; offset <= 2; offset++) {
            int row = y + offset;
            graphics.fill(x + offset, row, x + offset + 1, row + 1, 0xFFFFFFFF);
            graphics.fill(x - offset, row, x - offset + 1, row + 1, 0xFFFFFFFF);
        }
    }

    private static void renderLocator(GuiGraphics graphics, Minecraft client, LocalPlayer player,
                                      List<RaidMapPlayers.Marker> squad, float partialTick) {
        int center = graphics.guiWidth() / 2;
        int left = center - BAR_WIDTH / 2;
        int right = left + BAR_WIDTH;
        int y = graphics.guiHeight() - 27;
        var camera = client.gameRenderer.getMainCamera();
        Vec3 origin = camera.getPosition();
        float yaw = camera.getYRot();
        float pitch = camera.getXRot();
        var markers = new ArrayList<LocatorMarker>(3);
        for (var marker : squad) {
            if (!isSquadmate(marker, player)) continue;
            Vec3 offset = RaidMapClient.playerPosition(client, marker, partialTick).subtract(origin);
            float bearing = relativeBearing(offset.x, offset.z, yaw);
            if (Math.abs(bearing) > HALF_VIEW_ANGLE) continue;
            int x = center + Math.round(bearing / HALF_VIEW_ANGLE * (BAR_WIDTH / 2 - 8));
            double height = offset.y + (marker.downed() ? 0.3 : 1.5);
            double horizontalDistance = Math.hypot(offset.x, offset.z);
            double targetPitch = Math.toDegrees(Math.atan2(-height, horizontalDistance));
            double pitchDifference = targetPitch - pitch;
            int elevation = pitchDifference < -verticalFov / 2 ? 1 : pitchDifference > verticalFov / 2 ? -1 : 0;
            double distance = Double.isFinite(height) ? Math.hypot(horizontalDistance, height) : horizontalDistance;
            int radius = distance < 32 ? 3 : distance < 128 ? 2 : 1;
            markers.add(new LocatorMarker(x, radius, elevation, marker.downed()));
        }

        graphics.fill(left, y - 2, right, y + 3, PANEL);
        graphics.fill(left + 1, y, right - 1, y + 1, BORDER);
        graphics.fill(center, y - 2, center + 1, y + 3, BORDER);

        markers.sort(Comparator.comparingInt(LocatorMarker::x));
        int nextX = left + 7;
        for (int index = 0; index < markers.size(); index++) {
            var marker = markers.get(index);
            int roomForRemaining = (markers.size() - index - 1) * MARKER_SPACING;
            int x = Mth.clamp(marker.x(), nextX, right - 8 - roomForRemaining);
            drawMarker(graphics, marker, x, y);
            nextX = x + MARKER_SPACING;
        }
    }

    private static float relativeBearing(double x, double z, float yaw) {
        if (x * x + z * z < 0.25) return 0.0F;
        return Mth.wrapDegrees((float) (Math.atan2(-x, z) * Mth.RAD_TO_DEG) - yaw);
    }

    private static boolean isSquadmate(RaidMapPlayers.Marker marker, LocalPlayer player) {
        return !marker.dead() && !marker.player().equals(player.getUUID());
    }

    private static void drawMarker(GuiGraphics graphics, LocatorMarker marker, int x, int y) {
        int radius = marker.radius();
        int color = marker.downed() ? RaidReviveClient.AMBER : FRIEND;
        graphics.fill(x - radius - 1, y - radius, x + radius + 2, y + radius + 1, PANEL);
        if (marker.downed()) {
            graphics.fill(x - radius, y, x + radius + 1, y + 1, color);
            graphics.fill(x, y - radius, x + 1, y + radius + 1, color);
        } else {
            for (int dy = -radius; dy <= radius; dy++) {
                int width = radius - Math.abs(dy);
                graphics.fill(x - width, y + dy, x + width + 1, y + dy + 1, color);
            }
        }
        if (marker.elevation() != 0) {
            int arrowX = x + radius + 2;
            int tip = y - marker.elevation();
            graphics.fill(arrowX, tip, arrowX + 1, tip + 1, color);
            int base = tip + marker.elevation();
            graphics.fill(arrowX - 1, base, arrowX + 2, base + 1, color);
        }
    }

    private static boolean aimsAtSquadmate(LocalPlayer player, List<RaidMapPlayers.Marker> squad, float partialTick) {
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 end = eye.add(player.getViewVector(partialTick).scale(AIM_RANGE));
        var level = player.clientLevel;
        Entity target = null;
        for (var member : squad) {
            if (!isSquadmate(member, player)) continue;
            var teammate = level.getPlayerByUUID(member.player());
            if (teammate == null || !canBlockAim(player, teammate)) continue;
            Vec3 hit = hitPosition(teammate, eye, end, partialTick);
            if (hit != null) {
                end = hit;
                target = teammate;
            }
        }
        if (target == null || level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                player)).getType() != HitResult.Type.MISS) return false;

        for (var entity : level.getEntities(player, new AABB(eye, end).inflate(2),
                entity -> canBlockAim(player, entity))) {
            if (entity != target && hitPosition(entity, eye, end, partialTick) != null) return false;
        }
        return true;
    }

    private static boolean canBlockAim(LocalPlayer player, Entity entity) {
        return entity.isAlive() && entity.isPickable() && !entity.isSpectator() && !entity.isPassengerOfSameVehicle(player);
    }

    private static Vec3 hitPosition(Entity entity, Vec3 start, Vec3 end, float partialTick) {
        AABB box = entity.getBoundingBox().move(entity.getPosition(partialTick).subtract(entity.position()));
        return box.contains(start) ? start : box.clip(start, end).orElse(null);
    }

    private record LocatorMarker(int x, int radius, int elevation, boolean downed) {}
}
