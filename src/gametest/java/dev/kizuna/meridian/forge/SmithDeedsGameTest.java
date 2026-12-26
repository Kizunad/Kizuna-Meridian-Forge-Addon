package dev.kizuna.meridian.forge;

import dev.kizuna.meridian.merchants.api.SmithOrder;
import dev.kizuna.meridian.merchants.api.SmithOrders;
import dev.kizuna.meridian.timeline.fabric.Timeline;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;

/** 定打记进时间线：寻常的一单一笔；札甲、山文甲多记一笔没人知道的私造军甲。 */
public final class SmithDeedsGameTest {
    private static final Identifier SMITH = Identifier.parse("meridian_merchants:weaponsmith");
    private static final String SHOP = "gametest@smith_deeds";

    @GameTest
    public void everyCommissionIsRemembered(GameTestHelper test) {
        var player = test.makeMockServerPlayerInLevel();
        var server = test.getLevel().getServer();
        try {
            var keeper = test.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(1, 1, 1));
            for (var name : new String[] {"dingda_sword", "zha_jia_shen", "shan_wen_kui"}) {
                int before = Timeline.deedsOf(server, player.getUUID()).size();
                var order = order(name);
                player.getInventory().clearContent();
                order.materials().forEach(used -> player.getInventory().add(new ItemStack(used.item(), used.count())));
                var placed = SmithOrders.place(player, SHOP, order, 1).orElseThrow();
                SmithOrders.COMMISSIONED.invoker().commissioned(player, keeper, order, placed);
                // 同一张单子再报一回，不多记。
                SmithOrders.COMMISSIONED.invoker().commissioned(player, keeper, order, placed);
                var deeds = Timeline.deedsOf(server, player.getUUID());
                boolean war = !name.equals("dingda_sword");
                test.assertTrue(deeds.size() == before + (war ? 2 : 1), name + " 记了 " + (deeds.size() - before) + " 笔");
                var plain = deeds.get(before);
                long days = Long.parseLong(plain.getDetailsOrThrow(SmithDeeds.READY))
                        - Long.parseLong(plain.getDetailsOrThrow(SmithDeeds.ORDERED));
                test.assertTrue(plain.getType().equals(SmithDeeds.COMMISSIONED) && plain.getKnown()
                        && plain.getDetailsOrThrow(SmithDeeds.ITEM).equals(BuiltInRegistries.ITEM.getKey(order.result().getItem()).toString())
                        && plain.getDetailsOrThrow(SmithDeeds.SHOP).equals(SHOP) && days == order.days(), name + " 记得不对：" + plain);
                if (war) {
                    var secret = deeds.get(before + 1);
                    test.assertTrue(secret.getType().equals(SmithDeeds.WAR_ARMOUR) && !secret.getKnown()
                            && secret.getWitnessesList().equals(List.of(keeper.getStringUUID())), name + " 私造军甲记得不对：" + secret);
                }
            }
        } finally {
            server.getPlayerList().remove(player);
        }
        test.succeed();
    }

    /** 陨铁是没处寻的料，铁匠缺了它要换一句话说；铁锭不是。 */
    @GameTest
    public void meteoricIronIsScarce(GameTestHelper test) {
        var scarce = TagKey.create(Registries.ITEM, Identifier.parse("meridian_merchants:smith/scarce"));
        test.assertTrue(order("shan_wen_kui").materials().stream().anyMatch(used -> new ItemStack(used.item()).is(scarce)),
                "山文盔缺陨铁时铁匠说不出没处寻");
        test.assertTrue(order("zha_jia_kui").materials().stream().noneMatch(used -> new ItemStack(used.item()).is(scarce)),
                "札甲的料也成了没处寻");
        test.succeed();
    }

    private static SmithOrder order(String name) {
        return SmithOrders.at(SMITH).stream().filter(order -> order.id().equals(
                Identifier.fromNamespaceAndPath(ForgeMod.MOD_ID, name))).findFirst().orElseThrow();
    }
}
