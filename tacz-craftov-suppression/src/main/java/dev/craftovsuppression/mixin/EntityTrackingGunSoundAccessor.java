package dev.craftovsuppression.mixin;

import com.tacz.guns.client.sound.EntityTrackingGunSoundInstance;
import java.lang.ref.WeakReference;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = EntityTrackingGunSoundInstance.class, remap = false)
public interface EntityTrackingGunSoundAccessor {
    @Accessor("entityRef")
    WeakReference<Entity> craftovSuppression$entityRef();
}
