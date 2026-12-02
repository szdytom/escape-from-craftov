package dev.searchablecrates;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

final class LootBarrelBlock extends LootCrateBlock {
    private static final MapCodec<LootBarrelBlock> CODEC = simpleCodec(LootBarrelBlock::new);

    LootBarrelBlock(Properties properties) {
        super(Design.BARREL, properties);
    }

    @Override
    protected MapCodec<LootBarrelBlock> codec() {
        return CODEC;
    }

    @Override
    DirectionProperty facingProperty() {
        return BlockStateProperties.FACING;
    }
}
