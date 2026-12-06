package dev.craftov;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

final class BaseSouvenirs {
    private static final TagKey<Block> DISPLAY_BLOCKS = TagKey.create(Registries.BLOCK, Craftov.id("base_souvenirs"));

    private BaseSouvenirs() {}

    static boolean contains(BlockState state) {
        return state.is(DISPLAY_BLOCKS);
    }

    static boolean contains(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && contains(item.getBlock().defaultBlockState());
    }

    static BlockPos dropPosition(BlockState state, BlockPos pos) {
        return state.getOptionalValue(BlockStateProperties.DOUBLE_BLOCK_HALF).orElse(DoubleBlockHalf.LOWER)
                == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }
}
