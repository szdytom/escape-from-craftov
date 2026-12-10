package dev.craftov.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.craftov.JukeboxPlaylist;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.JukeboxSongPlayer;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(JukeboxSongPlayer.class)
abstract class JukeboxSongPlayerMixin {
    @ModifyExpressionValue(method = "spawnMusicParticles", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/phys/Vec3;atBottomCenterOf(Lnet/minecraft/core/Vec3i;)Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 craftov$showNotesAbovePlaylistChest(Vec3 position, @Local(argsOnly = true) LevelAccessor level,
                                                           @Local(argsOnly = true) BlockPos pos) {
        return JukeboxPlaylist.container(level, pos) == null ? position : position.add(0, 1, 0);
    }
}
