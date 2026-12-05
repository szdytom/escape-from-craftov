package dev.craftovsuppression.mixin;

import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.util.TacHitResult;
import dev.craftovsuppression.Suppression;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityKineticBullet.class, remap = false)
abstract class KineticBulletMixin {
    @Shadow private int pierce;
    @Shadow private boolean explosion;
    @Unique private Set<UUID> craftovSuppression$signaled;

    @Inject(method = "onHitEntity", at = @At("HEAD"))
    private void craftovSuppression$onTerminalHit(TacHitResult hit, Vec3 start, Vec3 end, CallbackInfo ci) {
        // TaCZ stops at this hit when the current penetration is exhausted.
        if (pierce <= 1 || explosion) {
            craftovSuppression$signaled = Suppression.sample((EntityKineticBullet) (Object) this,
                    start, hit.getLocation(), hit.getEntity(), craftovSuppression$signaled);
        }
    }

    @Inject(method = "onHitBlock", at = @At("HEAD"))
    private void craftovSuppression$onTravel(BlockHitResult hit, Vec3 start, Vec3 end, CallbackInfo ci) {
        // TaCZ calls this for every unobstructed segment as well, with a MISS result.
        craftovSuppression$signaled = Suppression.sample((EntityKineticBullet) (Object) this,
                start, end, null, craftovSuppression$signaled);
    }
}
