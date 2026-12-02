package dev.searchablecrates;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(SearchableCrates.ID)
public final class SearchableCrates {
    public static final String ID = "searchable_crates";
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    private static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(Registries.ATTRIBUTE, ID);

    public static final DeferredHolder<Attribute, Attribute> SEARCH_TIME = ATTRIBUTES.register("search_time",
            () -> new RangedAttribute("attribute.name.searchable_crates.search_time", 1, 0.05, 16));

    public static final DeferredHolder<Block, LootCrateBlock> LOOT_CRATE = crate("loot_crate", LootCrateBlock.Design.MIXED);
    public static final DeferredBlock<LootCrateBlock> TACTICAL_CRATE = crate("tactical_crate", LootCrateBlock.Design.TACTICAL);
    public static final DeferredBlock<LootCrateBlock> MATERIAL_CRATE = crate("material_crate", LootCrateBlock.Design.MATERIAL);
    public static final DeferredBlock<LootCrateBlock> AMMO_CRATE = crate("ammo_crate", LootCrateBlock.Design.AMMO);
    public static final DeferredBlock<LootCrateBlock> FOOD_CRATE = crate("food_crate", LootCrateBlock.Design.FOOD);
    public static final DeferredBlock<LootCrateBlock> LOOT_BARREL =
            BLOCKS.registerBlock("loot_barrel", LootBarrelBlock::new, crateProperties());
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LootCrate>> CRATE_ENTITY =
            ENTITIES.register("loot_crate", () -> BlockEntityType.Builder.of(LootCrate::new,
                    LOOT_CRATE.get(), TACTICAL_CRATE.get(), MATERIAL_CRATE.get(), AMMO_CRATE.get(), FOOD_CRATE.get(),
                    LOOT_BARREL.get())
                    .build(null));
    static final DeferredHolder<MenuType<?>, MenuType<CrateMenu>> CRATE_MENU =
            MENUS.register("loot_crate", () -> new MenuType<>(CrateMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public SearchableCrates(IEventBus bus) {
        BLOCKS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        ATTRIBUTES.register(bus);
        bus.addListener((EntityAttributeModificationEvent event) -> event.add(EntityType.PLAYER, SEARCH_TIME));
        NeoForge.EVENT_BUS.addListener(SearchableCrates::tick);
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }

    public static boolean isCrate(BlockState state) {
        return state.getBlock() instanceof LootCrateBlock;
    }

    private static DeferredBlock<LootCrateBlock> crate(String id, LootCrateBlock.Design design) {
        return BLOCKS.registerBlock(id, properties -> new LootCrateBlock(design, properties), crateProperties().noOcclusion());
    }

    private static BlockBehaviour.Properties crateProperties() {
        return BlockBehaviour.Properties.of().strength(-1, 3_600_000).pushReaction(PushReaction.BLOCK).noLootTable();
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.containerMenu instanceof CrateMenu menu) {
            menu.searchTick(player);
        }
    }
}
