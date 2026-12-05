package dev.searchablecrates;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = SearchableCrates.ID, value = Dist.CLIENT)
final class CrateScreen extends AbstractContainerScreen<CrateMenu> {
    private static final ResourceLocation BACKGROUND =
            ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");

    CrateScreen(CrateMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 114 + menu.rows() * 18;
        inventoryLabelY = imageHeight - 94;
    }

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(SearchableCrates.CRATE_MENU.get(), CrateScreen::new);
    }

    static void playReveal(CrateReveal reveal) {
        var minecraft = Minecraft.getInstance();
        if (!(minecraft.screen instanceof CrateScreen screen) || screen.menu.containerId != reveal.containerId()) return;
        var sounds = minecraft.getSoundManager();
        switch (reveal.rarity()) {
            case RARE -> sounds.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 1.1F, 0.35F));
            case EPIC -> {
                var chime = SoundEvents.NOTE_BLOCK_CHIME.value();
                sounds.play(SimpleSoundInstance.forUI(chime, 1.0F, 0.40F));
                sounds.playDelayed(SimpleSoundInstance.forUI(chime, 1.26F, 0.40F), 3);
            }
            default -> sounds.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.20F));
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int searchHeight = 17 + menu.rows() * 18;
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, searchHeight);
        graphics.blit(BACKGROUND, leftPos, topPos + searchHeight, 0, 126, imageWidth, 96);
        for (int index = menu.revealed(); index < menu.searchable(); index++) {
            int x = leftPos + 8 + index % 9 * 18;
            int y = topPos + 18 + index / 9 * 18;
            boolean current = index == menu.revealed();
            graphics.fill(x, y, x + 16, y + 16, current ? 0xff424746 : 0xff555958);
            graphics.drawCenteredString(font, "?", x + 8, y + 4, 0xffe2dfd1);
            if (current) {
                graphics.fill(x, y + 14, x + 16, y + 16, 0xff272c2b);
                graphics.fill(x, y + 14, x + menu.progress() * 16 / 100, y + 16, 0xffe2b666);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        if (menu.revealed() < menu.searchable()) {
            var counter = Component.translatable("menu.searchable_crates.progress", menu.revealed(), menu.searchable());
            int x = imageWidth - 8 - font.width(counter);
            if (x >= titleLabelX + font.width(title) + 4) {
                graphics.drawString(font, counter, x, titleLabelY, 0x404040, false);
            }
        }
    }
}
