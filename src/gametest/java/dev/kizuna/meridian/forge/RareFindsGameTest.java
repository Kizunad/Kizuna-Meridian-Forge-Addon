package dev.kizuna.meridian.forge;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** 灵泉舀得完、回得来；灵芝离了木头就掉；龙骨要铁镐；都掉得对。 */
public final class RareFindsGameTest {
    private static final BlockPos AT = new BlockPos(2, 2, 2);

    private static void dropsOne(GameTestHelper test, Block block, Item tool, Item wanted) {
        var drops = Block.getDrops(block.defaultBlockState(), test.getLevel(), test.absolutePos(BlockPos.ZERO), null, null,
                new ItemStack(tool));
        test.assertTrue(drops.size() == 1 && drops.getFirst().is(wanted) && drops.getFirst().getCount() == 1,
                block + " 掉的不对：" + drops);
    }

    @GameTest
    public void theSpringRunsDryAndComesBack(GameTestHelper test) {
        int servings = ForgeMod.settings().spring().servings();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        test.setBlock(AT, RareFinds.SPIRIT_SPRING);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, servings + 1));
        for (int scoop = 0; scoop <= servings; scoop++) {
            test.useBlock(AT, player);
        }
        int filled = player.getInventory().countItem(RareFinds.SPIRIT_SPRING_WATER);
        test.assertTrue(filled == servings, "一口泉该舀 " + servings + " 份，舀了 " + filled);
        test.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "舀干了还收瓶子");
        var state = test.getBlockState(AT);
        var where = test.absolutePos(AT);
        test.assertTrue(test.getLevel().getBlockTicks().hasScheduledTick(where, RareFinds.SPIRIT_SPRING), "没排着回水");
        state.tick(test.getLevel(), where, test.getLevel().getRandom());
        test.useBlock(AT, player);
        test.assertTrue(player.getInventory().countItem(RareFinds.SPIRIT_SPRING_WATER) == servings + 1, "回了一份却舀不到");
        test.succeed();
    }

    @GameTest
    public void lingzhiNeedsWoodBelow(GameTestHelper test) {
        test.setBlock(AT, Blocks.OAK_LOG);
        test.setBlock(AT.above(), RareFinds.LINGZHI_PLANT);
        test.assertBlockPresent(RareFinds.LINGZHI_PLANT, AT.above());
        test.setBlock(AT, Blocks.AIR);
        test.assertBlockNotPresent(RareFinds.LINGZHI_PLANT, AT.above());
        dropsOne(test, RareFinds.LINGZHI_PLANT, Items.AIR, RareFinds.LINGZHI);
        test.succeed();
    }

    @GameTest
    public void boneAndCharredWoodDropWhatTheyShould(GameTestHelper test) {
        var bone = RareFinds.DRAGON_BONE_BLOCK.defaultBlockState();
        test.assertTrue(!new ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(bone)
                && new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(bone), "龙骨的镐不对");
        dropsOne(test, RareFinds.DRAGON_BONE_BLOCK, Items.IRON_PICKAXE, RareFinds.DRAGON_BONE);
        dropsOne(test, RareFinds.LIGHTNING_LOG, Items.IRON_AXE, RareFinds.LIGHTNING_LOG.asItem());
        test.assertTrue(!RareFinds.LIGHTNING_LOG.defaultBlockState().ignitedByLava(), "雷击木会被岩浆点着");
        test.succeed();
    }
}
