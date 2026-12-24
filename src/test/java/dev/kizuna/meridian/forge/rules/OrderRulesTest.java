package dev.kizuna.meridian.forge.rules;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import dev.kizuna.meridian.config.TomlFile;
import dev.kizuna.meridian.forge.rules.OrderRules.Grade;
import dev.kizuna.meridian.forge.rules.OrderRules.Weight;
import org.junit.Test;

public final class OrderRulesTest {
    private static final ForgeSettings DEFAULTS = ForgeSettings.defaults();
    private static final double EXACT = 1e-9;

    private static void rejects(String from, String to) {
        String text = TomlFile.resource(ForgeSettings.class, "/" + ForgeSettings.FILE);
        assertTrue(from, text.contains(from));
        assertThrows(to, RuntimeException.class, () -> ForgeSettings.parse(text.replace(from, to)));
    }

    @Test
    public void lightAndHeavyDealTheSamePerSecond() {
        for (var grade : Grade.values()) {
            var light = OrderRules.stats(DEFAULTS, grade, Weight.LIGHT);
            var heavy = OrderRules.stats(DEFAULTS, grade, Weight.HEAVY);
            assertEquals(light.damage() * light.speed(), heavy.damage() * heavy.speed(), EXACT);
            assertTrue(heavy.damage() > light.damage() && heavy.speed() < light.speed());
        }
    }

    @Test
    public void ordinaryArmsStayBelowNetherite() {
        for (var grade : Grade.values()) {
            for (var weight : Weight.values()) {
                var stats = OrderRules.stats(DEFAULTS, grade, weight);
                assertTrue(stats.damage() < ForgeSettings.NETHERITE_DAMAGE);
                assertTrue(stats.damage() * stats.speed()
                        < ForgeSettings.NETHERITE_DAMAGE * ForgeSettings.NETHERITE_SPEED);
            }
        }
        rejects("heavy_damage = 7.8", "heavy_damage = 8.5");
        rejects("light_speed = 1.7\ndurability = 900", "light_speed = 2.0\ndurability = 900");
        rejects("heavy_damage = 7.0", "heavy_damage = 5.0");
    }

    @Test
    public void depositAndBalanceAddUpToThePrice() {
        for (var grade : Grade.values()) {
            var bill = OrderRules.bill(DEFAULTS, grade);
            assertEquals(OrderRules.tier(DEFAULTS, grade).price(), bill.deposit() + bill.balance());
            assertTrue(bill.deposit() > 0 && bill.balance() > 0);
        }
    }

    @Test
    public void refinedTakesLonger() {
        assertEquals(100 + 2 * OrderRules.DAY, OrderRules.ready(DEFAULTS, Grade.WROUGHT, 100));
        assertEquals(100 + 4 * OrderRules.DAY, OrderRules.ready(DEFAULTS, Grade.REFINED, 100));
    }
}
