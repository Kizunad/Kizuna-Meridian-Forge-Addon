package dev.kizuna.meridian.forge;

import dev.kizuna.meridian.merchants.OrderLedger;
import dev.kizuna.meridian.merchants.api.SmithOrder;
import dev.kizuna.meridian.merchants.api.SmithOrders;
import dev.kizuna.meridian.timeline.fabric.Timeline;
import dev.kizuna.meridian.timeline.server.Report;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;

/** 定打记进时间线：每张单子一笔；定的是军中制式的甲，另记一笔私造军甲，留给捕快和官府以后读。 */
final class SmithDeeds {
    static final String COMMISSIONED = "meridian_forge:smith_commissioned";
    static final String WAR_ARMOUR = "meridian_forge:war_armour_commissioned";
    /** 附带的几栏：打的什么、哪家铺子、哪天下单、哪天能取（主世界第几日）。 */
    static final String ITEM = "item";
    static final String SHOP = "shop";
    static final String ORDERED = "ordered_day";
    static final String READY = "ready_day";
    static final TagKey<Item> ARMY_PATTERN = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(ForgeMod.MOD_ID, "war_armour"));

    private SmithDeeds() { }

    static void initialize() {
        SmithOrders.COMMISSIONED.register(SmithDeeds::commissioned);
    }

    private static void commissioned(ServerPlayer player, Mob keeper, SmithOrder order, SmithOrders.Placed placed) {
        var level = player.level();
        var server = level.getServer();
        var place = Timeline.place(level, keeper.blockPosition(), "");
        var details = Map.of(ITEM, BuiltInRegistries.ITEM.getKey(order.result().getItem()).toString(),
                SHOP, placed.shop(), ORDERED, day(SmithOrders.now(level)), READY, day(placed.ready()));
        String key = ForgeMod.MOD_ID + "/order/" + placed.id();
        Timeline.record(server, Report.of(key + "/commissioned", COMMISSIONED, player.getStringUUID(),
                keeper.getStringUUID(), place).with(details));
        if (order.result().is(ARMY_PATTERN)) {
            // 官府还不知道，见过的只有接这活的铁匠。
            Timeline.record(server, Report.of(key + "/war_armour", WAR_ARMOUR, player.getStringUUID(),
                    keeper.getStringUUID(), place).with(details).seenBy(List.of(keeper.getStringUUID())).unseen());
        }
    }

    private static String day(long time) {
        return Long.toString(Math.floorDiv(time, OrderLedger.DAY));
    }
}
