package dev.searchablecrates;

import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(SearchableCrates.ID)
public final class SearchableCrates {
    public static final String ID = "searchable_crates";
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    private static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(Registries.ATTRIBUTE, ID);

    public static final DeferredHolder<Attribute, Attribute> SEARCH_TIME = ATTRIBUTES.register("search_time",
            () -> new RangedAttribute("attribute.name.searchable_crates.search_time", 1, 0.05, 16));

    public static final DeferredHolder<Block, LootCrateBlock> LOOT_CRATE = crate("loot_crate", LootCrateBlock.Design.MIXED);
    public static final DeferredBlock<LootCrateBlock> TACTICAL_CRATE = crate("tactical_crate", LootCrateBlock.Design.TACTICAL);
    public static final DeferredBlock<LootCrateBlock> MATERIAL_CRATE = crate("material_crate", LootCrateBlock.Design.MATERIAL);
    public static final DeferredBlock<LootCrateBlock> AMMO_CRATE = crate("ammo_crate", LootCrateBlock.Design.AMMO);
    public static final DeferredBlock<LootCrateBlock> FOOD_CRATE = crate("food_crate", LootCrateBlock.Design.FOOD);
    public static final DeferredBlock<LootCrateBlock> ARCHIVE_CRATE = crate("archive_crate", LootCrateBlock.Design.ARCHIVE);
    public static final DeferredBlock<LootCrateBlock> LOOT_BARREL =
            BLOCKS.registerBlock("loot_barrel", LootBarrelBlock::new, crateProperties());
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LootCrate>> CRATE_ENTITY =
            BLOCK_ENTITIES.register("loot_crate", () -> BlockEntityType.Builder.of(LootCrate::new,
                    LOOT_CRATE.get(), TACTICAL_CRATE.get(), MATERIAL_CRATE.get(), AMMO_CRATE.get(), FOOD_CRATE.get(),
                    LOOT_BARREL.get(), ARCHIVE_CRATE.get())
                    .build(null));
    static final DeferredHolder<EntityType<?>, EntityType<LootBag>> LOOT_BAG = ENTITIES.register("loot_bag",
            () -> EntityType.Builder.<LootBag>of(LootBag::new, MobCategory.MISC)
                    .sized(0.95F, 0.625F).fireImmune().clientTrackingRange(6).updateInterval(1)
                    .build(id("loot_bag").toString()));
    static final DeferredHolder<MenuType<?>, MenuType<CrateMenu>> CRATE_MENU = MENUS.register("loot_crate",
            () -> IMenuTypeExtension.create((id, inventory, buffer) -> {
                boolean large = buffer.readBoolean();
                // Older servers only sent the size, and only loot bags can be large.
                boolean lootBag = buffer.isReadable() ? buffer.readBoolean() : large;
                return new CrateMenu(id, inventory, large, lootBag);
            }));

    public SearchableCrates(IEventBus bus) {
        BLOCKS.register(bus);
        BLOCK_ENTITIES.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        ATTRIBUTES.register(bus);
        bus.addListener((EntityAttributeModificationEvent event) -> event.add(EntityType.PLAYER, SEARCH_TIME));
        bus.addListener(CrateReveal::register);
        NeoForge.EVENT_BUS.addListener(CrateMenu::tick);
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }

    public static boolean isCrate(BlockState state) {
        return state.getBlock() instanceof LootCrateBlock;
    }

    public static boolean isLootBagMenu(AbstractContainerMenu menu) {
        return menu instanceof CrateMenu crate && crate.isLootBag();
    }

    /** Spawns one searchable entity with up to 54 nonempty stacks. Call on the server thread. */
    public static boolean spawnLootBag(ServerLevel level, Vec3 position, Component title, List<ItemStack> stacks) {
        return spawnLootBag(level, position, 0, title, stacks);
    }

    /** Spawns a searchable loot bag facing the given Minecraft yaw in degrees. Call on the server thread. */
    public static boolean spawnLootBag(ServerLevel level, Vec3 position, float yaw, Component title, List<ItemStack> stacks) {
        return LootBag.spawn(level, position, yaw, title, stacks);
    }

    private static DeferredBlock<LootCrateBlock> crate(String id, LootCrateBlock.Design design) {
        return BLOCKS.registerBlock(id, properties -> new LootCrateBlock(design, properties), crateProperties().noOcclusion());
    }

    private static BlockBehaviour.Properties crateProperties() {
        return BlockBehaviour.Properties.of().strength(-1, 3_600_000).pushReaction(PushReaction.BLOCK).noLootTable();
    }
}
