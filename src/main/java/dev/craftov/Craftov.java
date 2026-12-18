package dev.craftov;

import com.entropy.tacz_turrets.turret.TurretEntity;
import com.mojang.logging.LogUtils;
import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.tacz.guns.api.event.common.GunDrawEvent;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.api.event.common.GunFirePostEvent;
import com.tacz.guns.api.event.common.GunMeleeEvent;
import com.tacz.guns.api.event.common.GunReloadEvent;
import com.tacz.guns.api.event.common.GunShootEvent;
import dev.craftovweight.CraftovWeight;
import earth.terrarium.heracles.common.utils.ModUtils;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.LogicalSide;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(Craftov.ID)
public final class Craftov {
    public static final String ID = "craftov";
    public static final String WAREHOUSE_TITLE = "screen.craftov.warehouse";
    static final Logger LOG = LogUtils.getLogger();
    private static final RaidServer GAME = new RaidServer();
    private static final TagKey<Block> ALLOTMENT_CROPS = TagKey.create(Registries.BLOCK, id("allotment_crops"));
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    static final DeferredBlock<SlabBlock> WHITE_CONCRETE_SLAB = BLOCKS.register("white_concrete_slab",
            () -> new SlabBlock(BlockBehaviour.Properties.ofLegacyCopy(Blocks.WHITE_CONCRETE)));
    static final DeferredBlock<StairBlock> WHITE_CONCRETE_STAIRS = BLOCKS.register("white_concrete_stairs",
            () -> new StairBlock(Blocks.WHITE_CONCRETE.defaultBlockState(),
                    BlockBehaviour.Properties.ofLegacyCopy(Blocks.WHITE_CONCRETE)));
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ID);
    static final DeferredHolder<Item, Item> CINDER_KEY = ITEMS.register("cinder_key",
            () -> new Item(new Item.Properties().stacksTo(1).fireResistant()));
    static final DeferredHolder<Item, Item> WARDEN_KEY = ITEMS.register("warden_key",
            () -> new Item(new Item.Properties().stacksTo(1).fireResistant()));
    static final DeferredHolder<Item, Item> FIELD_DOCUMENT = ITEMS.register("field_document",
            () -> new Item(new Item.Properties().stacksTo(1)));
    static final DeferredHolder<Item, Item> RECIPE_BOOK = ITEMS.register("recipe_book",
            () -> new ManufacturingBook(new Item.Properties().stacksTo(1)));
    static final DeferredHolder<Item, Item> REFINED_ALLOY = ITEMS.register("refined_alloy",
            () -> new Item(new Item.Properties()));
    static final DeferredHolder<Item, Item> HEAT_CATALYST = ITEMS.register("heat_catalyst",
            () -> new Item(new Item.Properties()));
    static final DeferredHolder<Item, Item> FIREBALL = ITEMS.register("fireball",
            () -> new Item(new Item.Properties()));
    static final DeferredHolder<Item, Item> HEAT_LOAD_PLATE = ITEMS.register("heat_load_plate",
            () -> new Item(new Item.Properties().fireResistant()));
    static final DeferredHolder<Item, Item> COLD_LOAD_CORE = ITEMS.register("cold_load_core",
            () -> new Item(new Item.Properties()));
    static final DeferredHolder<Item, Item> HEAVY_CORE = ITEMS.register("heavy_core",
            () -> new Item(new Item.Properties().stacksTo(1)));
    static final DeferredHolder<Item, Item> BALLISTIC_LINER = ITEMS.register("ballistic_liner",
            () -> new RaidRewards.Liner(new Item.Properties().stacksTo(1)));
    static final DeferredHolder<Item, Item> SENTRY_BYPASS = ITEMS.register("sentry_bypass",
            () -> new Item(new Item.Properties().stacksTo(4)));
    static final DeferredHolder<Item, Item> SNOW_REQUISITION = ITEMS.register("snow_requisition",
            () -> new RaidRewards.Voucher(new Item.Properties().stacksTo(1), true));
    static final DeferredHolder<Item, Item> CINDER_REQUISITION = ITEMS.register("cinder_requisition",
            () -> new RaidRewards.Voucher(new Item.Properties().stacksTo(1), false));
    static final DeferredHolder<Item, Item> FISHING_LURE_BOOK = fishingBook("fishing_lure_book");
    static final DeferredHolder<Item, Item> FISHING_DURABILITY_BOOK = fishingBook("fishing_durability_book");
    static final DeferredHolder<Item, Item> FISHING_LUCK_BOOK = fishingBook("fishing_luck_book");
    static final DeferredHolder<Item, Item> FISHING_HEAT_HOOK = ITEMS.register("fishing_heat_hook",
            () -> new Item(new Item.Properties().fireResistant()));
    static final DeferredHolder<Item, StorageDisk> SMALL_STORAGE_DISK = ITEMS.register("27_slot_storage_disk",
            () -> new StorageDisk(StorageDisk.SMALL_SLOTS, Rarity.UNCOMMON));
    static final DeferredHolder<Item, StorageDisk> LARGE_STORAGE_DISK = ITEMS.register("54_slot_storage_disk",
            () -> new StorageDisk(StorageDisk.LARGE_SLOTS, Rarity.RARE));

    public static boolean isWarehouseTerminal(Level level, BlockPos pos) {
        return GAME.isWarehouseTerminal(level, pos);
    }

    static boolean addArenaPlacement(ServerLevel level, Entity entity) {
        return GAME.addArenaPlacement(level, entity);
    }

    public Craftov(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SafeInventory.SPEC);
        SafeInventory.register(modBus);
        Ornaments.register(modBus, ITEMS);
        OrnamentGuns.register(modBus);
        GunDurability.register(modBus);
        modBus.addListener(RaidSentries::registerCapabilities);
        BLOCKS.register(modBus);
        ITEMS.register("white_concrete_slab", () -> new BlockItem(WHITE_CONCRETE_SLAB.get(), new Item.Properties()));
        ITEMS.register("white_concrete_stairs", () -> new BlockItem(WHITE_CONCRETE_STAIRS.get(), new Item.Properties()));
        ITEMS.register(modBus);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() ->
                RefinedStorageApi.INSTANCE.getStorageTypeRegistry().register(id("stack_disk"), StackDiskStorage.TYPE)));
        CraftovWeight.addEquipmentSource(Ornaments::equipped);
        CraftovWeight.addMovementExemption(GAME::atBase);
        CraftovWeight.addHungerExemption(GAME::atBase);
        modBus.addListener(EventPriority.LOWEST, Craftov::setStackSizes);
        LootRaritySelectors.register();
        EnemySupport.register(modBus);
        GunnerSounds.register(modBus);
        BaseTrader.register(modBus);
        FieldTrader.register(modBus);
        CraftMenu.register(modBus);
        DeploymentMenu.register(modBus);
        modBus.addListener(CraftovProtocol::register);
        modBus.addListener(TradePrices::register);
        modBus.addListener(InventoryUnload::register);
        modBus.addListener(RaidDaylight::register);
        modBus.addListener(BaseRange::register);
        var game = GAME;
        QuestBook.registerTypes();
        modBus.addListener((RegisterPayloadHandlersEvent event) -> {
            RaidMap.register(event, game);
            RaidWaypointRequest.register(event, game);
            QuestBook.registerPayloads(event, game);
            InventorySort.register(event, game);
            RaidUnstuck.register(event, game);
        });
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(game::start);
        bus.addListener(game::stop);
        bus.addListener(game::tick);
        bus.addListener(game::login);
        bus.addListener(game::logout);
        bus.addListener(game::respawn);
        bus.addListener(game::syncDatapacks);
        bus.addListener(game::interact);
        bus.addListener(game::rescueAt);
        bus.addListener(game::rescueInteract);
        bus.addListener(game::interactLoot);
        bus.addListener(game::interactTrader);
        bus.addListener(game::attack);
        bus.addListener(game::leftClick);
        bus.addListener(game::useItem);
        bus.addListener(game::ballisticLiner);
        bus.addListener(EventPriority.LOWEST, game::executeHit);
        bus.addListener(game::useItemStart);
        bus.addListener(game::swapHands);
        bus.addListener(game::heal);
        bus.addListener(EventPriority.LOWEST, game::pickupItem);
        bus.addListener(game::breakBlock);
        bus.addListener(RaidPots::dropContentsOnly);
        bus.addListener(RaidPots::bulletHit);
        bus.addListener(Craftov::harvestTrap);
        bus.addListener(game::placeBlock);
        bus.addListener(game::snowFireballImpact);
        bus.addListener(game::damage);
        bus.addListener(game::enemyHit);
        bus.addListener(game::combatDamage);
        bus.addListener(game::death);
        bus.addListener(game::preventAutomaticTotem);
        bus.addListener(EventPriority.LOWEST, game::entityDrops);
        bus.addListener(game::mobExperience);
        bus.addListener(game::pickupExperience);
        bus.addListener(game::eat);
        bus.addListener(EventPriority.LOWEST, game::consumeNoise);
        bus.addListener(game::crossbowShot);
        bus.addListener(game::startExplosion);
        bus.addListener(game::detonate);
        bus.addListener(game::entityJoin);
        bus.addListener(SnowMetro::depart);
        bus.addListener(BaseRange::restartCart);
        bus.addListener(game::containPracticeBullet);
        bus.addListener(game::tickWildlife);
        bus.addListener(game::repairEquipment);
        bus.addListener(game::finishedAnvilWork);
        bus.addListener(EventPriority.LOWEST, game::fished);
        bus.addListener((GunShootEvent event) -> game.gunShot(event));
        bus.addListener((GunFireEvent event) -> game.gunFire(event));
        bus.addListener((GunFirePostEvent event) -> game.gunFired(event));
        bus.addListener((GunDrawEvent event) -> game.gunDrawn(event));
        bus.addListener((GunMeleeEvent event) -> game.gunMelee(event));
        bus.addListener((GunReloadEvent event) -> {
            if (event.getLogicalSide() == LogicalSide.SERVER && event.getEntity() instanceof ServerPlayer player
                    && isDowned(player)) event.setCanceled(true);
        });
        bus.addListener(EventPriority.LOWEST, game::gunReloading);
        bus.addListener(EventPriority.LOWEST, TaczReloadTiming::capture);
        bus.addListener(OrnamentGuns::changed);
        bus.addListener(OrnamentGuns::gunProperties);
        bus.addListener(OrnamentGuns::headshot);
    }

    private static void setStackSizes(ModifyDefaultComponentsEvent event) {
        event.modify(Items.ACTIVATOR_RAIL, patch -> patch.set(DataComponents.MAX_STACK_SIZE, 16));
        event.modify(Items.CLOCK, patch -> patch.set(DataComponents.MAX_STACK_SIZE, 8));
        event.modify(Items.JUKEBOX, patch -> patch.set(DataComponents.MAX_STACK_SIZE, 1));
        event.modify(Items.EMERALD_BLOCK, patch -> patch.set(DataComponents.MAX_STACK_SIZE, 4));
        event.modify(Items.DIAMOND_BLOCK, patch -> patch.set(DataComponents.MAX_STACK_SIZE, 4));
        event.modifyMatching(item -> item == Items.POTION || item == Items.SPLASH_POTION || item == Items.LINGERING_POTION,
                patch -> patch.set(DataComponents.MAX_STACK_SIZE, 4));

        // Vanilla recipes must be able to return their 8 cookies or 9 dried kelp in one stack.
        event.getAllItems().filter(item -> item.components().has(DataComponents.FOOD)).forEach(item -> {
            int limit = item == Items.COOKIE || item == Items.DRIED_KELP ? 16 : 4;
            if (item.getDefaultMaxStackSize() > limit) {
                event.modify(item, patch -> patch.set(DataComponents.MAX_STACK_SIZE, limit));
            }
        });
    }

    public static boolean canMineInRaid(Player player, BlockPos pos) {
        var level = player.level();
        if (!RaidDestination.isArena(level.dimension())) return false;
        var state = level.getBlockState(pos);
        var block = state.getBlock();
        // The client predicts from the block state. The server also checks the player's raid and the block's location.
        if (block == Blocks.TNT || block == Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE) {
            return level.isClientSide()
                    || player instanceof ServerPlayer serverPlayer && GAME.canMineTrap(serverPlayer, pos, block);
        }
        if (block == Blocks.DECORATED_POT) {
            return level.isClientSide()
                    || player instanceof ServerPlayer serverPlayer && GAME.canMinePot(serverPlayer, pos);
        }
        if (!(block instanceof CropBlock crop) || !state.is(ALLOTMENT_CROPS) || !crop.isMaxAge(state)
                || !level.getBlockState(pos.below()).is(Blocks.FARMLAND)) return false;
        return level.isClientSide()
                || player instanceof ServerPlayer serverPlayer && GAME.canHarvestCrop(serverPlayer, pos, block);
    }

    public static boolean isDowned(ServerPlayer player) {
        return GAME.isDowned(player);
    }

    public static boolean isSentryDisabled(TurretEntity turret) {
        return GAME.isSentryDisabled(turret);
    }

    static GunnerFireSlots<Mob> fireSlots(ServerPlayer target) {
        return GAME.fireSlots(target);
    }

    static GunnerFireSlots<Mob> sentryFireSlots(ServerPlayer target) {
        return GAME.sentryFireSlots(target);
    }

    static double npcHealthScale() {
        return GAME.npcHealthScale();
    }

    static int scaledNpcHealth(int base) {
        double scale = npcHealthScale();
        return scale == 1.0 ? base : Math.max(1, (int) Math.round(base * scale));
    }

    static double directFireScale() {
        return GAME.directFireScale();
    }

    static boolean keepsFireSlot(Mob source, LivingEntity target) {
        if (source instanceof YardGunner gunner) return gunner.keepsFireSlot(target);
        return source instanceof TurretEntity turret && SentryFire.keepsFireSlot(turret, target);
    }

    static boolean snowStairTarget(LivingEntity target) { return GAME.snowStairTarget(target); }

    static int snowStairPhase() { return GAME.snowStairPhase(); }

    static boolean snowFireballTarget(LivingEntity target) { return GAME.snowFireballTarget(target); }

    static void snowSampleTaken(BlockPos pos) { GAME.snowSampleTaken(pos); }

    public static boolean canLoadCrossbowExplosive(Player player, ItemStack ammo) {
        if (!ammo.is(Items.TNT) && !ammo.is(FIREBALL.get())) return false;
        if (player.isSpectator()) return false;
        if (player instanceof ServerPlayer serverPlayer) return GAME.atBase(serverPlayer) || GAME.isActive(serverPlayer);
        var dimension = player.level().dimension();
        return Level.OVERWORLD.equals(dimension) || RaidDestination.isArena(dimension);
    }

    public static boolean isAtBase(ServerPlayer player) {
        return GAME.atBase(player);
    }

    public static boolean isPracticing(ServerPlayer player) {
        return GAME.isPracticing(player);
    }

    public static float practiceTargetDamage(ServerPlayer shooter, float damage) {
        return GAME.practiceTargetDamage(shooter, damage);
    }

    public static boolean canStartGunShot(ServerPlayer player, ItemStack gun) {
        return GAME.canStartGunShot(player, gun);
    }

    public static boolean permanentAnvil(Level level, BlockPos pos) {
        return GAME.permanentAnvil(level, pos);
    }

    public static boolean isAnvilRepairResult(ItemStack input, ItemStack material, ItemStack output) {
        return AnvilRepair.isResult(input, material, output) || FishingEquipment.isUpgrade(input, material, output);
    }

    public static boolean lavaFishing(FishingHook hook) {
        var level = hook.level();
        return level.dimension().equals(RaidDestination.CINDER.dimension)
                && FishingEquipment.holdingHeatproofRod(hook.getPlayerOwner())
                && (level.isClientSide() || GAME.lavaFishing(hook));
    }

    public static List<ItemStack> fishingDrops(FishingHook hook, float luck) {
        return GAME.fishingDrops(hook, luck);
    }

    public static boolean dropBottledExperience(ServerLevel level, Vec3 position) {
        return GAME.dropBottledExperience(level, position);
    }

    public static boolean onSnowMetroTrack(Level level, BlockPos pos) {
        return level.dimension().equals(RaidDestination.SNOW.dimension) && pos.getY() == SnowLayout.RAIL;
    }

    private static DeferredHolder<Item, Item> fishingBook(String id) {
        return ITEMS.register(id, () -> new Item(new Item.Properties().stacksTo(1)
                .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)));
    }

    public static boolean managesManufacturing(MinecraftServer server) {
        return GAME.managesManufacturing(server);
    }

    public static void applyQuestStatuses(ServerPlayer player, Map<String, ModUtils.QuestStatus> statuses) {
        GAME.applyQuestStatuses(player, statuses);
    }

    public static boolean allowsAutomatedCrafting(Level level, ResourceLocation id) {
        return !managesManufacturing(level.getServer());
    }

    public static boolean allowsPlayerCrafting(ServerPlayer player, ResourceLocation id) {
        return !managesManufacturing(player.getServer());
    }

    public static void showManagedGunsmith(ServerPlayer player) {
        Manufacturing.tell(player, "gun_table_managed");
    }

    static boolean readManufacturingBook(ServerPlayer player, ItemStack book) {
        return GAME.readManufacturingBook(player, book);
    }

    private static void harvestTrap(PlayerEvent.HarvestCheck event) {
        var player = event.getEntity();
        if (!player.mayBuild() && !player.isSpectator() && event.getLevel() == player.level()
                && event.getTargetBlock().is(Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE)
                && canMineInRaid(player, event.getPos())) {
            event.setCanHarvest(true);
        }
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
