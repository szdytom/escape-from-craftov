package dev.craftov;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

final class BaseRepairs {
    static boolean apply(ServerLevel level, RaidConfig.Base base) {
        if (!base.structure().equals(Craftov.id("base"))) return true;
        var repair = level.getStructureManager().get(Craftov.id("base_repairs"));
        if (repair.isEmpty()) return false;

        var settings = new StructurePlaceSettings().setIgnoreEntities(true).addProcessor(new StructureProcessor() {
            @Override
            public StructureTemplate.StructureBlockInfo process(LevelReader world, BlockPos origin, BlockPos reference,
                    StructureTemplate.StructureBlockInfo local, StructureTemplate.StructureBlockInfo placed,
                    StructurePlaceSettings placement, StructureTemplate template) {
                return world.isEmptyBlock(placed.pos()) ? placed : null;
            }

            @Override
            protected StructureProcessorType<?> getType() { return StructureProcessorType.NOP; }
        });
        return repair.get().placeInWorld(level, base.origin(), base.origin(), settings, level.random, Block.UPDATE_CLIENTS);
    }
}
