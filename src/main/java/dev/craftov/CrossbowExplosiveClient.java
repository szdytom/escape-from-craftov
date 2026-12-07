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
final class CrossbowExplosiveClient {
    private static final ModelResourceLocation CROSSBOW = ModelResourceLocation.vanilla("crossbow", "inventory");
    private static final ModelResourceLocation DRAWN_CROSSBOW = ModelResourceLocation.standalone(
            ResourceLocation.withDefaultNamespace("item/crossbow_pulling_2"));
    private static final ModelResourceLocation TNT = ModelResourceLocation.standalone(Craftov.id("item/crossbow_tnt"));
    private static final ModelResourceLocation FIREBALL = ModelResourceLocation.standalone(Craftov.id("item/crossbow_fireball"));

    @SubscribeEvent
    static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(DRAWN_CROSSBOW);
        event.register(TNT);
        event.register(FIREBALL);
    }

    @SubscribeEvent
    static void bakeCrossbow(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        var crossbow = models.get(CROSSBOW);
        var drawnCrossbow = models.get(DRAWN_CROSSBOW);
        if (crossbow == null || drawnCrossbow == null) return;
        var loadedTnt = loadedCrossbow(drawnCrossbow, models.get(TNT));
        var loadedFireball = loadedCrossbow(drawnCrossbow, models.get(FIREBALL));

        var overrides = new ItemOverrides() {
            @Override
            public @Nullable BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level,
                                                @Nullable LivingEntity entity, int seed) {
                var projectiles = stack.getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY);
                if (loadedFireball != null && projectiles.contains(Craftov.FIREBALL.get())) return loadedFireball;
                if (loadedTnt != null && projectiles.contains(Items.TNT)) return loadedTnt;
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

    private static @Nullable BakedModel loadedCrossbow(BakedModel drawnCrossbow, @Nullable BakedModel ammo) {
        if (ammo == null) return null;
        var builder = CompositeModel.Baked.builder(drawnCrossbow.useAmbientOcclusion(), drawnCrossbow.isGui3d(),
                drawnCrossbow.usesBlockLight(), drawnCrossbow.getParticleIcon(), ItemOverrides.EMPTY,
                drawnCrossbow.getTransforms());
        builder.addLayer(drawnCrossbow);
        builder.addLayer(ammo);
        return builder.build();
    }
}
