package dev.kizuna.meridian.forge;

import dev.kizuna.meridian.forge.arms.ArmsSpec;
import dev.kizuna.meridian.forge.arms.ArmsTable;
import dev.kizuna.meridian.merchants.OrderLedger;
import dev.kizuna.meridian.merchants.api.SmithOrders;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** 护具和兵器在生存里的来路：镖师、皮、棉、藤四套工作台做得出、拿到料就进配方书；锁子甲、札甲、山文甲和寻常兵器请驿站铁匠打得成、取得到，也买得到；神兵铁匠不打也不卖。 */
public final class GearSourcesGameTest {
    private static final Identifier SMITH = Identifier.parse("meridian_merchants:weaponsmith");
    private static final List<String> SEWN = List.of("biao_mao", "biao_hao_kan", "biao_hu_wan", "biao_bang_tui",
            "pi_jia_kui", "pi_jia_shen", "pi_jia_bi", "pi_jia_tui",
            "mian_jia_kui", "mian_jia_shen", "mian_jia_bi", "mian_jia_tui",
            "teng_kui", "teng_shen", "teng_bi", "teng_tui");
    private static final Set<String> FORGED = Set.of("suo_zi_dou_mou", "suo_zi_shan", "zha_jia_kui", "zha_jia_shen",
            "zha_jia_bi", "zha_jia_qun", "shan_wen_kui", "shan_wen_shen", "shan_wen_bi", "shan_wen_qun",
            "dingda_sword", "dingda_saber", "dingda_spear", "dingda_staff", "dingda_hammer", "dingda_dagger",
            "dingda_needle", "dingda_bow", "crescent_hook", "mandarin_crescents", "iron_fan", "rope_dart",
            "dingda_axe", "dingda_club", "dingda_hook", "dingda_serpent", "dingda_twin", "dingda_whip",
            "damask_staff", "melon_hammers", "nine_section_whip", "short_crutch", "three_section_staff");
    /** 驿站铁匠架子上的，按价钱分档。 */
    private static final Map<String, Set<String>> SHELF = Map.of(
            "plain", Set.of("whistle_staff"),
            "common", Set.of("plain_sword", "plain_spear", "long_axe", "smith_hammer", "hunting_bow", "hide_whip"),
            "fine", Set.of("nine_ring_dadao"),
            "forged", Set.of("dingda_sword", "dingda_saber", "dingda_spear", "dingda_staff", "dingda_hammer", "dingda_dagger",
                    "dingda_axe", "dingda_club", "dingda_hook", "dingda_serpent", "dingda_twin", "dingda_whip"),
            "superior", Set.of("damask_staff", "melon_hammers"),
            "forged_light", Set.of("dingda_bow", "dingda_needle"),
            "bolts", Set.of("sleeve_bolt"));
    /** 货架、路上人手里各自认的标签，只写真有人读的；兵器至少要占一处，不然就得打得成。 */
    private static final Map<String, String> SOURCES = Map.of("meridian_merchants", "wares/weapons/",
            "meridian_passersby", "arms/");
    /** 眼下还没有来路的：两把弩在等自己的动作；朱漆角弓由鬼市那边摆货；抱月长梢弓等当铺收门派兵器。补上了就从这里拿掉。 */
    private static final Set<String> WAITING = Set.of("hand_crossbow", "repeating_crossbow", "guanzao_bow",
            "menpai_bow");
    /** 各套的主料，拿到一件就该解锁。 */
    private static final List<Item> MAIN = List.of(BuiltInRegistries.ITEM
            .getValue(Identifier.withDefaultNamespace("white_wool")), Items.LEATHER, Items.IRON_INGOT, Items.VINE);

    private static Item gear(String name) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath(ForgeMod.MOD_ID, name))
                .or(() -> BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("bs3d_gear", name))).orElseThrow();
    }

    private static int carried(ServerPlayer player, Item item) {
        int total = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            var stack = player.getInventory().getItem(slot);
            total += stack.is(item) ? stack.getCount() : 0;
        }
        return total;
    }

    @GameTest
    public void sewnArmourCraftsAndUnlocks(GameTestHelper test) {
        var level = test.getLevel();
        var recipes = level.getServer().getRecipeManager();
        var player = test.makeMockServerPlayerInLevel();
        try {
            for (var name : SEWN) {
                ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE,
                        Identifier.fromNamespaceAndPath(ForgeMod.MOD_ID, name));
                var shaped = (ShapedRecipe) recipes.byKey(key).orElseThrow().value();
                var slots = shaped.getIngredients().stream().map(slot -> slot
                        .map(ingredient -> new ItemStack(ingredient.items().findFirst().orElseThrow()))
                        .orElse(ItemStack.EMPTY)).toList();
                var grid = CraftingInput.of(shaped.getWidth(), shaped.getHeight(), slots);
                var chosen = recipes.getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow();
                test.assertTrue(chosen.id().equals(key) && chosen.value().assemble(grid).is(gear(name)),
                        name + " 的料被别的配方抢走：" + chosen.id());
                test.assertTrue(!player.getRecipeBook().contains(key), "一开始就会缝 " + name);
            }
            MAIN.forEach(item -> player.getInventory().add(new ItemStack(item)));
            player.inventoryMenu.broadcastChanges();
            for (var name : SEWN) {
                test.assertTrue(player.getRecipeBook().contains(ResourceKey.create(Registries.RECIPE,
                        Identifier.fromNamespaceAndPath(ForgeMod.MOD_ID, name))), "拿到料配方书里没有 " + name);
            }
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        test.succeed();
    }

    @GameTest
    public void thePostSmithForgesEveryOrder(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockServerPlayerInLevel();
        try {
            var orders = SmithOrders.at(SMITH).stream()
                    .filter(order -> order.id().getNamespace().equals(ForgeMod.MOD_ID)).toList();
            var made = orders.stream().map(order -> BuiltInRegistries.ITEM.getKey(order.result().getItem()).getPath())
                    .collect(Collectors.toSet());
            test.assertTrue(made.equals(FORGED) && orders.size() == FORGED.size(), "驿站铁匠接的不对：" + made);
            for (var order : orders) {
                String shop = "gametest@" + order.id();
                player.getInventory().clearContent();
                test.assertTrue(SmithOrders.place(player, shop, order, 1).isEmpty(), order.id() + " 没料也接");
                for (var material : order.materials()) {
                    player.getInventory().add(new ItemStack(material.item(), material.count()));
                }
                var placed = SmithOrders.place(player, shop, order, 1).orElseThrow();
                test.assertTrue(order.materials().stream().allMatch(used -> carried(player, used.item()) == 0),
                        order.id() + " 没收齐料");
                test.assertTrue(!SmithOrders.fetch(player, placed.id()), order.id() + " 当天就能取");
                // 时辰没法快进：换成一张今天到日子的单子再取。
                var ledger = OrderLedger.get(level);
                ledger.close(placed.id());
                var due = ledger.take(shop, player.getUUID(), placed.goods(), 1, SmithOrders.now(level));
                test.assertTrue(SmithOrders.fetch(player, due.id()) && carried(player, order.result().getItem()) == 1
                        && SmithOrders.owned(player, shop).isEmpty(), order.id() + " 取不到");
            }
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        test.succeed();
    }

    @GameTest
    public void thePostSmithStocksOurWaresButNoDivineArms(GameTestHelper test) {
        var divine = ArmsTable.specs().values().stream().filter(ArmsSpec::divine).map(spec -> gear(spec.id())).toList();
        test.assertTrue(!divine.isEmpty(), "一把神兵都没登记");
        SHELF.forEach((tier, names) -> {
            var shelf = TagKey.create(Registries.ITEM,
                    Identifier.fromNamespaceAndPath("meridian_merchants", "wares/weapons/" + tier));
            var stocked = StreamSupport.stream(BuiltInRegistries.ITEM.getTagOrEmpty(shelf).spliterator(), false)
                    .map(holder -> holder.value()).collect(Collectors.toSet());
            test.assertTrue(stocked.containsAll(names.stream().map(GearSourcesGameTest::gear).toList()),
                    tier + " 缺货：" + stocked);
        });
        // 神兵只在高级 Boss 手里和遗迹里：哪家铁匠都不接，货架上、路上人手里也没有。
        divine.forEach(item -> {
            test.assertTrue(SmithOrders.at(SMITH).stream().noneMatch(order -> order.result().is(item)), item + " 能定打");
            test.assertTrue(!sourced(item), item + " 上了货架或到了寻常人手里");
        });
        test.succeed();
    }

    /** 寻常兵器件件有来路：买得到、打得成，或者路上带着它的人掉。 */
    @GameTest
    public void everyPlainWeaponCanBeHad(GameTestHelper test) {
        var ordered = SmithOrders.at(SMITH).stream().map(order -> order.result().getItem()).collect(Collectors.toSet());
        var stranded = ArmsTable.specs().values().stream().filter(spec -> !spec.divine()).map(ArmsSpec::id)
                .filter(id -> !ordered.contains(gear(id)) && !sourced(gear(id))).collect(Collectors.toSet());
        test.assertTrue(stranded.equals(WAITING), "没有来路的兵器对不上：" + stranded);
        test.succeed();
    }

    private static boolean sourced(Item item) {
        return new ItemStack(item).tags().map(TagKey::location).anyMatch(tag -> SOURCES.containsKey(tag.getNamespace())
                && tag.getPath().startsWith(SOURCES.get(tag.getNamespace())));
    }
}
