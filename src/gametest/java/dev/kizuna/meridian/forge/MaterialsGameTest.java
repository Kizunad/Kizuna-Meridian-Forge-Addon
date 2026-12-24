package dev.kizuna.meridian.forge;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;

/** 天材：陨铁要钻石镐、凿得慢；建木不烧、不枯、去得了皮；除了老皮，每样方块都掉得出东西。 */
public final class MaterialsGameTest {
    private static List<ItemStack> drops(GameTestHelper test, Block block, Item tool) {
        return Block.getDrops(block.defaultBlockState(), test.getLevel(), test.absolutePos(BlockPos.ZERO), null, null,
                new ItemStack(tool));
    }

    @GameTest
    public void meteoricIronNeedsADiamondPickaxe(GameTestHelper test) {
        var ore = ForgeMaterials.METEORIC_IRON_ORE.defaultBlockState();
        test.assertTrue(ore.requiresCorrectToolForDrops() && !new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(ore)
                && new ItemStack(Items.DIAMOND_PICKAXE).isCorrectToolForDrops(ore), "陨铁的镐不对");
        float hardness = ore.getDestroySpeed(test.getLevel(), test.absolutePos(BlockPos.ZERO));
        float obsidian = Blocks.OBSIDIAN.defaultDestroyTime();
        test.assertTrue(hardness < obsidian && hardness > obsidian / 2, "陨铁的软硬不对：" + hardness);
        var drops = drops(test, ForgeMaterials.METEORIC_IRON_ORE, Items.DIAMOND_PICKAXE);
        test.assertTrue(drops.size() == 1 && drops.getFirst().is(ForgeMaterials.METEORIC_IRON)
                && drops.getFirst().getCount() == 1, "陨铁掉的不对：" + drops);
        test.succeed();
    }

    @GameTest
    public void everyBlockDropsSomething(GameTestHelper test) {
        ForgeMaterials.blocks().forEach((name, block) -> {
            if (block == ForgeMaterials.JIANMU_OLD_BARK) {
                return;
            }
            boolean ore = block == ForgeMaterials.METEORIC_IRON_ORE;
            boolean leaves = block == ForgeMaterials.JIANMU_LEAVES;
            var drops = drops(test, block, ore ? Items.DIAMOND_PICKAXE : leaves ? Items.SHEARS : Items.IRON_AXE);
            test.assertTrue(drops.size() == 1 && (ore || drops.getFirst().is(block.asItem())), name + " 掉的不对：" + drops);
        });
        test.assertTrue(drops(test, ForgeMaterials.JIANMU_LEAVES, Items.IRON_AXE).isEmpty(), "建木叶空手也掉");
        test.succeed();
    }

    @GameTest(maxTicks = 60)
    public void jianmuNeitherBurnsNorWithers(GameTestHelper test) {
        var log = ForgeMaterials.JIANMU_LOG.defaultBlockState();
        test.assertTrue(log.is(BlockTags.LOGS), "建木不算原木");
        ForgeMaterials.blocks().forEach((name, block) ->
                test.assertTrue(!block.defaultBlockState().ignitedByLava(), name + " 会被岩浆点着"));
        var leaves = ForgeMaterials.JIANMU_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, false);
        test.assertTrue(!leaves.isRandomlyTicking(), "建木叶会枯");
        var at = new BlockPos(2, 2, 2);
        test.setBlock(at, leaves);
        test.runAfterDelay(20, () -> {
            leaves.randomTick(test.getLevel(), test.absolutePos(at), test.getLevel().getRandom());
            test.assertBlockPresent(ForgeMaterials.JIANMU_LEAVES, at);
            test.succeed();
        });
    }

    @GameTest
    public void anAxeStripsTheBark(GameTestHelper test) {
        var at = new BlockPos(2, 2, 2);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        for (var pair : List.of(List.of(ForgeMaterials.JIANMU_LOG, ForgeMaterials.STRIPPED_JIANMU_LOG),
                List.of(ForgeMaterials.JIANMU_WOOD, ForgeMaterials.STRIPPED_JIANMU_WOOD))) {
            test.setBlock(at, pair.getFirst());
            test.useBlock(at, player);
            test.assertTrue(test.getBlockState(at).is(pair.getLast()), BuiltInRegistries.BLOCK.getKey(pair.getFirst()) + " 没去皮");
        }
        test.succeed();
    }

    /** 老皮看着是建木，砍不下料，也不能靠去皮换出真料；守护照样当它是树身。 */
    @GameTest
    public void oldBarkYieldsNothing(GameTestHelper test) {
        var bark = ForgeMaterials.JIANMU_OLD_BARK.defaultBlockState();
        test.assertTrue(drops(test, ForgeMaterials.JIANMU_OLD_BARK, Items.NETHERITE_AXE).isEmpty(), "老皮掉了东西");
        test.assertTrue(ForgeMaterials.JIANMU_OLD_BARK.defaultDestroyTime() > ForgeMaterials.JIANMU_LOG.defaultDestroyTime(),
                "老皮不比原木硬");
        test.assertTrue(new ItemStack(Items.IRON_AXE).isCorrectToolForDrops(bark)
                && new ItemStack(Items.IRON_AXE).getDestroySpeed(bark) > 1, "斧头砍老皮不快");
        var trunk = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(ForgeMod.MOD_ID, "jianmu_trunk"));
        test.assertTrue(bark.is(trunk) && ForgeMaterials.JIANMU_LOG.defaultBlockState().is(trunk), "树身标签不齐");
        var at = new BlockPos(2, 2, 2);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        test.setBlock(at, bark);
        test.useBlock(at, player);
        test.assertBlockPresent(ForgeMaterials.JIANMU_OLD_BARK, at);
        test.succeed();
    }

    /** 树上长的和人摆的分得开，去了皮也还分得开。 */
    @GameTest
    public void aPlacedTrunkIsNotTheTree(GameTestHelper test) {
        var floor = new BlockPos(2, 1, 2);
        var at = floor.above();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        test.setBlock(floor, Blocks.STONE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ForgeMaterials.JIANMU_LOG));
        test.placeAt(player, player.getMainHandItem(), floor, Direction.UP);
        test.assertBlockProperty(at, JianmuTrunkBlock.PLACED, true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        test.useBlock(at, player);
        test.assertBlockPresent(ForgeMaterials.STRIPPED_JIANMU_LOG, at);
        test.assertBlockProperty(at, JianmuTrunkBlock.PLACED, true);
        test.setBlock(at, ForgeMaterials.JIANMU_LOG);
        test.useBlock(at, player);
        test.assertBlockPresent(ForgeMaterials.STRIPPED_JIANMU_LOG, at);
        test.assertBlockProperty(at, JianmuTrunkBlock.PLACED, false);
        test.succeed();
    }
}
