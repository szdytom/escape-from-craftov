package dev.craftov.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import dev.craftov.JukeboxPlaylist;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(JukeboxBlockEntity.class)
abstract class JukeboxBlockEntityMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private static void craftov$startPlaylist(Level level, BlockPos pos, BlockState state, JukeboxBlockEntity jukebox,
                                              CallbackInfo callback) {
        if (level instanceof ServerLevel server) JukeboxPlaylist.advance(server, jukebox);
    }

    @Inject(method = "onSongChanged", at = @At("HEAD"))
    private void craftov$keepPlaylistPlaying(CallbackInfo callback) {
        var jukebox = (JukeboxBlockEntity) (Object) this;
        // Advance before vanilla notifies redstone that playback stopped between records.
        if (jukebox.getLevel() instanceof ServerLevel server && !jukebox.getTheItem().isEmpty()) {
            JukeboxPlaylist.advance(server, jukebox);
        }
    }

    @WrapWithCondition(method = "notifyItemChangedInJukebox", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/Level;gameEvent(Lnet/minecraft/core/Holder;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/gameevent/GameEvent$Context;)V"))
    private boolean craftov$signalRecordRemoval(Level level, Holder<GameEvent> event, BlockPos pos,
                                                GameEvent.Context context, @Local(argsOnly = true) boolean hasRecord) {
        return !hasRecord || JukeboxPlaylist.container(level, pos) == null;
    }

    @ModifyExpressionValue(method = "popOutTheItem", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/phys/Vec3;offsetRandom(Lnet/minecraft/util/RandomSource;F)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 craftov$ejectAbovePlaylistChest(Vec3 position) {
        var jukebox = (JukeboxBlockEntity) (Object) this;
        var pos = jukebox.getBlockPos();
        return JukeboxPlaylist.container(jukebox.getLevel(), pos) == null
                ? position : Vec3.atBottomCenterOf(pos).add(0, 2.2F, 0);
    }
}
