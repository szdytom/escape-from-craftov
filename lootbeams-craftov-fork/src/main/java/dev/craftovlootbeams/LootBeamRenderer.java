package dev.craftovlootbeams;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = LootBeams.ID, value = Dist.CLIENT)
final class LootBeamRenderer {
    private static final RenderType LIGHT = RenderType.create("craftov_loot_beam", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 8192, false, true, RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_LIGHTNING_SHADER)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .createCompositeState(false));
    private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new ByteBufferBuilder(8192));

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        // Draw after Iris composites the world so beams and glow keep their own alpha gradients.
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || !LootBeamsConfig.SPEC.isLoaded()) return;
        var client = Minecraft.getInstance();
        var level = client.level;
        if (level == null || client.options.hideGui) return;

        boolean beams = LootBeamsConfig.BEAM.get();
        boolean glow = LootBeamsConfig.GLOW.get();
        boolean labels = LootBeamsConfig.LABEL.get() && client.screen == null;
        if (!beams && !glow && !labels) return;

        int lightRange = beams || glow ? LootBeamsConfig.RANGE.get() : 0;
        int labelRange = labels ? LootBeamsConfig.LABEL_RANGE.get() : 0;
        int range = Math.max(lightRange, labelRange);
        float height = LootBeamsConfig.HEIGHT.get().floatValue();
        float radius = LootBeamsConfig.WIDTH.get().floatValue() / 2;
        var camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        var items = level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(eye, 2 * range, 2 * range, 2 * range),
                LootBeamRenderer::settled);
        if (items.isEmpty()) return;

        Vec3 lookEnd = eye;
        if (labels) {
            Vec3 end = eye.add(new Vec3(camera.getLookVector()).scale(labelRange));
            lookEnd = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                    camera.getEntity())).getLocation();
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        var pose = event.getPoseStack();
        pose.pushPose();
        pose.mulPose(event.getModelViewMatrix());
        Label label = null;
        double labelDistance = Double.POSITIVE_INFINITY;

        for (ItemEntity item : items) {
            ItemStack stack = item.getItem();
            if (stack.isEmpty()) continue;
            Vec3 position = item.getPosition(partialTick);
            double distance = eye.distanceToSqr(position);
            if (distance > range * range) continue;
            Rarity rarity = stack.getRarity();
            if (!LootBeamsConfig.shows(stack, rarity)) continue;
            var style = rarity.getStyleModifier().apply(Style.EMPTY);
            int rgb = style.getColor() == null ? 0xffffff : style.getColor().getValue();

            if (lightRange > 0 && distance < lightRange * lightRange) {
                var bounds = item.getBoundingBox().inflate(radius * 3).expandTowards(0, height, 0);
                if (event.getFrustum().isVisible(bounds)) {
                    float opacity = Math.min(1, (1 - (float) Math.sqrt(distance) / lightRange) * 4);
                    pose.pushPose();
                    pose.translate(position.x - eye.x, position.y - eye.y + 0.025, position.z - eye.z);
                    var vertices = BUFFERS.getBuffer(LIGHT);
                    if (glow && item.onGround()) drawGlow(pose.last(), vertices, radius * 2.6F, rgb, opacity);
                    if (beams) drawBeam(pose.last(), vertices, height, radius, rgb, opacity);
                    pose.popPose();
                }
            }
            if (labels && distance <= labelRange * labelRange) {
                var target = item.getBoundingBox().move(position.subtract(item.position())).inflate(0.16);
                var hit = target.clip(eye, lookEnd);
                if (hit.isPresent()) {
                    double hitDistance = eye.distanceToSqr(hit.get());
                    if (hitDistance < labelDistance) {
                        label = new Label(stack, rarity, position.subtract(eye), style);
                        labelDistance = hitDistance;
                    }
                }
            }
        }
        BUFFERS.endBatch(LIGHT);
        if (label != null) drawLabel(client, pose, label);
        pose.popPose();
    }

    static boolean settled(ItemEntity item) {
        return item.onGround() || item.isInWater();
    }

    private static void drawBeam(PoseStack.Pose pose, VertexConsumer vertices, float height, float radius,
                                 int rgb, float opacity) {
        int halo = withAlpha(rgb, 90, opacity);
        int core = withAlpha(rgb, 200, opacity);
        strip(pose, vertices, height, radius, radius, halo);
        strip(pose, vertices, height, radius, -radius, halo);
        strip(pose, vertices, height * 0.82F, radius * 0.35F, radius * 0.35F, core);
        strip(pose, vertices, height * 0.82F, radius * 0.35F, -radius * 0.35F, core);
    }

    private static void strip(PoseStack.Pose pose, VertexConsumer vertices, float height, float x, float z, int color) {
        int tip = color & 0xffffff;
        vertices.addVertex(pose, -x, 0, -z).setColor(color);
        vertices.addVertex(pose, x, 0, z).setColor(color);
        vertices.addVertex(pose, x * 0.65F, height, z * 0.65F).setColor(tip);
        vertices.addVertex(pose, -x * 0.65F, height, -z * 0.65F).setColor(tip);
    }

    private static void drawGlow(PoseStack.Pose pose, VertexConsumer vertices, float radius, int rgb, float opacity) {
        int core = withAlpha(rgb, 110, opacity);
        int sides = 12;
        float previousX = radius;
        float previousZ = 0;
        for (int side = 1; side <= sides; side++) {
            double angle = 2 * Math.PI * side / sides;
            float x = radius * (float) Math.cos(angle);
            float z = radius * (float) Math.sin(angle);
            vertices.addVertex(pose, 0, 0, 0).setColor(core);
            vertices.addVertex(pose, previousX, 0, previousZ).setColor(rgb);
            vertices.addVertex(pose, x, 0, z).setColor(rgb);
            vertices.addVertex(pose, 0, 0, 0).setColor(core);
            previousX = x;
            previousZ = z;
        }
    }

    private static int withAlpha(int rgb, int alpha, float opacity) {
        return ((int) (alpha * opacity) << 24) | rgb;
    }

    private static void drawLabel(Minecraft client, PoseStack pose, Label label) {
        ItemStack stack = label.stack();
        Component name = stack.getCount() > 1
                ? Component.translatable("lootbeams_craftov.stack", stack.getHoverName(), stack.getCount())
                : stack.getHoverName();
        String rarityName = label.rarity().getSerializedName();
        Component rarity = Component.translatableWithFallback("lootbeams_craftov.rarity." + rarityName, rarityName)
                .withStyle(label.style());
        var font = client.font;
        var position = label.position();
        pose.pushPose();
        // TaCZ's bobbing ground models can extend well above the item's hitbox.
        pose.translate(position.x, position.y + 1.45, position.z);
        pose.mulPose(client.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(0.021F, -0.021F, 0.021F);
        int background = (int) (client.options.getBackgroundOpacity(0.45F) * 255) << 24;
        font.drawInBatch(name, -font.width(name) / 2F, 0, -1, false, pose.last().pose(), BUFFERS,
                Font.DisplayMode.NORMAL, background, LightTexture.FULL_BRIGHT);
        font.drawInBatch(rarity, -font.width(rarity) / 2F, font.lineHeight + 2, -1, false, pose.last().pose(),
                BUFFERS, Font.DisplayMode.NORMAL, background, LightTexture.FULL_BRIGHT);
        pose.popPose();
        BUFFERS.endBatch();
    }

    private record Label(ItemStack stack, Rarity rarity, Vec3 position, Style style) {}
}
