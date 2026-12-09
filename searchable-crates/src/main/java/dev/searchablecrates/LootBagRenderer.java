package dev.searchablecrates;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = SearchableCrates.ID, value = Dist.CLIENT)
final class LootBagRenderer extends EntityRenderer<LootBag> {
    private static final ModelResourceLocation MODEL =
            ModelResourceLocation.standalone(SearchableCrates.id("entity/loot_bag"));
    private static final int BEAM_RANGE = 24;
    private static final float BEAM_HEIGHT = 1.4F;
    private static final float BEAM_HALF_WIDTH = 0.11F;
    private static final RenderType BEAM = RenderType.create("searchable_crates_loot_beam",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 8192, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_LIGHTNING_SHADER)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .createCompositeState(false));
    private static final MultiBufferSource.BufferSource BEAM_BUFFERS =
            MultiBufferSource.immediate(new ByteBufferBuilder(8192));

    LootBagRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.35F;
    }

    @SubscribeEvent
    static void registerModel(ModelEvent.RegisterAdditional event) {
        event.register(MODEL);
    }

    @SubscribeEvent
    static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SearchableCrates.LOOT_BAG.get(), LootBagRenderer::new);
    }

    @Override
    public void render(LootBag bag, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light) {
        var client = Minecraft.getInstance();
        var model = client.getModelManager().getModel(MODEL);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.translate(-0.5, 0, -0.5);
        client.getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffers.getBuffer(RenderType.entityCutout(getTextureLocation(bag))), null, model,
                1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(bag, yaw, partialTick, pose, buffers, light);
    }

    @SubscribeEvent
    static void renderBeams(RenderLevelStageEvent event) {
        // Draw after Iris composites the world so the beam keeps its own alpha gradient.
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        var client = Minecraft.getInstance();
        if (client.level == null || client.options.hideGui) return;

        var eye = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        pose.pushPose();
        pose.mulPose(event.getModelViewMatrix());
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        for (var bag : client.level.getEntitiesOfClass(LootBag.class,
                AABB.ofSize(eye, 2 * BEAM_RANGE, 2 * BEAM_RANGE, 2 * BEAM_RANGE), bag -> !bag.hasSearchedLoot())) {
            var position = bag.getPosition(partialTick);
            double distance = position.distanceTo(eye);
            if (distance >= BEAM_RANGE) continue;
            var bounds = bag.getBoundingBox().move(position.subtract(bag.position())).expandTowards(0, BEAM_HEIGHT, 0);
            if (!event.getFrustum().isVisible(bounds)) continue;

            float opacity = Math.min(1, (1 - (float) distance / BEAM_RANGE) * 4);
            pose.pushPose();
            pose.translate(position.x - eye.x, position.y - eye.y + bag.getBbHeight(), position.z - eye.z);
            var vertices = BEAM_BUFFERS.getBuffer(BEAM);
            drawBeam(pose.last(), vertices, BEAM_HEIGHT, BEAM_HALF_WIDTH, (int) (90 * opacity));
            drawBeam(pose.last(), vertices, BEAM_HEIGHT * 0.82F, BEAM_HALF_WIDTH * 0.35F, (int) (200 * opacity));
            pose.popPose();
        }
        pose.popPose();
        BEAM_BUFFERS.endBatch(BEAM);
    }

    private static void drawBeam(PoseStack.Pose pose, VertexConsumer vertices, float height, float width, int alpha) {
        int base = (alpha << 24) | 0xFFFFFF;
        drawStrip(pose, vertices, height, width, width, base);
        drawStrip(pose, vertices, height, width, -width, base);
    }

    private static void drawStrip(PoseStack.Pose pose, VertexConsumer vertices, float height, float x, float z, int base) {
        int tip = 0xFFFFFF;
        vertices.addVertex(pose, -x, 0, -z).setColor(base);
        vertices.addVertex(pose, x, 0, z).setColor(base);
        vertices.addVertex(pose, x * 0.65F, height, z * 0.65F).setColor(tip);
        vertices.addVertex(pose, -x * 0.65F, height, -z * 0.65F).setColor(tip);
    }

    @Override
    public ResourceLocation getTextureLocation(LootBag bag) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
