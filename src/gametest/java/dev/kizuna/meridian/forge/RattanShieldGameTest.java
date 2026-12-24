package dev.kizuna.meridian.forge;

import dev.kizuna.meridian.forge.shield.Shields;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** 藤牌举得起、挡得下、会磨损。 */
public final class RattanShieldGameTest {
    private static void face(GameTestHelper test, LivingEntity entity, Vec3 at, float yaw) {
        Vec3 where = test.absoluteVec(at);
        entity.snapTo(where.x, where.y, where.z, yaw, 0);
        entity.setYHeadRot(yaw);
        entity.setYBodyRot(yaw);
    }

    @GameTest(maxTicks = 60)
    public void aRaisedRattanShieldBlocksABlow(GameTestHelper test) {
        var shield = Shields.items().get("rattan_shield");
        var holder = test.makeMockPlayer(GameType.SURVIVAL);
        face(test, holder, new Vec3(3.5, 2, 4.5), 180);
        holder.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(shield));
        shield.use(test.getLevel(), holder, InteractionHand.OFF_HAND);
        test.assertTrue(holder.isUsingItem(), "藤牌举不起来");
        for (int tick = 0; tick < 10; tick++) {
            holder.tick();
        }
        test.assertTrue(holder.isBlocking() && holder.getItemBlockingWith().is(shield), "举着却不算格挡");
        float before = holder.getHealth();
        var source = test.getLevel().damageSources().mobAttack(test.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(3.5, 2, 2.5)));
        holder.hurtServer(test.getLevel(), source, 6);
        test.assertTrue(holder.getHealth() == before, "正面这一下没挡住");
        test.assertTrue(holder.getOffhandItem().getDamageValue() > 0, "挡了一下不掉耐久");
        test.succeed();
    }
}
