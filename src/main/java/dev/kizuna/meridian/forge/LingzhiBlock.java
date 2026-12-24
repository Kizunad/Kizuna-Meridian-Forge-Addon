package dev.kizuna.meridian.forge;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 长在朽木上的一株灵芝：底下的木头没了它就掉。采下的灵芝种不回去。 */
final class LingzhiBlock extends VegetationBlock {
    private static final MapCodec<LingzhiBlock> CODEC = simpleCodec(LingzhiBlock::new);
    private static final VoxelShape SHAPE = Block.column(11, 0, 11);

    LingzhiBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<LingzhiBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean mayPlaceOn(BlockState below, BlockGetter level, BlockPos pos) {
        return below.is(BlockTags.LOGS) || super.mayPlaceOn(below, level, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
