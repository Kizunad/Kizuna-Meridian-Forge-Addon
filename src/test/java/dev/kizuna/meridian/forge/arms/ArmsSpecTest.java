package dev.kizuna.meridian.forge.arms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ArmsSpecTest {
    private static final String GOOD = """
            {"id": "x", "series": "dingda", "kind": "sword", "attack_damage": 6.8, "attack_speed": 1.6,
             "durability": 900, "repair": "#minecraft:iron_tool_materials", "tags": ["minecraft:swords"],
             "length": 1.0, "divine": false, "creative": false}""";

    private static void rejects(String from, String to, String field) {
        assertTrue("样例里没有 " + from, GOOD.contains(from));
        var failure = assertThrows(IllegalArgumentException.class, () -> ArmsSpec.parse("x.json", GOOD.replace(from, to)));
        assertTrue(failure.getMessage(), failure.getMessage().contains("x.json") && failure.getMessage().contains(field));
    }

    @Test
    public void panelNumbersBecomeModifiers() {
        var spec = ArmsSpec.parse("x.json", GOOD);
        assertEquals(5.8, spec.damageModifier(), 1e-6);
        assertEquals(-2.4, spec.speedModifier(), 1e-6);
        assertEquals(ArmsSpec.Handling.BLADE, spec.kind().handling());
    }

    @Test
    public void mistakesNameTheFileAndField() {
        rejects("\"id\": \"x\"", "\"id\": \"y\"", "文件名");
        rejects("sword\"", "swrod\"", "kind");
        rejects("6.8", "\"6.8\"", "attack_damage");
        rejects("900", "900.5", "durability");
        rejects("\"length\": 1.0", "\"length\": 0", "length");
        rejects("\"length\": 1.0", "\"lenght\": 1.0", "lenght");
        rejects("\"length\": 1.0", "\"length\": 1.0, \"unfolds\": 1", "unfolds");
        rejects("[\"minecraft:swords\"]", "[\"#minecraft:swords\"]", "tags");
        rejects("#minecraft:iron_tool_materials", "iron", "repair");
        rejects("\"creative\": false", "\"creative\": 0", "creative");
        assertThrows(IllegalArgumentException.class, () -> ArmsSpec.parse("x.json", "[]"));
    }

    @Test
    public void onlyDivineArmsBeatNetherite() {
        rejects("6.8", "8.1", "attack_damage");
        rejects("1.6,", "2.0,", "attack_speed");
        String divine = GOOD.replace("6.8", "10.4").replace("\"divine\": false", "\"divine\": true");
        assertEquals(10.4, ArmsSpec.parse("x.json", divine).attackDamage(), 0);
    }

    /** 只有镔铁的锤和锏单下能过下界合金剑，封在 10；每秒的顶照旧。 */
    @Test
    public void damaskHeaviesHitHarder() {
        String heavy = GOOD.replace("dingda", "damask").replace("sword\"", "hammer\"").replace("6.8", "9.6").replace("1.6", "0.9");
        assertEquals(9.6, ArmsSpec.parse("x.json", heavy).attackDamage(), 0);
        for (String wrong : new String[] {heavy.replace("damask", "dingda"), heavy.replace("hammer\"", "spear\""),
                heavy.replace("9.6", "10.1"), heavy.replace("0.9", "1.4")}) {
            assertThrows(wrong, IllegalArgumentException.class, () -> ArmsSpec.parse("x.json", wrong));
        }
    }

    /** 近战每秒最多两下，再快白打。 */
    @Test
    public void noMeleeFasterThanTwoSwings() {
        assertEquals(2, ArmsSpec.parse("x.json", GOOD.replace("6.8", "5.0").replace("1.6", "2.0")).attackSpeed(), 0);
        String quick = GOOD.replace("6.8", "5.0").replace("1.6", "2.1");
        assertThrows(IllegalArgumentException.class, () -> ArmsSpec.parse("x.json", quick));
        assertThrows(IllegalArgumentException.class,
                () -> ArmsSpec.parse("x.json", quick.replace("\"divine\": false", "\"divine\": true")));
    }

    @Test
    public void bowsNeedNoMeleeNumbers() {
        var spec = ArmsSpec.parse("x.json", bow(""));
        assertEquals(0, spec.damageModifier(), 0);
        assertEquals(0, spec.length(), 0);
        assertEquals(1, spec.arrowPower(), 0);
        rejects("\"attack_damage\": 6.8,", "", "attack_damage");
        assertThrows(IllegalArgumentException.class, () -> ArmsSpec.parse("x.json", bow("\"length\": 1.0,")));
    }

    @Test
    public void onlyDivineBowsStrengthenArrows() {
        String strong = bow("\"arrow_power\": 1.25,");
        assertThrows(IllegalArgumentException.class, () -> ArmsSpec.parse("x.json", strong));
        String divine = strong.replace("\"divine\": false", "\"divine\": true");
        assertEquals(1.25, ArmsSpec.parse("x.json", divine).arrowPower(), 0);
        assertThrows(IllegalArgumentException.class, () -> ArmsSpec.parse("x.json", divine.replace("1.25", "1.31")));
        rejects("\"length\": 1.0", "\"length\": 1.0, \"arrow_power\": 1", "arrow_power");
    }

    @Test
    public void crossbowsNameTheirFeel() {
        String hand = crossbow("{\"charge_ticks\": 18, \"arrow_speed\": 2.4, \"magazine\": 1}");
        assertEquals(new ArmsSpec.Crossbow(18, 2.4, 1, 0), ArmsSpec.parse("x.json", hand).crossbow());
        String repeating = crossbow("{\"charge_ticks\": 70, \"arrow_speed\": 1.9, \"magazine\": 10, \"shot_ticks\": 10}");
        assertEquals(new ArmsSpec.Crossbow(70, 1.9, 10, 10), ArmsSpec.parse("x.json", repeating).crossbow());
        for (String wrong : new String[] {hand.replace("2.4", "3.2"), hand.replace("\"magazine\": 1", "\"magazine\": 1, \"shot_ticks\": 10"),
                hand.replace("18", "18.5"), repeating.replace(", \"shot_ticks\": 10", ""), hand.replace("magazine", "magasine"),
                hand.replace("crossbow\",", "bow\","), bow("").replace("\"bow\"", "\"crossbow\"")}) {
            assertThrows(wrong, IllegalArgumentException.class, () -> ArmsSpec.parse("x.json", wrong));
        }
    }

    private static String crossbow(String feel) {
        return bow("\"crossbow\": " + feel + ",").replace("\"bow\"", "\"crossbow\"");
    }

    private static String bow(String extra) {
        return GOOD.replace("sword\"", "bow\"").replace("\"attack_damage\": 6.8, \"attack_speed\": 1.6,", "")
                .replace("\"length\": 1.0,", extra);
    }
}
