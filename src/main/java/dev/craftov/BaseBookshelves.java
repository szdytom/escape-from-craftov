package dev.craftov;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.block.Blocks;

final class BaseBookshelves {
    static boolean upgrade(ServerLevel level, RaidConfig.Base base) {
        if (!base.structure().equals(Craftov.id("base"))) return true;

        boolean complete = true;
        // The two shelf banks on either side of the cookyard in the original base template.
        for (int x : new int[] {12, 26}) {
            for (BlockPos offset : BlockPos.betweenClosed(x, 2, 23, x + 4, 4, 23)) {
                BlockPos pos = base.origin().offset(offset);
                if (!level.getBlockState(pos).is(Blocks.CHISELED_BOOKSHELF)) continue;

                // An occupied chiseled bookshelf normally drops its inventory when replaced.
                Clearable.tryClear(level.getBlockEntity(pos));
                if (level.setBlockAndUpdate(pos, Blocks.BOOKSHELF.defaultBlockState())) {
                    level.updateNeighbourForOutputSignal(pos, Blocks.CHISELED_BOOKSHELF);
                } else {
                    complete = false;
                }
            }
        }
        return complete;
    }
}
