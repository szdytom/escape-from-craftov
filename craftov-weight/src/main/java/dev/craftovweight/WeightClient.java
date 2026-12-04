package dev.craftovweight;

import java.math.BigDecimal;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = CraftovWeight.ID, value = Dist.CLIENT)
public final class WeightClient {
    private static WeightRules rules;
    private static long carried = -1;
    private static Component status;
    private static WeightRules.Thresholds thresholds;
    private static boolean immobilized;

    static void setRules(WeightRules incoming) {
        rules = incoming;
        carried = -1;
        status = null;
        thresholds = null;
        immobilized = false;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        setRules(null);
    }

    @SubscribeEvent
    public static void movement(MovementInputUpdateEvent event) {
        var player = event.getEntity();
        var input = event.getInput();
        if (player.isSprinting() && !WeightMovement.canSprint(player)) player.setSprinting(false);
        if (!WeightMovement.canJump(player)) input.jumping = false;
        if (WeightMovement.isImmobilized(player)) {
            input.forwardImpulse = 0;
            input.leftImpulse = 0;
            input.up = input.down = input.left = input.right = false;
            if (player.isInWater() || player.getAbilities().flying) input.shiftKeyDown = false;
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var player = Minecraft.getInstance().player;
        if (rules == null || player == null || !WeightMovement.appliesTo(player)) return;
        long grams = rules.carriedGrams(player);
        var currentThresholds = rules.thresholds(player);
        var stage = currentThresholds.stage(grams);
        boolean currentlyImmobilized = stage == WeightRules.Stage.IMMOBILE && WeightMovement.isImmobilized(player);
        if (grams == carried && currentThresholds.equals(thresholds) && currentlyImmobilized == immobilized) return;
        carried = grams;
        thresholds = currentThresholds;
        immobilized = currentlyImmobilized;
        var label = switch (stage) {
            case NORMAL -> Component.translatable("hud.craftov_weight.normal").withStyle(ChatFormatting.WHITE);
            case BURDENED -> Component.translatable("hud.craftov_weight.burdened").withStyle(ChatFormatting.YELLOW);
            case OVERLOADED -> Component.translatable("hud.craftov_weight.overloaded").withStyle(ChatFormatting.GOLD);
            case IMMOBILE -> Component.translatable(immobilized ? "hud.craftov_weight.immobile"
                    : "hud.craftov_weight.extreme_load").withStyle(ChatFormatting.RED);
        };
        status = Component.translatable("hud.craftov_weight.load", kg(grams), label);
    }

    @SubscribeEvent
    public static void registerHud(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.BOSS_OVERLAY, CraftovWeight.id("load"), WeightClient::renderHud);
    }

    private static void renderHud(GuiGraphics graphics, DeltaTracker delta) {
        var client = Minecraft.getInstance();
        if (status == null || client.player == null || !WeightMovement.appliesTo(client.player)
                || client.screen != null || client.getDebugOverlay().showDebugScreen()) return;
        int width = client.font.width(status);
        int x = graphics.guiWidth() - width - 9;
        int y = client.player.getActiveEffects().isEmpty() ? 8 : 54;
        graphics.fill(x - 3, y - 2, graphics.guiWidth() - 6, y + 10, 0xAA151C1E);
        graphics.drawString(client.font, status, x, y, 0xFFFFFFFF);
    }

    @SubscribeEvent
    public static void renderInventory(ScreenEvent.Render.Post event) {
        if (event.getScreen() instanceof InventoryScreen screen) renderInventoryOverlay(event.getGuiGraphics(), screen);
    }

    public static void renderInventoryOverlay(GuiGraphics graphics, AbstractContainerScreen<?> screen) {
        if (rules == null || status == null) return;
        var client = Minecraft.getInstance();
        if (client.player != null && WeightMovement.appliesTo(client.player)) {
            WeightBar.render(graphics, client.font, screen, thresholds, carried, status);
        }
    }

    @SubscribeEvent
    public static void itemTooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (rules == null || stack.isEmpty()) return;
        long grams = rules.unitGrams(stack);
        var tooltip = stack.getCount() == 1
                ? Component.translatable("tooltip.craftov_weight.unit", kg(grams))
                : Component.translatable("tooltip.craftov_weight.stack", kg(grams),
                        kg(WeightRules.stackGrams(grams, stack.getCount())));
        event.getToolTip().add(tooltip.withStyle(ChatFormatting.GRAY));
    }

    static String kg(long grams) {
        return BigDecimal.valueOf(grams, 3).stripTrailingZeros().toPlainString();
    }
}
