package dev.searchablecrates;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

@EventBusSubscriber(modid = SearchableCrates.ID, value = Dist.CLIENT)
final class LootBagRenderer extends EntityRenderer<LootBag> {
    private static final ModelResourceLocation MODEL =
            ModelResourceLocation.standalone(SearchableCrates.id("entity/loot_bag"));

    LootBagRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.3F;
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
        pose.translate(-0.5, 0, -0.5);
        client.getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffers.getBuffer(RenderType.entityCutout(getTextureLocation(bag))), null, model,
                1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(bag, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(LootBag bag) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
