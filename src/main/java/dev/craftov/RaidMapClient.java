package dev.craftov;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.TextureAtlasStitchedEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Craftov.ID, value = Dist.CLIENT)
final class RaidMapClient {
    private static final KeyMapping MAP_KEY = new KeyMapping("key.craftov.raid_map", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, "key.categories.craftov");
    private static final ResourceLocation TEXTURE = Craftov.id("raid_map");
    private static final Component NORTH = Component.translatable("map.craftov.north");
    private static final Component[] HEADINGS = {
            NORTH, Component.translatable("map.craftov.northeast"), Component.translatable("map.craftov.east"),
            Component.translatable("map.craftov.southeast"), Component.translatable("map.craftov.south"),
            Component.translatable("map.craftov.southwest"), Component.translatable("map.craftov.west"),
            Component.translatable("map.craftov.northwest")
    };
    private static final Component SCALE = Component.translatable("map.craftov.scale", 100);
    private static final Component[] REGIONS = {
            Component.translatable("map.craftov.service"),
            Component.translatable("map.craftov.freight"),
            Component.translatable("map.craftov.bonded")
    };
    private static final int[] REGION_COLORS = {0xFF384E43, 0xFF574B3C, 0xFF57414A};
    private static final Component[] CINDER_REGIONS = {
            Component.translatable("map.craftov.ashlands"), Component.translatable("map.craftov.straits"),
            Component.translatable("map.craftov.heights")
    };
    private static final Component SNOW_SHORT = Component.translatable("map.craftov.snow_short");
    private static final Component CINDER_SHORT = Component.translatable("map.craftov.cinder_short");
    private static final int[] CINDER_REGION_COLORS = {0xFF673934, 0xFF3E5451, 0xFF4E4249};
    private static final int[] CINDER_COVER_COLORS = {0xFF513130, 0xFF823D4B, 0xFF245B58, 0xFF393640, 0xFF554B45};
    private static final int PANEL = 0xFF172124;
    private static final int BORDER = 0xFF577075;
    private static final int TEXT = 0xFFE7EDE6;
    private static final int MUTED = 0xFFAEC2BE;
    private static final int EXTRACTION = 0xFFADF78F;
    private static final int ARMORY = 0xFFFFB974;
    private static final int DEPLOYMENT = 0xFF9BDDE6;
    private static final int FIELD_TRADER = 0xFF85D99C;
    private static final int MINIMAP_AVATAR_SIZE = 8;
    private static final int MAP_AVATAR_SIZE = 12;
    private static final int[] PALETTE = palette();
    private static final RaidMinimap MINIMAP = new RaidMinimap();
    private static RaidMap map = RaidMap.EMPTY;
    private static List<RaidMapPlayers.Marker> players = List.of();
    private static RaidWaypoint waypoint;
    private static ShaderInstance fallenAvatarShader;

    @SubscribeEvent
    public static void registerKey(RegisterKeyMappingsEvent event) {
        event.register(MAP_KEY);
    }

    @SubscribeEvent
    public static void registerHud(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.BOSS_OVERLAY, Craftov.id("minimap"), RaidMapClient::renderHud);
    }

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(), Craftov.id("fallen_avatar"),
                DefaultVertexFormat.POSITION_TEX), shader -> fallenAvatarShader = shader);
    }

    @SubscribeEvent
    public static void stitched(TextureAtlasStitchedEvent event) {
        if (event.getAtlas().location().equals(TextureAtlas.LOCATION_BLOCKS)) MINIMAP.refreshColors();
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        boolean available = available(client);
        if (client.screen instanceof MapScreen && !available) client.setScreen(null);
        if (available && client.screen == null && !client.options.hideGui) MINIMAP.tick(client, map);
        while (MAP_KEY.consumeClick()) {
            if (available && client.screen == null) client.setScreen(new MapScreen());
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        receive(RaidMap.EMPTY);
    }

    @SubscribeEvent
    public static void renderWorld(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || waypoint == null) return;
        var client = Minecraft.getInstance();
        if (available(client) && !client.options.hideGui) waypoint.renderBeam(client, event);
    }

    @SubscribeEvent
    public static void cinderFog(ViewportEvent.RenderFog event) {
        var client = Minecraft.getInstance();
        if (!available(client) || map.destination() != RaidDestination.CINDER
                || event.getMode() != FogRenderer.FogMode.FOG_TERRAIN
                || event.getType() != FogType.NONE) return;
        if (event.getCamera().getEntity() instanceof LivingEntity viewer
                && (viewer.hasEffect(MobEffects.BLINDNESS) || viewer.hasEffect(MobEffects.DARKNESS))) return;
        float far = Math.min(150, client.options.getEffectiveRenderDistance() * 14.0F);
        // Show the far bank through the haze so a bridge entrance can be read from the approach.
        event.setNearPlaneDistance(far * 0.42F);
        event.setFarPlaneDistance(far);
        event.setCanceled(true);
    }

    static void receive(RaidMap incoming) {
        var client = Minecraft.getInstance();
        var textures = client.getTextureManager();
        if (incoming.isEmpty()) {
            if (!map.isEmpty()) textures.release(TEXTURE);
            MINIMAP.clear(client);
            players = List.of();
            RaidReviveClient.reset();
            waypoint = null;
        } else {
            int size = incoming.size();
            var image = new NativeImage(size, size, false);
            for (int z = 0; z < size; z++) {
                for (int x = 0; x < size; x++) {
                    int tile = Byte.toUnsignedInt(incoming.terrain()[z * size + x]);
                    image.setPixelRGBA(x, z, tile < PALETTE.length ? PALETTE[tile] : PALETTE[RaidMap.WATER]);
                }
            }
            var texture = new DynamicTexture(image);
            texture.setFilter(true, false);
            textures.register(TEXTURE, texture);
        }
        map = incoming;
    }

    static void receive(RaidMapPlayers incoming) {
        if (!map.isEmpty()) {
            players = incoming.markers();
            var point = incoming.waypoint();
            waypoint = point == null ? null : new RaidWaypoint(point.x(), point.z());
            RaidReviveClient.receive(incoming);
        }
    }

    static List<RaidMapPlayers.Marker> players(Minecraft client) {
        return available(client) ? players : List.of();
    }

    private static boolean available(Minecraft client) {
        return !map.isEmpty() && client.player != null && client.level != null
                && RaidDestination.isArena(client.level.dimension());
    }

    private static int[] palette() {
        var colors = new int[RaidMap.SNOW_WALL + 1];
        for (int region = 0; region < REGION_COLORS.length; region++) {
            int base = REGION_COLORS[region];
            for (int shade = 0; shade < RaidMap.LAND_SHADES; shade++) {
                colors[region * RaidMap.LAND_SHADES + shade] = FastColor.ABGR32.fromArgb32(
                        FastColor.ARGB32.lerp(shade / 12.0F, base, 0xFFA7A391));
            }
        }
        colors[RaidMap.WATER] = FastColor.ABGR32.fromArgb32(0xFF314D64);
        colors[RaidMap.ROAD] = FastColor.ABGR32.fromArgb32(0xFFB6AD97);
        colors[RaidMap.BRIDGE] = FastColor.ABGR32.fromArgb32(0xFFE0BD86);
        for (int cover = 0; cover < CINDER_COVER_COLORS.length; cover++) {
            for (int shade = 0; shade < RaidMap.LAND_SHADES; shade++) {
                colors[RaidMap.CINDER_LAND + cover * RaidMap.LAND_SHADES + shade] = FastColor.ABGR32.fromArgb32(
                        FastColor.ARGB32.lerp(shade / 14.0F, CINDER_COVER_COLORS[cover], 0xFFAA9292));
            }
        }
        colors[RaidMap.LAVA] = FastColor.ABGR32.fromArgb32(0xFFFF6B30);
        colors[RaidMap.FORTRESS] = FastColor.ABGR32.fromArgb32(0xFFF6D5A2);
        colors[RaidMap.SNOW] = FastColor.ABGR32.fromArgb32(0xFFBACBD3);
        colors[RaidMap.SNOW_HIGH] = FastColor.ABGR32.fromArgb32(0xFF738A9A);
        colors[RaidMap.ICE] = FastColor.ABGR32.fromArgb32(0xFF599AB9);
        colors[RaidMap.SNOW_WALL] = FastColor.ABGR32.fromArgb32(0xFF303D49);
        colors[RaidMap.SNOW_ROAD] = FastColor.ABGR32.fromArgb32(0xFF66747C);
        return colors;
    }

    private static void renderHud(GuiGraphics graphics, DeltaTracker delta) {
        var client = Minecraft.getInstance();
        if (!available(client) || client.options.hideGui || client.screen != null || client.getDebugOverlay().showDebugScreen()) return;
        int size = Math.min(104, Math.min(graphics.guiWidth() / 4, graphics.guiHeight() / 3));
        if (size < 48) return;
        float partialTick = delta.getGameTimeDeltaPartialTick(false);
        var position = client.player.getPosition(partialTick);
        float yaw = client.player.getViewYRot(partialTick);
        var view = new View(9, 21, size, position.x - RaidMinimap.SPAN / 2.0,
                position.z - RaidMinimap.SPAN / 2.0, RaidMinimap.SPAN, 180 - yaw);
        int bottom = view.top + size;
        graphics.fill(6, 6, view.left + size + 3, bottom + 15, PANEL);
        graphics.renderOutline(6, 6, size + 6, size + 30, BORDER);
        var font = client.font;
        var heading = HEADINGS[Math.floorMod(Math.round(yaw / 45) + 4, HEADINGS.length)];
        int titleWidth = size - font.width(heading) - 5;
        var title = map.destination().title();
        if (font.width(title) > titleWidth) {
            title = switch (map.destination()) {
                case YARD -> title;
                case CINDER -> CINDER_SHORT;
                case SNOW -> SNOW_SHORT;
            };
        }
        graphics.drawString(font, font.plainSubstrByWidth(title.getString(), titleWidth), view.left, 10, TEXT, false);
        graphics.drawString(font, heading, view.left + size - font.width(heading), 10, MUTED, false);
        graphics.enableScissor(view.left, view.top, view.left + size, bottom);
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(view.centerX(), view.centerZ(), 0);
        pose.mulPose(Axis.ZP.rotationDegrees(view.rotation));
        pose.pushPose();
        float scale = (float) size / RaidMinimap.SPAN;
        pose.scale(scale, scale, 1);
        MINIMAP.draw(graphics, position.x, position.z);
        pose.popPose();
        pose.translate(-view.centerX(), -view.centerZ(), 0);
        drawSites(graphics, view, false);
        pose.popPose();
        drawLandmarks(graphics, font, view, false);
        drawPlayers(graphics, client, view, partialTick, MINIMAP_AVATAR_SIZE);
        drawWaypoint(graphics, view, true);
        graphics.disableScissor();
        drawBorder(graphics, view);
        Component hint = Component.translatable("map.craftov.open", MAP_KEY.getTranslatedKeyMessage());
        if (font.width(hint) > size) hint = MAP_KEY.getTranslatedKeyMessage();
        graphics.drawString(font, font.plainSubstrByWidth(hint.getString(), size), view.left, bottom + 3, MUTED, false);
    }


    private record MapPoint(int x, int z) {}

    private record View(int left, int top, int size, double minX, double minZ, int span, float rotation) {
        View(int left, int top, int size) {
            this(left, top, size, 0, 0, map.destination().edge, 0);
        }

        int x(double block) { return left + Mth.floor((block - minX) * size / span); }
        int z(double block) { return top + Mth.floor((block - minZ) * size / span); }
        double centerX() { return left + size / 2.0; }
        double centerZ() { return top + size / 2.0; }

        MapPoint point(double x, double z) {
            if (rotation == 0) return new MapPoint(x(x), z(z));
            double dx = (x - minX) * size / span - size / 2.0;
            double dz = (z - minZ) * size / span - size / 2.0;
            double angle = Math.toRadians(rotation);
            return new MapPoint(Mth.floor(centerX() + dx * Math.cos(angle) - dz * Math.sin(angle)),
                    Mth.floor(centerZ() + dx * Math.sin(angle) + dz * Math.cos(angle)));
        }

        boolean contains(MapPoint point) {
            return contains(point.x, point.z);
        }

        boolean contains(double x, double z) {
            return x >= left && x < left + size && z >= top && z < top + size;
        }
    }

    private static void drawWaypoint(GuiGraphics graphics, View view, boolean showDirection) {
        if (waypoint == null) return;
        var point = view.point(waypoint.x() + 0.5, waypoint.z() + 0.5);
        double dx = point.x - view.centerX();
        double dz = point.z - view.centerZ();
        double reach = Math.max(Math.abs(dx), Math.abs(dz));
        double inset = view.size / 2.0 - 7;
        if (showDirection && reach > inset) {
            // Intersect the bearing with the inset square so the arrow stays inside the map.
            double factor = inset / reach;
            RaidWaypoint.drawArrow(graphics, view.centerX() + dx * factor, view.centerZ() + dz * factor, dx, dz);
        } else {
            RaidWaypoint.drawPin(graphics, point.x, point.z);
        }
    }

    private static void drawSites(GuiGraphics graphics, View view, boolean full) {
        double margin = full ? 0 : view.span * 0.21;
        for (var site : map.sites()) {
            if (site.kind() == RaidMap.Kind.FORTRESS_BRIDGE || site.kind() == RaidMap.Kind.OBJECTIVE) continue;
            var bounds = site.bounds();
            if (bounds.maxX() <= view.minX - margin || bounds.minX() >= view.minX + view.span + margin
                    || bounds.maxZ() <= view.minZ - margin || bounds.minZ() >= view.minZ + view.span + margin) continue;
            int x = view.x(bounds.minX());
            int z = view.z(bounds.minZ());
            int width = Math.max(1, view.x(bounds.maxX()) - x);
            int height = Math.max(1, view.z(bounds.maxZ()) - z);
            boolean building = site.kind() == RaidMap.Kind.BUILDING || site.kind().landmark();
            if (full) {
                graphics.fill(x, z, x + width, z + height, building ? 0xFF294044 : 0x56303A3A);
                graphics.renderOutline(x, z, width, height, building ? 0xFFC2CDCA : 0xFFADA58E);
            } else {
                graphics.renderOutline(x, z, width, height, building ? 0xAEC2CDCA : 0xB4E4CA93);
            }
        }
    }

    private static void drawLandmarks(GuiGraphics graphics, Font font, View view, boolean full) {
        var occupied = full ? new ArrayList<RaidLayout.Rect>() : null;
        if (occupied != null) {
            for (var site : map.sites()) {
                if (!site.kind().landmark()) continue;
                var point = view.point(site.anchor().x() + 0.5, site.anchor().z() + 0.5);
                occupied.add(new RaidLayout.Rect(point.x - 4, point.z - 4, point.x + 5, point.z + 5));
            }
        }
        for (var site : map.sites()) {
            if (!site.kind().landmark()) continue;
            var point = view.point(site.anchor().x() + 0.5, site.anchor().z() + 0.5);
            if (!view.contains(point)) continue;
            int color = switch (site.kind()) {
                case OBJECTIVE -> 0xFFF6C26B;
                case WEST_EXIT, EAST_EXIT -> EXTRACTION;
                case ARMORY, CITADEL, LAB -> ARMORY;
                case METRO -> 0xFFDBA654;
                case FROZEN_LAKE, SNOW_PEAK -> 0xFF76BDDC;
                case FIELD_TRADER -> FIELD_TRADER;
                default -> DEPLOYMENT;
            };
            drawMarker(graphics, point.x, point.z, color, site.kind().extraction());
            if (occupied != null && site.kind() != RaidMap.Kind.OBJECTIVE) {
                drawLabel(graphics, font, view, siteName(site), point, color, occupied);
            }
        }
    }

    private static void drawBorder(GuiGraphics graphics, View view) {
        graphics.renderOutline(view.left - 1, view.top - 1, view.size + 2, view.size + 2, BORDER);
    }

    private static void drawPlayers(GuiGraphics graphics, Minecraft client, View view, float partialTick, int size) {
        for (var marker : players) {
            if (marker.player().equals(client.player.getUUID())) continue;
            var point = playerPoint(client, view, marker, partialTick);
            if (!view.contains(point)) continue;
            var info = client.player.connection.getPlayerInfo(marker.player());
            var skin = info == null ? DefaultPlayerSkin.get(marker.player()) : info.getSkin();
            drawAvatar(graphics, point, skin, size, marker.dead(), marker.downed());
        }
        var position = client.player.getPosition(partialTick);
        var point = view.point(position.x, position.z);
        if (view.contains(point)) {
            boolean downed = players.stream().anyMatch(marker -> marker.downed() && marker.player().equals(client.player.getUUID()));
            drawAvatar(graphics, point, client.player.getSkin(), size, false, downed);
        }
    }

    private static void drawAvatar(GuiGraphics graphics, MapPoint point, PlayerSkin skin, int size, boolean dead, boolean downed) {
        int x = point.x - size / 2;
        int z = point.z - size / 2;
        if (!dead) {
            PlayerFaceRenderer.draw(graphics, skin, x, z, size);
            if (downed) {
                graphics.renderOutline(x - 1, z - 1, size + 2, size + 2, RaidReviveClient.AMBER);
                int badgeX = x + size - 2;
                int badgeY = z + size - 2;
                graphics.fill(badgeX - 2, badgeY - 2, badgeX + 3, badgeY + 3, PANEL);
                graphics.fill(badgeX - 2, badgeY, badgeX + 3, badgeY + 1, RaidReviveClient.AMBER);
                graphics.fill(badgeX, badgeY - 2, badgeX + 1, badgeY + 3, RaidReviveClient.AMBER);
            }
            return;
        }

        RenderSystem.setShaderTexture(0, skin.texture());
        RenderSystem.setShader(() -> fallenAvatarShader);
        RenderSystem.enableBlend();
        var pose = graphics.pose().last().pose();
        var quad = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        quad.addVertex(pose, x, z, 0).setUv(0, 0);
        quad.addVertex(pose, x, z + size, 0).setUv(0, 1);
        quad.addVertex(pose, x + size, z + size, 0).setUv(1, 1);
        quad.addVertex(pose, x + size, z, 0).setUv(1, 0);
        BufferUploader.drawWithShader(quad.buildOrThrow());
        RenderSystem.disableBlend();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
    }

    private static MapPoint playerPoint(Minecraft client, View view, RaidMapPlayers.Marker marker, float partialTick) {
        var position = playerPosition(client, marker, partialTick);
        return view.point(position.x, position.z);
    }

    static Vec3 playerPosition(Minecraft client, RaidMapPlayers.Marker marker, float partialTick) {
        if (!marker.dead() && !marker.downed()) {
            var player = client.level.getPlayerByUUID(marker.player());
            if (player != null && !player.isSpectator()) {
                return player.getPosition(partialTick);
            }
        }
        return new Vec3(marker.x(), marker.y(), marker.z());
    }

    private static Component avatarLabel(Minecraft client, View view, float partialTick, int mouseX, int mouseY) {
        if (!view.contains(mouseX, mouseY)) return null;
        var position = client.player.getPosition(partialTick);
        if (overAvatar(view, view.point(position.x, position.z), mouseX, mouseY)) {
            for (var marker : players) {
                if (marker.player().equals(client.player.getUUID()) && marker.downed()) {
                    return Component.translatable("map.craftov.downed", marker.name());
                }
            }
            return client.player.getName();
        }
        for (var marker : players.reversed()) {
            if (marker.player().equals(client.player.getUUID())) continue;
            if (overAvatar(view, playerPoint(client, view, marker, partialTick), mouseX, mouseY)) {
                if (marker.dead()) return Component.translatable("map.craftov.fallen", marker.name());
                if (marker.downed()) return Component.translatable("map.craftov.downed", marker.name());
                return Component.literal(marker.name());
            }
        }
        return null;
    }

    private static boolean overAvatar(View view, MapPoint point, int mouseX, int mouseY) {
        int radius = MAP_AVATAR_SIZE / 2;
        return view.contains(point) && mouseX >= point.x - radius && mouseX < point.x + radius
                && mouseY >= point.z - radius && mouseY < point.z + radius;
    }

    private static void drawMarker(GuiGraphics graphics, int x, int z, int color, boolean exit) {
        graphics.fill(x - 4, z - 4, x + 5, z + 5, PANEL);
        graphics.renderOutline(x - 3, z - 3, 7, 7, color);
        if (exit) {
            graphics.fill(x + 3, z - 1, x + 4, z + 2, PANEL);
            graphics.fill(x, z, x + 5, z + 1, color);
        } else {
            graphics.fill(x - 1, z - 1, x + 2, z + 2, color);
        }
    }

    private static void drawLabel(GuiGraphics graphics, Font font, View view, Component label, MapPoint anchor,
                                  int color, List<RaidLayout.Rect> occupied) {
        int width = font.width(label);
        int minX = view.left + 2;
        int maxX = view.left + view.size - width - 2;
        if (maxX < minX) return;
        int x = anchor.x;
        int z = anchor.z;
        int centerX = Mth.clamp(x - width / 2, minX, maxX);
        for (var point : List.of(new MapPoint(x + 7, z - 4), new MapPoint(x - 6 - width, z - 4),
                new MapPoint(centerX, z + 7), new MapPoint(centerX, z - 13))) {
            if (point.x < minX || point.x > maxX || point.z < view.top + 2 || point.z > view.top + view.size - 9) {
                continue;
            }
            var box = new RaidLayout.Rect(point.x - 2, point.z - 2, point.x + width + 2, point.z + 9);
            if (occupied.stream().anyMatch(box::overlaps)) continue;
            occupied.add(box);
            graphics.fill(box.minX(), box.minZ(), box.maxX(), box.maxZ(), PANEL);
            graphics.drawString(font, label, point.x, point.z, color, false);
            return;
        }
    }

    private static Component siteName(RaidMap.Site site) {
        if (site.kind() == RaidMap.Kind.OBJECTIVE) return QuestBook.objective(site.name());
        if (!site.name().isEmpty()) {
            return Component.translatableWithFallback("map.craftov.site." + site.name(), site.name().replace('_', ' '));
        }
        return Component.translatable("map.craftov." + site.kind().name().toLowerCase(Locale.ROOT));
    }

    private static final class MapScreen extends Screen {
        private static final int HEADER = 32;
        private static final int FOOTER = 36;
        private static final int LEFT_BUTTON = GLFW.GLFW_MOUSE_BUTTON_LEFT;
        private static final int RIGHT_BUTTON = GLFW.GLFW_MOUSE_BUTTON_RIGHT;
        private static final Component WAYPOINT_CONTROLS = Component.translatable("map.craftov.waypoint_controls");

        MapScreen() {
            super(map.destination().title());
        }

        private View mapView() {
            int size = Math.min(540, Math.min(width - 24, height - HEADER - FOOTER - 10));
            return new View((width - size) / 2, (height - size + HEADER - FOOTER) / 2, size);
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(0, 0, width, height, 0xB8172124);
            var view = mapView();
            int size = view.size;
            if (size < 48 || !available(minecraft)) return;
            int x = view.left;
            int y = view.top;
            int end = x + size;
            int bottom = y + size;

            graphics.fill(x - 8, y - HEADER, end + 8, bottom + FOOTER, PANEL);
            graphics.renderOutline(x - 8, y - HEADER, size + 16, size + HEADER + FOOTER, BORDER);
            graphics.drawString(font, map.destination().title(), x, y - 25, TEXT, false);
            graphics.drawString(font, NORTH, end - font.width(NORTH), y - 25, TEXT, false);
            boolean cinder = map.destination() == RaidDestination.CINDER;
            var regions = map.destination() == RaidDestination.SNOW
                    ? new Component[]{Component.translatable("map.craftov.frozen_lake"), Component.translatable("map.craftov.lab"),
                            Component.translatable("map.craftov.metro")}
                    : cinder ? CINDER_REGIONS : REGIONS;
            var colors = map.destination() == RaidDestination.SNOW
                    ? new int[]{0xFF3C6276, 0xFF556776, 0xFF57524A} : cinder ? CINDER_REGION_COLORS : REGION_COLORS;
            for (int region = 0; region < regions.length; region++) {
                int left = x + size * region / regions.length;
                int right = x + size * (region + 1) / regions.length - 1;
                String name = font.plainSubstrByWidth(regions[region].getString(), right - left - 4);
                graphics.fill(left, y - 13, right, y - 2, colors[region]);
                graphics.drawString(font, name, left + (right - left - font.width(name)) / 2, y - 12, TEXT, false);
            }
            graphics.blit(TEXTURE, view.left, view.top, view.size, view.size,
                    0, 0, map.size(), map.size(), map.size(), map.size());
            drawSites(graphics, view, true);
            drawLandmarks(graphics, font, view, true);
            float markerPartialTick = minecraft.getTimer().getGameTimeDeltaPartialTick(false);
            graphics.enableScissor(x, y, end, bottom);
            drawPlayers(graphics, minecraft, view, markerPartialTick, MAP_AVATAR_SIZE);
            graphics.disableScissor();
            drawBorder(graphics, view);
            drawWaypoint(graphics, view, false);

            var closeEsc = Component.translatable("map.craftov.close_esc");
            var close = MAP_KEY.matchesMouse(LEFT_BUTTON) || MAP_KEY.matchesMouse(RIGHT_BUTTON) ? closeEsc
                    : Component.translatable("map.craftov.close", MAP_KEY.getTranslatedKeyMessage());
            int scaleWidth = size * 100 / map.destination().edge;
            if (font.width(close) + scaleWidth + font.width(SCALE) + 12 <= size) {
                graphics.drawString(font, close, x, bottom + 8, MUTED, false);
                int bar = end - font.width(SCALE) - scaleWidth - 5;
                graphics.fill(bar, bottom + 12, bar + scaleWidth, bottom + 13, MUTED);
                graphics.fill(bar, bottom + 10, bar + 1, bottom + 15, MUTED);
                graphics.fill(bar + scaleWidth - 1, bottom + 10, bar + scaleWidth, bottom + 15, MUTED);
                graphics.drawString(font, SCALE, bar + scaleWidth + 5, bottom + 8, MUTED, false);
            } else {
                graphics.drawString(font, closeEsc, x, bottom + 8, MUTED, false);
            }
            graphics.drawString(font, font.plainSubstrByWidth(WAYPOINT_CONTROLS.getString(), size),
                    x, bottom + 21, RaidWaypoint.COLOR, false);

            if (waypoint != null) {
                var point = view.point(waypoint.x() + 0.5, waypoint.z() + 0.5);
                if (Math.abs(point.x - mouseX) <= 5 && Math.abs(point.z - mouseY) <= 5) {
                    graphics.renderTooltip(font, Component.translatable("map.craftov.waypoint", waypoint.x(), waypoint.z()),
                            mouseX, mouseY);
                    return;
                }
            }
            var playerLabel = avatarLabel(minecraft, view, markerPartialTick, mouseX, mouseY);
            if (playerLabel != null) {
                graphics.renderTooltip(font, playerLabel, mouseX, mouseY);
                return;
            }
            for (var site : map.sites()) {
                if (site.kind().landmark()) {
                    var marker = view.point(site.anchor().x() + 0.5, site.anchor().z() + 0.5);
                    if (Math.abs(marker.x - mouseX) <= 5 && Math.abs(marker.z - mouseY) <= 5) {
                        graphics.renderTooltip(font, siteName(site), mouseX, mouseY);
                        break;
                    }
                    continue;
                }
                if (site.kind() == RaidMap.Kind.BUILDING && site.name().isEmpty()) continue;
                var bounds = site.bounds();
                if (mouseX >= view.x(bounds.minX()) && mouseX < view.x(bounds.maxX())
                        && mouseY >= view.z(bounds.minZ()) && mouseY < view.z(bounds.maxZ())) {
                    graphics.renderTooltip(font, siteName(site), mouseX, mouseY);
                    break;
                }
            }
        }

        @Override
        public boolean keyPressed(int key, int scanCode, int modifiers) {
            if (!MAP_KEY.matches(key, scanCode)) return super.keyPressed(key, scanCode, modifiers);
            onClose();
            return true;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button == RIGHT_BUTTON) {
                PacketDistributor.sendToServer(new RaidWaypointRequest(null));
                return true;
            }
            if (button == LEFT_BUTTON) {
                var view = mapView();
                if (view.size >= 48 && available(minecraft) && view.contains(mouseX, mouseY)) {
                    PacketDistributor.sendToServer(new RaidWaypointRequest(new RaidLayout.Point(
                            Mth.floor((mouseX - view.left) * map.destination().edge / view.size),
                            Mth.floor((mouseY - view.top) * map.destination().edge / view.size))));
                    return true;
                }
                return super.mouseClicked(mouseX, mouseY, button);
            }
            if (!MAP_KEY.matchesMouse(button)) return super.mouseClicked(mouseX, mouseY, button);
            onClose();
            return true;
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
