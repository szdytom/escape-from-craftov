package dev.searchablecrates;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class LootCrateBlock extends BaseEntityBlock {
    private static final MapCodec<LootCrateBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Design.CODEC.fieldOf("design").forGetter(block -> block.design), propertiesCodec()
    ).apply(instance, LootCrateBlock::new));

    enum Design implements StringRepresentable {
        MIXED("mixed", 1, 1, 15, 15, 12),
        TACTICAL("tactical", 0.5, 1, 15.5, 15, 9),
        MATERIAL("material", 1, 1, 15, 15, 14),
        AMMO("ammo", 1.5, 3, 14.5, 13, 13),
        FOOD("food", 1, 1, 15, 15, 10),
        ARCHIVE("archive", 1, 0.5, 15, 15, 14),
        BARREL("barrel", 0, 0, 16, 16, 16);

        private static final StringRepresentable.EnumCodec<Design> CODEC = StringRepresentable.fromEnum(Design::values);
        private final String name;
        private final VoxelShape northSouth;
        private final VoxelShape eastWest;

        Design(String name, double left, double front, double right, double back, double height) {
            this.name = name;
            northSouth = Block.box(left, 0, front, right, height, back);
            eastWest = Block.box(front, 0, left, back, height, right);
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    private final Design design;

    LootCrateBlock(Design design, Properties properties) {
        super(properties);
        this.design = design;
        registerDefaultState(defaultBlockState().setValue(facingProperty(), Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends LootCrateBlock> codec() {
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
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(facingProperty());
    }

    DirectionProperty facingProperty() {
        return BlockStateProperties.HORIZONTAL_FACING;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(facingProperty(), rotation.rotate(state.getValue(facingProperty())));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(facingProperty())));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(facingProperty()).getAxis() == Direction.Axis.X
                ? design.eastWest : design.northSouth;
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
