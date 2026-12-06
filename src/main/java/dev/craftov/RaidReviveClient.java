package dev.craftov;

import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.event.common.GunMeleeEvent;
import com.tacz.guns.api.event.common.GunReloadEvent;
import com.tacz.guns.api.event.common.GunShootEvent;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.LogicalSide;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Craftov.ID, value = Dist.CLIENT)
final class RaidReviveClient {
    static final int AMBER = 0xFFFFC96B;
    private static final int TEXT = 0xFFF4F1E9;
    private static final int PANEL = 0xDC171D20;
    private static List<RaidMapPlayers.Marker> markers = List.of();
    private static RaidMapPlayers.Marker self;
    private static RaidMapPlayers.Rescue rescue;
    private static int totemTicks = RaidMapPlayers.NO_TOTEM;
    private static boolean totemHeld;
    private static int receivedAt;

    static void receive(RaidMapPlayers packet) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        boolean wasDowned = downed();
        markers = packet.markers();
        self = marker(player.getUUID());
        rescue = packet.rescue();
        totemTicks = packet.totemTicks();
        receivedAt = player.tickCount;
        if (downed() && !wasDowned) {
            player.setForcedPose(Pose.FALL_FLYING);
            player.setPose(Pose.FALL_FLYING);
            IClientPlayerGunOperator guns = IClientPlayerGunOperator.fromLocalPlayer(player);
            if (guns.isAim()) guns.aim(false);
        } else if (wasDowned && !downed()) {
            clearPose(player);
            totemHeld = false;
        }
    }

    static void reset() {
        if (downed()) clearPose(Minecraft.getInstance().player);
        markers = List.of();
        self = null;
        rescue = null;
        totemTicks = RaidMapPlayers.NO_TOTEM;
        totemHeld = false;
    }

    private static void clearPose(LocalPlayer player) {
        if (player != null && player.getForcedPose() == Pose.FALL_FLYING) {
            player.setForcedPose(null);
            player.setPose(Pose.STANDING);
        }
    }

    static boolean downed() {
        return self != null && self.downed();
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Pre event) {
        var client = Minecraft.getInstance();
        setTotemHeld(downed() && totemTicks != RaidMapPlayers.NO_TOTEM && client.screen == null
                && client.isWindowActive() && InputConstants.isKeyDown(client.getWindow().getWindow(), GLFW.GLFW_KEY_SPACE));
    }

    @SubscribeEvent
    static void key(InputEvent.Key event) {
        if (event.getKey() == GLFW.GLFW_KEY_SPACE && event.getAction() == GLFW.GLFW_RELEASE) setTotemHeld(false);
    }

    private static void setTotemHeld(boolean held) {
        if (totemHeld == held) return;
        totemHeld = held;
        if (!held && totemTicks > 0) totemTicks = 0;
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null && NetworkRegistry.hasChannel(connection, RaidTotem.Hold.TYPE.id())) {
            PacketDistributor.sendToServer(new RaidTotem.Hold(held));
        }
    }

    private static RaidMapPlayers.Marker marker(UUID id) {
        for (var marker : markers) {
            if (marker.player().equals(id)) return marker;
        }
        return null;
    }

    private static boolean canAimAt(Minecraft client, Player target) {
        var marker = marker(target.getUUID());
        return self != null && !self.dead() && !downed() && !client.player.isSpectator()
                && marker != null && marker.downed()
                && client.player.distanceToSqr(target) <= RaidRevive.RANGE * RaidRevive.RANGE;
    }

    private static Player target(Minecraft client) {
        if (client.player != null && client.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof Player player && canAimAt(client, player)) return player;
        return null;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void mouse(InputEvent.MouseButton.Pre event) {
        var client = Minecraft.getInstance();
        if (event.getAction() != GLFW.GLFW_PRESS || client.screen != null || !client.mouseHandler.isMouseGrabbed()) return;
        var key = InputConstants.Type.MOUSE.getOrCreate(event.getButton());
        if (!client.options.keyUse.isActiveAndMatches(key)) return;
        Player target = target(client);
        if (target != null) client.gameMode.interact(client.player, target, InteractionHand.MAIN_HAND);
        if (target != null || downed()) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void interact(InputEvent.InteractionKeyMappingTriggered event) {
        if (downed()) {
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        }
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) return;
        var client = Minecraft.getInstance();
        Player target = target(client);
        if (target == null) return;
        client.gameMode.interact(client.player, target, InteractionHand.MAIN_HAND);
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void shoot(GunShootEvent event) {
        if (event.getLogicalSide() == LogicalSide.CLIENT && downed()) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void melee(GunMeleeEvent event) {
        if (event.getLogicalSide() == LogicalSide.CLIENT && downed()) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void reload(GunReloadEvent event) {
        if (event.getLogicalSide() == LogicalSide.CLIENT && downed()) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void movement(MovementInputUpdateEvent event) {
        if (!downed()) return;
        var input = event.getInput();
        input.leftImpulse = 0;
        input.forwardImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = input.shiftKeyDown = false;
    }

    @SubscribeEvent
    static void inventory(ScreenEvent.Opening event) {
        if (downed() && event.getNewScreen() instanceof AbstractContainerScreen<?>) event.setCanceled(true);
    }

    @SubscribeEvent
    static void hideHealth(RenderGuiLayerEvent.Pre event) {
        if (downed() && VanillaGuiLayers.PLAYER_HEALTH.equals(event.getName())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void registerHud(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.BOSS_OVERLAY, Craftov.id("revive"), RaidReviveClient::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        var client = Minecraft.getInstance();
        if (client.player == null || client.screen != null || client.options.hideGui) return;
        int x = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() / 2 + 19;
        float age = Math.max(0, client.player.tickCount - receivedAt) + delta.getGameTimeDeltaPartialTick(false);

        if (downed() && ((rescue == null && totemTicks <= 0) || self.downedTicks() > age)) {
            int seconds = Math.max(0, (int) Math.ceil((self.downedTicks() - age) / 20));
            String time = seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
            drawPanel(graphics, client, x, y, Component.translatable("revive.craftov.downed", time), AMBER);
            y += 16;
        }
        if (downed() && totemTicks != RaidMapPlayers.NO_TOTEM) {
            if (totemHeld) {
                float progress = totemTicks == 0 ? 0
                        : 1 - Math.max(0, totemTicks - age) / RaidRevive.TOTEM_DURATION_TICKS;
                drawProgress(graphics, client, x, y, Component.translatable("revive.craftov.totem_using"), progress);
                y += 20;
            } else {
                Component space = InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_SPACE).getDisplayName();
                drawPanel(graphics, client, x, y, Component.translatable("revive.craftov.totem_hint", space), TEXT);
                y += 16;
            }
        }
        if (rescue != null) {
            var casualty = marker(rescue.target());
            if (casualty == null) return;
            Component label = downed() ? Component.translatable("revive.craftov.being_rescued")
                    : Component.translatable("revive.craftov.rescuing", casualty.name());
            float progress = 1 - Math.max(0, rescue.remainingTicks() - age) / rescue.durationTicks();
            drawProgress(graphics, client, x, y, label, progress);
        } else {
            Player teammate = target(client);
            if (teammate != null) drawPanel(graphics, client, x, y, Component.translatable("revive.craftov.hint",
                    client.options.keyUse.getTranslatedKeyMessage(), teammate.getDisplayName()), TEXT);
        }
    }

    private static void drawProgress(GuiGraphics graphics, Minecraft client, int x, int y, Component label, float progress) {
        int width = Math.max(102, drawPanel(graphics, client, x, y, label, TEXT));
        int start = x - width / 2;
        graphics.fill(start, y + 11, start + width, y + 14, PANEL);
        graphics.fill(start, y + 11, start + Math.round(width * Math.min(1, progress)), y + 14, AMBER);
    }

    private static int drawPanel(GuiGraphics graphics, Minecraft client, int x, int y, Component text, int color) {
        int half = (client.font.width(text) + 1) / 2 + 5;
        graphics.fill(x - half, y - 2, x + half, y + 10, PANEL);
        graphics.drawCenteredString(client.font, text, x, y, color);
        return half * 2;
    }
}
