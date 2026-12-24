package dev.kizuna.meridian.forge;

import dev.kizuna.meridian.forge.rules.ForgeSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 灵泉的泉眼：拿空瓶舀，一口泉只有几份，舀走的一份一份慢慢回来。
 * 方块状态记的是舀走了几份，所以模板里照默认状态摆就是满的；满了是几份看配置。
 */
final class SpiritSpringBlock extends Block {
    static final IntegerProperty TAKEN = IntegerProperty.create("taken", 0, ForgeSettings.MAX_SERVINGS);
    private static final int MIST_ONE_IN = 3;
    private static final double MIST_RISE = 0.02;
    private static final double MIST_ABOVE = 1.05;

    SpiritSpringBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(TAKEN, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TAKEN);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.GLASS_BOTTLE)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        var spring = ForgeMod.settings().spring();
        int taken = state.getValue(TAKEN);
        if (taken >= spring.servings()) {
            player.sendOverlayMessage(Component.translatable("block.meridian_forge.spirit_spring.empty"));
            return InteractionResult.CONSUME;
        }
        server.setBlockAndUpdate(pos, state.setValue(TAKEN, taken + 1));
        if (!server.getBlockTicks().hasScheduledTick(pos, this)) {
            server.scheduleTick(pos, this, spring.refillTicks());
        }
        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(RareFinds.SPIRIT_SPRING_WATER)));
        server.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1, 1);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** 回来一份；还没满就接着等下一份。 */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int left = state.getValue(TAKEN) - 1;
        if (left < 0) {
            return;
        }
        level.setBlockAndUpdate(pos, state.setValue(TAKEN, left));
        if (left > 0) {
            level.scheduleTick(pos, this, ForgeMod.settings().spring().refillTicks());
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(MIST_ONE_IN) == 0) {
            level.addParticle(ParticleTypes.CLOUD, pos.getX() + random.nextDouble(), pos.getY() + MIST_ABOVE,
                    pos.getZ() + random.nextDouble(), 0, MIST_RISE, 0);
        }
    }
}
