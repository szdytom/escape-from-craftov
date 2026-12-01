package dev.searchablecrates;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class LootCrateBlock extends BaseEntityBlock {
    private static final MapCodec<LootCrateBlock> CODEC = simpleCodec(LootCrateBlock::new);

    LootCrateBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<LootCrateBlock> codec() {
        return CODEC;
    }

    @Override
    public LootCrate newBlockEntity(BlockPos pos, BlockState state) {
        return new LootCrate(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSpectator()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof LootCrate crate) {
            crate.open(serverPlayer);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
