package dev.craftov;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class BaseBedroom {
    private static final String FURNITURE = "craftov:bedroom_furniture";
    private static final List<Integer> JUKEBOX_POSITIONS_Z = List.of(5, 4, 6);

    private BaseBedroom() {}

    static boolean isFurniture(BlockEntity entity) {
        return entity != null && entity.getPersistentData().getBoolean(FURNITURE);
    }

    static boolean isFurniture(CompoundTag tag) {
        return tag != null && tag.getCompound("NeoForgeData").getBoolean(FURNITURE);
    }

    static void upgrade(ServerLevel level, RaidConfig.Base base) {
        if (!BaseLayout.redesigned(base)) return;
        var positions = JUKEBOX_POSITIONS_Z.stream().map(z -> base.origin().offset(1, 1, z)).toList();
        for (var pos : positions) {
            if (level.getBlockEntity(pos) instanceof JukeboxBlockEntity jukebox && isFurniture(jukebox)) return;
        }
        for (var pos : positions) {
            var chest = pos.above();
            if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(chest) || !level.isEmptyBlock(chest.above())) continue;
            placeFurniture(level, pos, Blocks.JUKEBOX.defaultBlockState());
            placeFurniture(level, chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST));
            return;
        }
    }

    private static void placeFurniture(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlockAndUpdate(pos, state);
        var entity = level.getBlockEntity(pos);
        if (entity != null) {
            entity.getPersistentData().putBoolean(FURNITURE, true);
            entity.setChanged();
        }
    }
}
