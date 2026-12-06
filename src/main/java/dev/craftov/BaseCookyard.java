package dev.craftov;

import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

final class BaseCookyard {
    static boolean upgrade(ServerLevel level, RaidConfig.Base base) {
        if (!base.structure().equals(Craftov.id("base"))) return true;
        var manager = level.getStructureManager();
        var before = manager.get(Craftov.id("base_cookyard_before"));
        var after = manager.get(Craftov.id("base_cookyard"));
        if (before.isEmpty() || after.isEmpty()) return false;

        var saved = before.get().save(new CompoundTag());
        var palette = saved.getList("palette", Tag.TAG_COMPOUND);
        var expected = new HashMap<BlockPos, BlockState>();
        for (Tag entry : saved.getList("blocks", Tag.TAG_COMPOUND)) {
            var block = (CompoundTag) entry;
            var coordinates = block.getList("pos", Tag.TAG_INT);
            var pos = new BlockPos(coordinates.getInt(0), coordinates.getInt(1), coordinates.getInt(2));
            expected.put(pos, NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), palette.getCompound(block.getInt("state"))));
        }
        var settings = new StructurePlaceSettings().setIgnoreEntities(true).addProcessor(new StructureProcessor() {
            @Override
            public StructureTemplate.StructureBlockInfo process(LevelReader world, BlockPos origin, BlockPos reference,
                    StructureTemplate.StructureBlockInfo local, StructureTemplate.StructureBlockInfo placed,
                    StructurePlaceSettings placement, StructureTemplate template) {
                var existing = world.getBlockState(placed.pos());
                if (existing != expected.get(local.pos())) return null;
                var entity = world.getBlockEntity(placed.pos());
                if (entity == null || entity instanceof CampfireBlockEntity fire && fire.getItems().stream().allMatch(ItemStack::isEmpty)) {
                    return placed;
                }
                return null;
            }

            @Override
            protected StructureProcessorType<?> getType() { return StructureProcessorType.NOP; }
        }).addProcessor(DecorativeSigns.PROCESSOR);
        return after.get().placeInWorld(level, base.origin(), base.origin(), settings, level.random, Block.UPDATE_CLIENTS);
    }
}
