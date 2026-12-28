package dev.kizuna.meridian.forge.arms;

import com.mojang.authlib.GameProfile;
import dev.kizuna.meridian.technique.fabric.testing.RecordingConnection;
import dev.kizuna.meridian.technique.fabric.testing.TestPlayers;
import dev.kizuna.meridian.technique.fabric.world.TechniqueWeaponLengths;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** 登记表里的兵器进了游戏：面板数、标签、判定长度对，真拿着砍得疼、会磨损。 */
public final class ArmsGameTest {
    private static final double EPSILON = 1.0E-4;
    /** 攻速 1.6 约 13 刻蓄满，多给几刻。 */
    private static final int CHARGE_TICKS = 25;
    private static final int NAME_LENGTH = 8;

    private static ItemStack longsword() {
        return new ItemStack(ArmsTable.items().get("dingda_sword"));
    }

    private static double panel(ItemStack stack, boolean damage) {
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                .compute(damage ? Attributes.ATTACK_DAMAGE : Attributes.ATTACK_SPEED, damage ? 1 : 4, EquipmentSlot.MAINHAND);
    }

    @GameTest
    public void longswordCarriesItsNumbers(GameTestHelper test) {
        var sword = longsword();
        double damage = panel(sword, true);
        double speed = panel(sword, false);
        test.assertTrue(Math.abs(damage - 6.8) < EPSILON, "折铁长剑的攻击力不对：" + damage);
        test.assertTrue(Math.abs(speed - 1.6) < EPSILON, "折铁长剑的攻速不对：" + speed);
        test.assertTrue(sword.getMaxDamage() == 900, "折铁长剑的耐久不对：" + sword.getMaxDamage());
        test.assertTrue(sword.is(ItemTags.SWORDS), "折铁长剑不在剑标签里，剑法不认");
        double length = TechniqueWeaponLengths.of(sword);
        test.assertTrue(Math.abs(length - ArmsTable.specs().get("dingda_sword").length()) < EPSILON, "折铁长剑的判定长度不对：" + length);
        test.assertTrue(sword.isValidRepairItem(new ItemStack(Items.IRON_INGOT)), "铁锭修不了折铁长剑");
        test.succeed();
    }

    /** 铁锹打人照登记的数，还能挖土、铲出土径。 */
    @GameTest
    public void spadeDigsAndFlattens(GameTestHelper test) {
        var spade = new ItemStack(ArmsTable.items().get("tomb_keeper_spade"));
        test.assertTrue(Math.abs(panel(spade, true) - 4.5) < EPSILON, "铁锹的攻击力不对：" + panel(spade, true));
        test.assertTrue(Math.abs(panel(spade, false) - 1.4) < EPSILON, "铁锹的攻速不对：" + panel(spade, false));
        test.assertTrue(spade.getMaxDamage() == 400, "铁锹的耐久不对：" + spade.getMaxDamage());
        test.assertTrue(spade.has(DataComponents.ATTACK_RANGE), "铁锹没按长度够远");
        test.assertTrue(spade.isValidRepairItem(new ItemStack(Items.IRON_INGOT)), "铁锭修不了铁锹");
        test.assertTrue(spade.getDestroySpeed(Blocks.DIRT.defaultBlockState()) > 1, "铁锹挖土不比空手快");
        var ground = new BlockPos(3, 1, 3);
        test.setBlock(ground, Blocks.GRASS_BLOCK);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, spade);
        var at = test.absolutePos(ground);
        spade.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false)));
        test.assertBlockPresent(Blocks.DIRT_PATH, ground);
        test.succeed();
    }

    @GameTest(maxTicks = 100)
    public void longswordCutsAndWears(GameTestHelper test) {
        var cow = test.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(3, 1, 4));
        var id = UUID.randomUUID();
        var level = test.getLevel();
        // 创造模式不掉耐久，测试玩家要真登录、真在生存模式。
        var player = new ServerPlayer(level.getServer(), level,
                new GameProfile(id, "arms_" + id.toString().substring(0, NAME_LENGTH)), ClientInformation.createDefault());
        var connection = new RecordingConnection(List.of());
        TestPlayers.logIn(player, connection);
        player.setGameMode(GameType.SURVIVAL);
        var at = test.absoluteVec(new Vec3(3.5, 1, 2.5));
        player.snapTo(at.x, at.y, at.z, 0, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, longsword());
        // 测试连接不推动玩家逐刻更新：自己推，让换上兵器的修正生效、蓄力走满。
        for (int tick = 0; tick < CHARGE_TICKS; tick++) {
            player.doTick();
        }
        float before = cow.getHealth();
        player.attack(cow);
        test.startSequence().thenIdle(2).thenExecute(() -> {
            float lost = before - cow.getHealth();
            int worn = player.getMainHandItem().getDamageValue();
            connection.disconnectFromClient();
            test.assertTrue(lost > 0, "折铁长剑砍牛不掉血");
            test.assertTrue(worn == 1, "砍一下该磨损 1 点，实际 " + worn);
        }).thenSucceed();
    }
}
