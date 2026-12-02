package dev.craftovweight;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;

final class WeightBar {
    private static final int HEIGHT = 34;
    private static final int PADDING = 7;
    private static final int NORMAL = 0xFF89C8B4;
    private static final int BURDENED = 0xFFE3C560;
    private static final int OVERLOADED = 0xFFF29D5F;
    private static final int IMMOBILE = 0xFFF47F79;

    static void render(GuiGraphics graphics, Font font, AbstractContainerScreen<?> screen, WeightRules.Thresholds thresholds,
                       long carried, Component status) {
        int left = screen.getGuiLeft();
        int width = screen.getXSize();
        int top = screen.getGuiTop() + screen.getYSize() + 3;
        if (top + HEIGHT > graphics.guiHeight()) top = Math.max(0, screen.getGuiTop() - HEIGHT - 3);
        graphics.fill(left, top, left + width, top + HEIGHT, 0xFF20272B);
        graphics.renderOutline(left, top, width, HEIGHT, 0xFF54636B);
        graphics.drawString(font, status, left + PADDING, top + 4, 0xFFFFFFFF, false);

        int start = left + PADDING;
        int end = left + width - PADDING - 1;
        int one = start + (end - start) / 3;
        int two = start + (end - start) * 2 / 3;
        int track = top + 15;
        long a = thresholds.burdened();
        long b = thresholds.overloaded();
        long c = thresholds.immobile();
        drawBand(graphics, track, start, one, carried, 0, a, NORMAL, 0xFF354A48);
        drawBand(graphics, track, one, two, carried, a, b, BURDENED, 0xFF504835);
        drawBand(graphics, track, two, end, carried, b, c, OVERLOADED, 0xFF514037);

        graphics.fill(one, track - 1, one + 1, track + 7, BURDENED);
        graphics.fill(two, track - 1, two + 1, track + 7, OVERLOADED);
        graphics.fill(end, track - 1, end + 1, track + 7, IMMOBILE);
        if (carried >= c) graphics.fill(start, track, end + 1, track + 5, IMMOBILE);

        int labels = top + 24;
        graphics.drawString(font, "0", start, labels, 0xFFDCE4E7, false);
        drawLabel(graphics, font, a, one, labels, BURDENED, false);
        drawLabel(graphics, font, b, two, labels, OVERLOADED, false);
        drawLabel(graphics, font, c, end + 1, labels, IMMOBILE, true);
    }

    private static void drawBand(GuiGraphics graphics, int y, int start, int end, long carried,
                                 long lower, long upper, int filled, int empty) {
        double progress = Math.clamp((double) (carried - lower) / (upper - lower), 0, 1);
        int fillEnd = start + (int) Math.floor(progress * (end - start));
        graphics.fill(start, y, end, y + 5, empty);
        if (fillEnd > start) graphics.fill(start, y, fillEnd, y + 5, filled);
    }

    private static void drawLabel(GuiGraphics graphics, Font font, long grams, int anchor, int y,
                                  int color, boolean rightAligned) {
        String label = WeightClient.kg(grams);
        int width = font.width(label);
        float scale = Math.min(1, 34.0F / width);
        graphics.pose().pushPose();
        graphics.pose().translate(anchor - width * scale * (rightAligned ? 1 : 0.5F), y, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, label, 0, 0, color, false);
        graphics.pose().popPose();
    }
}
