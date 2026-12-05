package dev.craftov.mixin;

import com.mojang.serialization.Dynamic;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LevelStorageSource.class)
abstract class LevelStorageSourceMixin {
    @ModifyVariable(method = "getLevelDataAndDimensions", at = @At("HEAD"), argsOnly = true)
    private static Dynamic<?> craftov$restoreCinderDimensionType(Dynamic<?> levelData) {
        var cinderType = levelData.get("WorldGenSettings").get("dimensions").get("craftov:cinder").get("type");
        if (!"minecraft:the_nether".equals(cinderType.asString(""))) return levelData;

        return levelData.update("WorldGenSettings", settings -> settings.update("dimensions", dimensions ->
                dimensions.update("craftov:cinder", cinder ->
                        cinder.set("type", cinder.createString("craftov:cinder")))));
    }
}
