package dev.craftov;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.CompositeModel;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = Craftov.ID, value = Dist.CLIENT)
final class CrossbowTntClient {
    private static final ModelResourceLocation CROSSBOW = ModelResourceLocation.vanilla("crossbow", "inventory");
    private static final ModelResourceLocation DRAWN_CROSSBOW = ModelResourceLocation.standalone(
            ResourceLocation.withDefaultNamespace("item/crossbow_pulling_2"));
    private static final ModelResourceLocation TNT = ModelResourceLocation.standalone(Craftov.id("item/crossbow_tnt"));

    @SubscribeEvent
    static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(DRAWN_CROSSBOW);
        event.register(TNT);
    }

    @SubscribeEvent
    static void bakeCrossbow(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        var crossbow = models.get(CROSSBOW);
        var drawnCrossbow = models.get(DRAWN_CROSSBOW);
        var tnt = models.get(TNT);
        if (crossbow == null || drawnCrossbow == null || tnt == null) return;

        var builder = CompositeModel.Baked.builder(drawnCrossbow.useAmbientOcclusion(), drawnCrossbow.isGui3d(),
                drawnCrossbow.usesBlockLight(), drawnCrossbow.getParticleIcon(), ItemOverrides.EMPTY,
                drawnCrossbow.getTransforms());
        builder.addLayer(drawnCrossbow);
        builder.addLayer(tnt);
        var loadedCrossbow = builder.build();

        var overrides = new ItemOverrides() {
            @Override
            public @Nullable BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level,
                                                @Nullable LivingEntity entity, int seed) {
                if (stack.getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY).contains(Items.TNT)) {
                    return loadedCrossbow;
                }
                return crossbow.getOverrides().resolve(crossbow, stack, level, entity, seed);
            }
        };
        models.put(CROSSBOW, new BakedModelWrapper<>(crossbow) {
            @Override
            public ItemOverrides getOverrides() {
                return overrides;
            }
        });
    }
}
