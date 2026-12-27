package dev.kizuna.meridian.forge.arms;

import com.mojang.logging.LogUtils;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

/** 每类兵器左键和招式各够得着多远：玩家和 NPC 各量一遍，越长的越远。招式两边一样远，左键各从自己空手的距离起加同样的一截。 */
public final class ArmsReachGameTest {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final double BARE_HANDS = 3;
    /** 原版怪物空手，从脚下中心量起。 */
    private static final double MOB_BARE_HANDS = 1.13;
    private static final double PER_METER = 0.8;
    /** 一步 0.05 格，枪矛刺出去的线还有 0.125 格粗。 */
    private static final double SLACK = 0.2;
    /** 枪矛贴身使不开：刺出去的线从眼前 2 格起，木桩身子厚 0.6 格，量到正面约 1.4 格。 */
    private static final double THRUST_MINIMUM = 1.2;
    /** 量距离一步这么长，两件对不齐最多差一步。 */
    private static final double ONE_STEP = 0.051;
    /** 由短到长，挨着的两类至少差这么多才看得出来。 */
    private static final double GAP = 0.09;
    private static final List<String> SHORT_TO_LONG = List.of("dingda_dagger", "dingda_sword", "dingda_staff", "dingda_spear");

    private static ItemStack stack(String id) {
        return id.isEmpty() ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElseThrow());
    }

    @GameTest(maxTicks = 400)
    public void reachTable(GameTestHelper test) {
        var forms = new LinkedHashMap<String, String>();
        forms.put("", "");
        for (String sword : new String[] {"minecraft:iron_sword", "meridian_forge:dingda_sword"}) {
            forms.put(sword, "meridian_story:reed_thrust");
        }
        for (String saber : new String[] {"meridian_forge:dingda_dagger", "meridian_forge:dingda_saber"}) {
            forms.put(saber, "meridian_story:single_fall");
        }
        for (String staff : new String[] {"meridian_story:white_wax_staff", "meridian_forge:dingda_staff",
                "meridian_forge:cloud_prop"}) {
            forms.put(staff, "meridian_story:brow_overhead_split");
        }
        for (String spear : new String[] {"meridian_story:rusted_broken_spear", "minecraft:wooden_spear", "minecraft:stone_spear",
                "minecraft:copper_spear", "minecraft:iron_spear", "minecraft:golden_spear", "minecraft:diamond_spear",
                "minecraft:netherite_spear", "minecraft:trident", "meridian_forge:dingda_spear", "meridian_forge:guanzao_halberd",
                "meridian_forge:prairie_fire"}) {
            forms.put(spear, "meridian_story:ferry_knee_point");
        }
        for (String heavy : new String[] {"meridian_forge:dingda_hammer", "meridian_forge:dingda_club", "meridian_forge:guanzao_axe"}) {
            forms.put(heavy, "");
        }
        try (var range = new ReachRange(test)) {
            forms.forEach((id, form) -> {
                var line = new StringBuilder(id.isEmpty() ? "空手" : id);
                line.append(cell("玩家左键", range.playerClick(stack(id)))).append(cell("NPC左键", range.mobClick(stack(id))));
                if (!form.isEmpty()) {
                    line.append(cell("玩家招式", range.form(true, stack(id), form))).append(cell("NPC招式", range.form(false, stack(id), form)))
                            .append(" | ").append(form);
                }
                LOGGER.info("[够得着] {}", line);
            });
        }
        test.succeed();
    }

    @GameTest(maxTicks = 400)
    public void clicksReachByLength(GameTestHelper test) {
        try (var range = new ReachRange(test)) {
            near(test, "玩家空手", range.playerClick(ItemStack.EMPTY).far(), BARE_HANDS);
            double mobBareHands = range.mobClick(ItemStack.EMPTY).far();
            near(test, "NPC 空手", mobBareHands, MOB_BARE_HANDS);
            double shorter = BARE_HANDS;
            double mobShorter = mobBareHands;
            for (String id : SHORT_TO_LONG) {
                var player = range.playerClick(stack("meridian_forge:" + id));
                var mob = range.mobClick(stack("meridian_forge:" + id));
                near(test, "玩家拿 " + id, player.far(), BARE_HANDS + PER_METER * ArmsTable.specs().get(id).length());
                near(test, "NPC 拿 " + id + " 比空手多", mob.far() - mobBareHands, player.far() - BARE_HANDS);
                test.assertTrue(player.far() >= shorter + GAP, id + " 没比短一类的够得远：" + player.far() + " 对 " + shorter);
                test.assertTrue(mob.far() >= mobShorter + GAP, "NPC 拿 " + id + " 没比短一类的够得远：" + mob.far() + " 对 " + mobShorter);
                shorter = player.far();
                mobShorter = mob.far();
            }
        }
        test.succeed();
    }

    @GameTest(maxTicks = 400)
    public void onlySpearsMissUpClose(GameTestHelper test) {
        try (var range = new ReachRange(test)) {
            double spear = range.playerClick(stack("meridian_forge:dingda_spear")).near();
            double staff = range.playerClick(stack("meridian_forge:dingda_staff")).near();
            double vanilla = range.playerClick(stack("minecraft:iron_spear")).near();
            test.assertTrue(spear >= THRUST_MINIMUM, "枪矛贴身还打得着：" + spear);
            test.assertTrue(Math.abs(spear - vanilla) <= ONE_STEP, "枪矛的近界和原版矛不同：" + spear + " 对 " + vanilla);
            test.assertTrue(staff > 0 && staff < 1, "棍贴身打不着：" + staff);
        }
        test.succeed();
    }

    @GameTest(maxTicks = 400)
    public void formsReachByLengthForBoth(GameTestHelper test) {
        // 同一式换长短不同的两件：差多少只看长度；玩家和 NPC 一样远。
        try (var range = new ReachRange(test)) {
            String form = "meridian_story:ferry_knee_point";
            var longer = range.form(true, stack("meridian_forge:prairie_fire"), form);
            var shorter = range.form(true, stack("meridian_forge:plain_spear"), form);
            var specs = ArmsTable.specs();
            near(test, "两杆枪的招式距离之差", longer.far() - shorter.far(),
                    specs.get("prairie_fire").length() - specs.get("plain_spear").length());
            near(test, "NPC 用同一式", range.form(false, stack("meridian_forge:plain_spear"), form).far(), shorter.far());
        }
        test.succeed();
    }

    private static void near(GameTestHelper test, String what, double actual, double expected) {
        test.assertTrue(Math.abs(actual - expected) <= SLACK, what + "：够得着 " + actual + "，该是 " + expected);
    }

    private static String cell(String name, ReachRange.Span span) {
        return String.format(Locale.ROOT, " | %s %.2f–%.2f", name, span.near(), span.far());
    }
}
