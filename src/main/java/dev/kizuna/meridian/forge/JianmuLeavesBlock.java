package dev.kizuna.meridian.forge;

import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.UntintedParticleLeavesBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** 建木的叶子：树冠太大，离树干远过原版的界线，所以从不枯落。 */
final class JianmuLeavesBlock extends UntintedParticleLeavesBlock {
    private static final float FALLING = 0.01F;
    /** 落叶的青玉色，和贴图里最多的那一色相近。 */
    private static final int LEAF_COLOR = 0xFF2F7F68;

    JianmuLeavesBlock(BlockBehaviour.Properties properties) {
        super(FALLING, ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, LEAF_COLOR), properties);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return false;
    }

    @Override
    protected boolean decaying(BlockState state) {
        return false;
    }
}
