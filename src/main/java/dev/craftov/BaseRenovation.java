package dev.craftov;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

final class BaseRenovation {
    static void renameTaskBoard(ServerLevel level, RaidConfig.Base base) {
        var pos = base.stations().get(RaidConfig.Station.TASKS).above(2);
        if (!(level.getBlockEntity(pos) instanceof SignBlockEntity sign)) return;
        var text = sign.getFrontText();
        if (!text.getMessage(1, false).getString().equals("CONTRACTS")) return;
        var state = sign.getBlockState();
        sign.setText(text.setMessage(1, Component.translatable("quest.craftov.board"))
                .setMessage(2, Component.empty()), true);
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
    }

    static boolean apply(ServerLevel level, RaidConfig.Base base) {
        var template = level.getStructureManager().get(base.structure()).orElseThrow();
        var placement = new StructurePlaceSettings();
        var floor = template.filterBlocks(base.origin(), placement, Blocks.OAK_LOG);
        // An older standalone world pack can still supply the original template.
        if (floor.isEmpty()) return false;

        replace(level, floor, Blocks.POLISHED_DEEPSLATE);
        replace(level, template.filterBlocks(base.origin(), placement, Blocks.SEA_LANTERN),
                Blocks.POLISHED_DEEPSLATE, Blocks.CYAN_TERRACOTTA, Blocks.GRAY_CONCRETE);
        replace(level, template.filterBlocks(base.origin(), placement, Blocks.POLISHED_ANDESITE),
                Blocks.DEEPSLATE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_DEEPSLATE);
        replace(level, template.filterBlocks(base.origin(), placement, Blocks.OAK_PLANKS),
                Blocks.IRON_BLOCK, Blocks.AIR);
        replace(level, template.filterBlocks(base.origin(), placement, Blocks.SPRUCE_PLANKS),
                Blocks.DARK_OAK_PLANKS, Blocks.SEA_LANTERN);
        replace(level, template.filterBlocks(base.origin(), placement, Blocks.LANTERN), Blocks.AIR);
        replace(level, template.filterBlocks(base.origin(), placement, Blocks.CHISELED_BOOKSHELF), Blocks.AIR);

        var hearth = template.filterBlocks(base.origin(), placement, Blocks.BRICKS);
        var screen = template.filterBlocks(base.origin(), placement, Blocks.GLASS);
        var fire = template.filterBlocks(base.origin(), placement, Blocks.CAMPFIRE);
        Block[] originalHearth = {Blocks.AIR, Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_BLACKSTONE_BRICKS,
                Blocks.DEEPSLATE_BRICKS};
        if (fits(level, hearth, originalHearth) && fits(level, screen, Blocks.AIR) && fits(level, fire, Blocks.AIR)) {
            replace(level, hearth, originalHearth);
            replace(level, screen, Blocks.AIR);
            replace(level, fire, Blocks.AIR);
        }
        return true;
    }

    private static boolean fits(ServerLevel level, List<StructureBlockInfo> replacements, Block... originals) {
        for (var replacement : replacements) {
            var current = level.getBlockState(replacement.pos());
            if (current != replacement.state() && !matches(current, originals)) return false;
        }
        return true;
    }

    private static void replace(ServerLevel level, List<StructureBlockInfo> replacements, Block... originals) {
        for (var replacement : replacements) {
            var pos = replacement.pos();
            if (!matches(level.getBlockState(pos), originals) || !replacement.state().canSurvive(level, pos)) continue;
            if (level.setBlock(pos, replacement.state(), Block.UPDATE_CLIENTS) && replacement.nbt() != null) {
                var entity = level.getBlockEntity(pos);
                if (entity != null) {
                    entity.loadWithComponents(replacement.nbt(), level.registryAccess());
                    entity.setChanged();
                }
            }
        }
    }

    private static boolean matches(BlockState state, Block... blocks) {
        for (Block block : blocks) {
            if (state.is(block)) return true;
        }
        return false;
    }
}
