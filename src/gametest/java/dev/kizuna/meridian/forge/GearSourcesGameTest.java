package dev.kizuna.meridian.forge;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.kizuna.meridian.forge.arms.ArmsSpec;
import dev.kizuna.meridian.forge.arms.ArmsTable;
import dev.kizuna.meridian.inventory.MobInventories;
import dev.kizuna.meridian.merchants.MerchantKinds;
import dev.kizuna.meridian.merchants.api.TravellingStalls;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.HashSet;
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
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** 护具和兵器在生存里的来路：镖师、皮、棉、藤四套工作台做得出、拿到料就进配方书；锁子甲、札甲、山文甲和寻常兵器驿站铁匠接定打，也买得到；神兵铁匠不打、不卖也不收。 */
public final class GearSourcesGameTest {
    private static final Identifier SMITH = Identifier.parse("meridian_merchants:weaponsmith");
    private static final List<String> SEWN = List.of("biao_mao", "biao_hao_kan", "biao_hu_wan", "biao_bang_tui",
            "pi_jia_kui", "pi_jia_shen", "pi_jia_bi", "pi_jia_tui",
            "mian_jia_kui", "mian_jia_shen", "mian_jia_bi", "mian_jia_tui",
            "teng_kui", "teng_shen", "teng_bi", "teng_tui");
    private static final Set<String> FORGED = Set.of(
            "suo_zi_dou_mou", "suo_zi_shan", "zha_jia_kui", "zha_jia_shen", "zha_jia_bi", "zha_jia_qun",
            "shan_wen_kui", "shan_wen_shen", "shan_wen_bi", "shan_wen_qun", "dingda_sword", "dingda_saber",
            "dingda_spear", "dingda_staff", "dingda_hammer", "dingda_dagger", "dingda_needle", "dingda_bow",
            "dingda_axe", "dingda_club", "dingda_hook", "dingda_serpent", "dingda_whip", "damask_staff",
            "escort_chief_spear", "blacksmith_hammer", "cliff_monk_staff");
    /** 驿站铁匠架子上的，按价钱分档。 */
    private static final Map<String, Set<String>> SHELF = Map.of(
            "plain", Set.of("whistle_staff", "tomb_keeper_spade"),
            "common", Set.of("plain_sword", "plain_spear", "long_axe", "smith_hammer", "hunting_bow", "hide_whip"),
            "fine", Set.of("nine_ring_dadao"),
            "forged", Set.of("dingda_sword", "dingda_saber", "dingda_spear", "dingda_staff", "dingda_hammer", "dingda_dagger",
                    "dingda_axe", "dingda_club", "dingda_hook", "dingda_serpent", "dingda_whip"),
            "superior", Set.of("damask_staff", "escort_chief_spear", "blacksmith_hammer"),
            "forged_light", Set.of("dingda_bow", "dingda_needle", "cliff_monk_staff"),
            "bolts", Set.of("sleeve_bolt"));
    private static final Set<String> GOOD_TIERS = Set.of("fine", "forged_light", "forged", "superior");
    private static final int RACKS = 40;
    /** 货架、路上人手里各自认的标签，只写真有人读的；兵器至少要占一处，不然就得打得成。 */
    private static final Map<String, String> SOURCES = Map.of("meridian_merchants", "wares/weapons/",
            "meridian_passersby", "arms/");
    /**
     * 眼下还没有来路的：两把弩在等自己的动作；朱漆角弓由鬼市那边摆货；抱月长梢弓等当铺收门派兵器。
     * 双钩、鸳鸯钺、八瓣双锤、护手双刀、双手戟、寨主双斧等左手那把画出来，铁扇、短拐等刀光照兵器长短画，
     * 九节软鞭、三节棍、绳镖等甩开的样子和自己的出手。补上了就从这里拿掉。
     */
    private static final Set<String> WAITING = Set.of(
            "hand_crossbow", "repeating_crossbow", "guanzao_bow", "menpai_bow", "crescent_hook", "mandarin_crescents",
            "iron_fan", "short_crutch", "nine_section_whip", "three_section_staff", "rope_dart", "melon_hammers",
            "dingda_twin", "guanzao_twin", "bandit_chief_axes");
    /** 各套的主料，拿到一件就该解锁。 */
    private static final List<Item> MAIN = List.of(BuiltInRegistries.ITEM
            .getValue(Identifier.withDefaultNamespace("white_wool")), Items.LEATHER, Items.IRON_INGOT, Items.VINE);

    private static Item gear(String name) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath(ForgeMod.MOD_ID, name))
                .or(() -> BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("bs3d_gear", name))).orElseThrow();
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

    /** 驿站铁匠接的单：登记文件对内容。下单、取货由城镇商人仓测，这里只看登记。 */
    private static Map<Identifier, JsonObject> orders(GameTestHelper test) {
        var found = new HashMap<Identifier, JsonObject>();
        test.getLevel().getServer().getResourceManager().listResources("smith_order",
                path -> path.getPath().endsWith(".json")).forEach((file, resource) -> {
            try (var reader = resource.openAsReader()) {
                var order = JsonParser.parseReader(reader).getAsJsonObject();
                if (order.getAsJsonArray("smiths").contains(new JsonPrimitive(SMITH.toString()))) {
                    found.put(file, order);
                }
            } catch (IOException broken) {
                throw new UncheckedIOException(broken);
            }
        });
        return found;
    }

    private static Item result(JsonObject order) {
        return registered(order.getAsJsonObject("result").get("id"));
    }

    private static Item registered(JsonElement id) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id.getAsString())).orElseThrow();
    }

    private static Set<Item> ordered(GameTestHelper test) {
        return orders(test).values().stream().map(GearSourcesGameTest::result).collect(Collectors.toSet());
    }

    @GameTest
    public void thePostSmithTakesEveryOrder(GameTestHelper test) {
        var ours = orders(test).entrySet().stream()
                .filter(order -> order.getKey().getNamespace().equals(ForgeMod.MOD_ID)).map(Map.Entry::getValue).toList();
        var made = ours.stream().map(order -> BuiltInRegistries.ITEM.getKey(result(order)).getPath())
                .collect(Collectors.toSet());
        test.assertTrue(made.equals(FORGED) && ours.size() == FORGED.size(), "驿站铁匠接的不对：" + made);
        test.succeed();
    }

    /** 陨铁是没处寻的料，铁匠缺了它要换一句话说；铁锭不是。 */
    @GameTest
    public void meteoricIronIsScarce(GameTestHelper test) {
        var scarce = TagKey.create(Registries.ITEM, Identifier.parse("meridian_merchants:smith/scarce"));
        for (var name : List.of("shan_wen_kui", "zha_jia_kui")) {
            var order = orders(test).values().stream().filter(entry -> result(entry) == gear(name)).findFirst().orElseThrow();
            boolean hard = order.getAsJsonArray("materials").asList().stream()
                    .anyMatch(used -> new ItemStack(registered(used.getAsJsonObject().get("item"))).is(scarce));
            test.assertTrue(hard == name.equals("shan_wen_kui"), name + (hard ? " 的料成了没处寻" : " 缺陨铁时铁匠说不出没处寻"));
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
        var ordered = ordered(test);
        divine.forEach(item -> {
            test.assertTrue(!ordered.contains(item), item + " 能定打");
            test.assertTrue(!sourced(item), item + " 上了货架或到了寻常人手里");
            test.assertTrue(MerchantKinds.get(SMITH).orElseThrow().buys().stream()
                    .noneMatch(want -> new ItemStack(item).is(want.tag())), item + " 铁匠肯收");
        });
        test.succeed();
    }

    /** 寻常兵器件件有来路：买得到、打得成，或者路上带着它的人掉。 */
    @GameTest
    public void everyPlainWeaponCanBeHad(GameTestHelper test) {
        var ordered = ordered(test);
        var stranded = ArmsTable.specs().values().stream().filter(spec -> !spec.divine()).map(ArmsSpec::id)
                .filter(id -> !ordered.contains(gear(id)) && !sourced(gear(id))).collect(Collectors.toSet());
        test.assertTrue(stranded.equals(WAITING), "没有来路的兵器对不上：" + stranded);
        test.succeed();
    }

    private static boolean sourced(Item item) {
        return new ItemStack(item).tags().map(TagKey::location).anyMatch(tag -> SOURCES.containsKey(tag.getNamespace())
                && tag.getPath().startsWith(SOURCES.get(tag.getNamespace())));
    }

    /** 驿站铁匠真摆出来的货：我们打的寻常兵器和定打货都上得了架，木石兵器至多两样。一人一个编号，摆的货各不相同，四十家抵四十天。 */
    @GameTest
    public void ourArmsReachThePostSmithsRack(GameTestHelper test) {
        var player = test.makeMockServerPlayerInLevel();
        var stocked = new HashSet<Item>();
        try {
            for (int shop = 0; shop < RACKS; shop++) {
                var smith = test.spawnWithNoFreeWill(EntityTypes.VILLAGER, 2, 1, 2);
                TravellingStalls.greet(player, smith, Identifier.parse("meridian_merchants:weaponsmith"));
                var rack = MobInventories.open(smith).snapshot();
                long plain = onTier(rack, "plain");
                long good = GOOD_TIERS.stream().mapToLong(tier -> onTier(rack, tier)).sum();
                long iron = good + onTier(rack, "common");
                test.assertTrue(plain <= 2 && iron >= 6 && good >= 1,
                        "这家摆了木石 " + plain + " 样，铁器以上 " + iron + " 样，好兵器 " + good + " 样");
                rack.forEach(stack -> stocked.add(stack.getItem()));
                TravellingStalls.close(player, smith);
                smith.discard();
            }
        } finally {
            test.getLevel().getServer().getPlayerList().remove(player);
        }
        for (var tier : List.of("common", "forged")) {
            test.assertTrue(SHELF.get(tier).stream().map(GearSourcesGameTest::gear).anyMatch(stocked::contains),
                    RACKS + " 家都没摆出我们 " + tier + " 档的兵器");
        }
        test.succeed();
    }

    private static long onTier(List<ItemStack> rack, String tier) {
        var tag = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("meridian_merchants", "wares/weapons/" + tier));
        return rack.stream().filter(stack -> stack.is(tag)).count();
    }
}
