package dev.craftov.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.client.input.FireSelectKey;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.theillusivec4.curios.client.KeyRegistry;

@Mixin(Options.class)
abstract class OptionsKeyMappingMixin {
    @Shadow public abstract void save();
    @Unique private boolean craftov$curiosKeyMigrated;

    @Inject(method = "processOptionsForge", at = @At("TAIL"))
    private void craftov$processCuriosKeyMigration(Options.FieldAccess fields, CallbackInfo callback) {
        craftov$curiosKeyMigrated = fields.process("craftovCuriosKeyMigrated", craftov$curiosKeyMigrated);
    }

    @Inject(method = "load(Z)V", at = @At("RETURN"))
    private void craftov$migrateCuriosKey(boolean limited, CallbackInfo callback) {
        // NeoForge reloads the saved keys after registering mod bindings.
        if (!limited || craftov$curiosKeyMigrated) return;
        craftov$curiosKeyMigrated = true;

        KeyMapping curios = KeyRegistry.openCurios;
        if (curios.getKeyModifier() != KeyModifier.NONE) return;

        KeyMapping fireSelect = FireSelectKey.FIRE_SELECT_KEY;
        InputConstants.Key legacyCuriosKey = InputConstants.Type.KEYSYM.getOrCreate(InputConstants.KEY_J);
        InputConstants.Key legacySharedKey = InputConstants.Type.KEYSYM.getOrCreate(InputConstants.KEY_G);
        boolean oldCraftovDefault = legacyCuriosKey.equals(curios.getKey());
        boolean conflictsWithFireSelect = legacySharedKey.equals(curios.getKey())
                && legacySharedKey.equals(fireSelect.getKey()) && fireSelect.getKeyModifier() == KeyModifier.NONE;
        if (!oldCraftovDefault && !conflictsWithFireSelect) return;

        curios.setKey(curios.getDefaultKey());
        KeyMapping.resetMapping();
        save();
    }
}
