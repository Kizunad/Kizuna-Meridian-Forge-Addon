package dev.kizuna.meridian.forge.arms;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** 弩上得了弦、射得出、矢扣得对；匣弩装满一匣、一下一矢、射空了再装。 */
public final class CrossbowGameTest {
    private static Player holder(GameTestHelper test, Item crossbow, int arrows) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        Vec3 where = test.absoluteVec(new Vec3(3.5, 2, 1.5));
        // 朝天射，矢留在场子里好数。
        player.snapTo(where.x, where.y, where.z, 0, -90);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(crossbow));
        if (arrows > 0) {
            player.getInventory().add(new ItemStack(Items.ARROW, arrows));
        }
        return player;
    }

    private static int loaded(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY).items().size();
    }

    /** 按住这么多刻再松手。 */
    private static void charge(GameTestHelper test, Player player, int ticks) {
        var stack = player.getMainHandItem();
        stack.use(test.getLevel(), player, InteractionHand.MAIN_HAND);
        int whole = stack.getUseDuration(player);
        for (int tick = 0; tick <= ticks; tick++) {
            stack.getItem().onUseTick(test.getLevel(), player, stack, whole - tick);
        }
        player.stopUsingItem();
    }

    private static List<AbstractArrow> arrows(GameTestHelper test, Player shooter) {
        return test.getLevel().getEntitiesOfClass(AbstractArrow.class, shooter.getBoundingBox().inflate(8),
                arrow -> arrow.getOwner() == shooter);
    }

    @GameTest
    public void aHandCrossbowKeepsItsOwnPace(GameTestHelper test) {
        var player = holder(test, SampleCrossbows.hand, 3);
        var stack = player.getMainHandItem();
        int needed = CrossbowItem.getChargeDuration(stack, player);
        test.assertTrue(needed == SampleCrossbows.HAND_CHARGE, "上弦要 " + needed + " 刻");
        test.assertTrue(CrossbowItem.getChargeDuration(new ItemStack(Items.CROSSBOW), player) == 25, "原版弩的上弦也变了");
        charge(test, player, needed - 1);
        test.assertTrue(loaded(stack) == 0, "没拉满就装上了");
        charge(test, player, needed);
        test.assertTrue(loaded(stack) == 1 && player.getInventory().countItem(Items.ARROW) == 2, "装了 " + loaded(stack)
                + " 矢，还剩 " + player.getInventory().countItem(Items.ARROW));
        stack.use(test.getLevel(), player, InteractionHand.MAIN_HAND);
        var shot = arrows(test, player);
        test.assertTrue(shot.size() == 1 && loaded(stack) == 0 && stack.getDamageValue() == 1,
                "射出 " + shot.size() + " 矢，匣里 " + loaded(stack) + "，磨损 " + stack.getDamageValue());
        double speed = shot.getFirst().getDeltaMovement().length();
        test.assertTrue(speed > 2.2 && speed < 2.6, "矢速 " + speed);
        shot.forEach(AbstractArrow::discard);
        test.succeed();
    }

    @GameTest
    public void aRepeatingCrossbowEmptiesItsMagazine(GameTestHelper test) {
        var player = holder(test, SampleCrossbows.repeating, SampleCrossbows.MAGAZINE + 2);
        var stack = player.getMainHandItem();
        charge(test, player, CrossbowItem.getChargeDuration(stack, player));
        test.assertTrue(loaded(stack) == SampleCrossbows.MAGAZINE && player.getInventory().countItem(Items.ARROW) == 2,
                "装了 " + loaded(stack) + " 矢，还剩 " + player.getInventory().countItem(Items.ARROW));
        for (int shot = 1; shot <= SampleCrossbows.MAGAZINE; shot++) {
            test.assertTrue(!player.getCooldowns().isOnCooldown(stack), "第 " + shot + " 矢之前还没歇够");
            stack.use(test.getLevel(), player, InteractionHand.MAIN_HAND);
            test.assertTrue(arrows(test, player).size() == shot && loaded(stack) == SampleCrossbows.MAGAZINE - shot,
                    "第 " + shot + " 下：飞出 " + arrows(test, player).size() + "，匣里 " + loaded(stack));
            for (int tick = 0; tick < SampleCrossbows.SHOT_TICKS; tick++) {
                test.assertTrue(player.getCooldowns().isOnCooldown(stack), "两矢之间没有间隔");
                player.getCooldowns().tick();
            }
        }
        // 只剩两矢：有几矢装几矢。
        charge(test, player, CrossbowItem.getChargeDuration(stack, player));
        test.assertTrue(loaded(stack) == 2 && player.getInventory().countItem(Items.ARROW) == 0, "剩两矢时装了 " + loaded(stack));
        arrows(test, player).forEach(AbstractArrow::discard);
        test.succeed();
    }
}
