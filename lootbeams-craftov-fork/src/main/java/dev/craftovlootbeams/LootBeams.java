package dev.craftovlootbeams;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = LootBeams.ID, dist = Dist.CLIENT)
public final class LootBeams {
    static final String ID = "lootbeams_craftov";

    public LootBeams(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, LootBeamsConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
