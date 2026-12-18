package dev.craftov;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tacz.guns.api.event.common.GunShootEvent;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import dev.craftovweight.WeightClient;
import dev.tradeui.TradeSearch;
import dev.tradeui.TradeUi;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.WanderingTraderRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.LogicalSide;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import top.theillusivec4.curios.client.gui.CuriosScreen;
import top.theillusivec4.curios.common.network.client.CPacketOpenCurios;

@EventBusSubscriber(modid = Craftov.ID, value = Dist.CLIENT)
final class CraftovClient {
    private static final int GUN_BAR_WIDTH = 13;
    private static TradePrices tradePrices;
    private static OrnamentGuns.Bonuses gunBonuses;
    private static boolean wornGun;
    private static long gunRepairNoticeAt;

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        if (ModList.get().isLoaded("appleskin")) AppleSkinClient.register();
    }

    static void prices(TradePrices prices) {
        tradePrices = prices;
    }

    static boolean hasTradePrices() {
        return tradePrices != null;
    }

    static TradePrices tradePrices() {
        return tradePrices;
    }

    @SubscribeEvent
    public static void registerGunDurabilityBars(RegisterItemDecorationsEvent event) {
        for (var item : BuiltInRegistries.ITEM) {
            if (item instanceof IGun) event.register(item, CraftovClient::renderGunDurabilityBar);
        }
    }

    private static boolean renderGunDurabilityBar(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        var condition = GunDurability.recorded(stack);
        if (condition == null || condition.remaining() == condition.maximum()) return false;

        float remaining = (float) condition.remaining() / condition.maximum();
        int width = Math.max(1, Math.round(remaining * GUN_BAR_WIDTH));
        int color = condition.blocked() ? 0xFF0000 : Mth.hsvToRgb(remaining / 3.0F, 1.0F, 1.0F);
        int left = x + 2;
        int top = y + 13;
        graphics.fill(RenderType.guiOverlay(), left, top, left + GUN_BAR_WIDTH, top + 2, 0xFF000000);
        graphics.fill(RenderType.guiOverlay(), left, top, left + width, top + 1, color | 0xFF000000);
        return true;
    }

    @SubscribeEvent
    public static void registerTradeSearch(RegisterMenuScreensEvent event) {
        TradeSearch.registerVariantId(stack -> switch (stack.getItem()) {
            case IGun gun -> gun.getGunId(stack);
            case IAmmo ammo -> ammo.getAmmoId(stack);
            case IAttachment attachment -> attachment.getAttachmentId(stack);
            default -> null;
        });
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        tradePrices = null;
        BaseRange.clearClient();
        gunBonuses = null;
        wornGun = false;
        gunRepairNoticeAt = 0;
    }

    @SubscribeEvent
    public static void addUnstuckButton(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof PauseScreen screen) || !screen.showsPauseMenu()) return;
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null || player.isSpectator()
                || !NetworkRegistry.hasChannel(player.connection, RaidUnstuck.TYPE.id())) return;
        var dimension = player.level().dimension();
        boolean atBase = Level.OVERWORLD.equals(dimension) && hasTradePrices();
        if (!atBase && !RaidDestination.isArena(dimension)) return;

        var lastButton = screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .max(Comparator.comparingInt(Button::getY)).orElse(null);
        if (lastButton == null) return;
        int y = lastButton.getY() + lastButton.getHeight() + 4;
        event.addListener(Button.builder(Component.translatable("button.craftov.unstuck"), button -> {
            // Return to the game so the integrated server can resume.
            client.setScreen(null);
            PacketDistributor.sendToServer(RaidUnstuck.REQUEST);
        }).bounds(lastButton.getX(), y + 20 <= screen.height ? y : 12, lastButton.getWidth(), 20)
                .tooltip(Tooltip.create(Component.translatable(atBase ? "tooltip.craftov.unstuck_base"
                        : "tooltip.craftov.unstuck"))).build());
    }

    @SubscribeEvent
    public static void openEquipment(ScreenEvent.Opening event) {
        var player = Minecraft.getInstance().player;
        if (tradePrices == null || player == null || player.isSpectator()
                || event.getCurrentScreen() != null || !(event.getNewScreen() instanceof InventoryScreen)
                || player.containerMenu != player.inventoryMenu) return;
        var equipment = Ornaments.equipment(player);
        if (equipment == null || equipment.getSlots() == 0) return;
        event.setCanceled(true);
        PacketDistributor.sendToServer(new CPacketOpenCurios(ItemStack.EMPTY));
    }

    @SubscribeEvent
    public static void openWarehouse(ScreenEvent.Opening event) {
        var screen = WarehouseScreen.forBaseTerminal(event.getNewScreen());
        if (screen != null) event.setNewScreen(screen);
    }

    @SubscribeEvent
    public static void equipmentOverlay(ScreenEvent.Render.Post event) {
        if (event.getScreen() instanceof CuriosScreen screen) {
            WeightClient.renderInventoryOverlay(event.getGuiGraphics(), screen);
        }
    }

    @SubscribeEvent
    public static void refreshGunBonuses(ClientTickEvent.Post event) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        var current = OrnamentGuns.bonuses(player);
        boolean worn = GunDurability.worn(player.getMainHandItem());
        if (!current.equals(gunBonuses) || worn != wornGun) {
            gunBonuses = current;
            wornGun = worn;
            OrnamentGuns.refresh(player);
        }
    }

    @SubscribeEvent
    public static void checkGunDurability(GunShootEvent event) {
        var player = Minecraft.getInstance().player;
        if (tradePrices == null || event.getLogicalSide() != LogicalSide.CLIENT || player == null
                || event.getShooter() != player || !GunDurability.blocked(event.getGunItemStack())) return;
        event.setCanceled(true);
        long now = Util.getMillis();
        if (now >= gunRepairNoticeAt) {
            player.displayClientMessage(GunDurability.repairWarning(), true);
            gunRepairNoticeAt = now + 1_000;
        }
    }

    @SubscribeEvent
    public static void previewEquipmentRepair(AnvilUpdateEvent event) {
        var level = event.getPlayer().level();
        if (tradePrices == null || !level.isClientSide()) return;
        AnvilRepair.update(event, tradePrices);
        if (level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) FishingEquipment.updateAnvil(event);
    }

    @SubscribeEvent
    public static void itemTooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (TradePrices.isMenuIcon(stack)) return;
        if (stack.is(Craftov.CINDER_KEY.get())) {
            event.getToolTip().add(Component.translatable("tooltip.craftov.cinder_key").withStyle(ChatFormatting.GOLD));
            return;
        }
        if (FieldOperations.isDocument(stack)) {
            event.getToolTip().add(Component.translatable("tooltip.craftov.field_document")
                    .withStyle(ChatFormatting.GOLD));
            return;
        }
        if (stack.is(Items.CROSSBOW)) {
            event.getToolTip().add(Component.translatable("tooltip.craftov.crossbow_tnt").withStyle(ChatFormatting.GRAY));
        }
        var player = Minecraft.getInstance().player;
        if (tradePrices != null) {
            var condition = GunDurability.condition(stack, tradePrices.gunDurability());
            if (condition != null) {
                event.getToolTip().add(Component.translatable("tooltip.craftov.gun_durability",
                        condition.remaining(), condition.maximum()).withStyle(ChatFormatting.GRAY));
                if (condition.blocked()) {
                    event.getToolTip().add(GunDurability.repairWarning().copy().withStyle(ChatFormatting.RED));
                } else if (condition.worn()) {
                    event.getToolTip().add(Component.translatable("tooltip.craftov.gun_worn",
                            GunDurability.HIP_SPREAD_PENALTY, GunDurability.AIM_SPREAD_PENALTY)
                            .withStyle(ChatFormatting.GOLD));
                }
            }
        }
        if (tradePrices == null || stack.isEmpty() || player != null && TradeUi.isOpen(player)) return;
        RaidMusic.addSourceTooltip(stack, event.getToolTip());
        if (BaseShop.canSell(stack)) {
            event.getToolTip().add(tradePrices.saleTooltip(stack).copy().withStyle(ChatFormatting.GRAY));
        }
        var offer = tradePrices.offerFor(stack);
        if (offer != null) {
            event.getToolTip().add(tradePrices.buyTooltip(offer).copy().withStyle(ChatFormatting.GRAY));
        }
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(EnemySupport.GUNNER.get(), GunnerRenderer::new);
        event.registerEntityRenderer(BaseTrader.TYPE.get(), VillagerRenderer::new);
        event.registerEntityRenderer(FieldTrader.TYPE.get(), WanderingTraderRenderer::new);
    }

    private static final class GunnerRenderer extends HumanoidMobRenderer<YardGunner, PlayerModel<YardGunner>> {
        private static final List<ResourceLocation> SCAVENGERS = skins("scavenger");
        private static final List<ResourceLocation> FREIGHT_CREW = skins("freight");
        private static final List<ResourceLocation> SECURITY = skins("security");
        private static final List<ResourceLocation> SNOW = java.util.stream.IntStream.range(0, 6)
                .mapToObj(index -> Craftov.id("textures/entity/gunner/snow_" + index + ".png")).toList();
        private static final ResourceLocation RAIDER = Craftov.id("textures/entity/gunner/raider.png");

        GunnerRenderer(EntityRendererProvider.Context context) {
            super(context, new GunnerModel(context.bakeLayer(ModelLayers.PLAYER)), 0.45F);
            addLayer(new BridgeBandsLayer(this));
            addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                    new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
        }

        @Override
        protected void setupRotations(YardGunner gunner, PoseStack poses, float age, float yaw,
                                      float partialTick, float scale) {
            super.setupRotations(gunner, poses, age, yaw, partialTick, scale);
            if (gunner.isProne()) {
                poses.translate(0.0F, 0.32F / scale, -0.85F / scale);
                poses.mulPose(Axis.XP.rotationDegrees(90.0F));
            }
        }

        @Override
        public ResourceLocation getTextureLocation(YardGunner gunner) {
            if (gunner.snowSkin() >= 0) return SNOW.get(gunner.snowSkin());
            int variant = gunner.getUUID().hashCode() & 1;
            return switch (gunner.faction()) {
                case null -> SCAVENGERS.get(variant);
                case SCAVENGERS -> SCAVENGERS.get(variant);
                case FREIGHT_CREW, BOMBERS -> FREIGHT_CREW.get(variant);
                case SECURITY -> SECURITY.get(variant);
                case RAIDERS -> RAIDER;
            };
        }

        private static List<ResourceLocation> skins(String faction) {
            String prefix = "textures/entity/gunner/" + faction;
            return List.of(Craftov.id(prefix + "_1.png"), Craftov.id(prefix + "_2.png"));
        }
    }

    private static final class BridgeBandsLayer extends RenderLayer<YardGunner, PlayerModel<YardGunner>> {
        private static final ResourceLocation TEXTURE = Craftov.id("textures/entity/gunner/bridge_bands.png");

        BridgeBandsLayer(GunnerRenderer renderer) { super(renderer); }

        @Override
        public void render(PoseStack poses, MultiBufferSource buffers, int light, YardGunner gunner, float walk,
                           float speed, float partialTick, float age, float yaw, float pitch) {
            if (!gunner.bridgeBands() || gunner.isInvisible()) return;
            int color = switch (gunner.faction()) {
                case SCAVENGERS -> 0xFF66C6BF;
                case FREIGHT_CREW -> 0xFFE8A34F;
                case SECURITY -> 0xFFCE5D59;
                case null, default -> 0xFFB5AB9B;
            };
            renderColoredCutoutModel(getParentModel(), TEXTURE, poses, buffers, light, gunner, color);
        }
    }

    private static final class GunnerModel extends PlayerModel<YardGunner> {
        GunnerModel(ModelPart root) {
            super(root, false);
        }

        @Override
        public void setupAnim(YardGunner gunner, float walk, float speed, float age, float yaw, float pitch) {
            super.setupAnim(gunner, walk, speed, age, yaw, pitch);
            boolean rightHanded = gunner.getMainArm() == HumanoidArm.RIGHT;
            if (gunner.isUsingItem() && gunner.getUsedItemHand() == InteractionHand.OFF_HAND) {
                ModelPart arm = rightHanded ? leftArm : rightArm;
                arm.xRot = -1.9F + head.xRot * 0.3F;
                arm.yRot = rightHanded ? 0.45F : -0.45F;
                arm.zRot = 0;
            } else if (gunner.getMainHandItem().is(Items.CROSSBOW)) {
                if (gunner.isUsingItem()) AnimationUtils.animateCrossbowCharge(rightArm, leftArm, gunner, rightHanded);
                else AnimationUtils.animateCrossbowHold(rightArm, leftArm, head, rightHanded);
            }
            leftSleeve.copyFrom(leftArm);
            rightSleeve.copyFrom(rightArm);
        }
    }
}
