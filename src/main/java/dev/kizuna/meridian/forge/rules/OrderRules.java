package dev.kizuna.meridian.forge.rules;

/** 定打一把兵器：多少钱、几日好、打出来多重多快。 */
public final class OrderRules {
    public static final long DAY = 24_000;

    /** 用什么料：熟铁、百炼。 */
    public enum Grade { WROUGHT, REFINED }

    /** 轻重：轻的快，重的沉，每秒总伤害一样。 */
    public enum Weight { LIGHT, HEAVY }

    /** 打好的兵器拿在手上的攻击力、每秒出几下、耐久。 */
    public record Stats(double damage, double speed, int durability) { }

    /** 定钱和尾款，合起来正好是工钱。 */
    public record Bill(int deposit, int balance) { }

    private OrderRules() { }

    public static ForgeSettings.Tier tier(ForgeSettings settings, Grade grade) {
        return grade == Grade.REFINED ? settings.refined() : settings.wrought();
    }

    public static Bill bill(ForgeSettings settings, Grade grade) {
        int price = tier(settings, grade).price();
        int deposit = (int) Math.ceil(price * settings.depositShare());
        return new Bill(deposit, price - deposit);
    }

    /** 下定的那一刻起，到这一刻能取。 */
    public static long ready(ForgeSettings settings, Grade grade, long now) {
        return now + Math.round(tier(settings, grade).days() * DAY);
    }

    public static Stats stats(ForgeSettings settings, Grade grade, Weight weight) {
        var tier = tier(settings, grade);
        if (weight == Weight.LIGHT) {
            return new Stats(tier.lightDamage(), tier.lightSpeed(), tier.durability());
        }
        double speed = tier.lightDamage() * tier.lightSpeed() / tier.heavyDamage();
        return new Stats(tier.heavyDamage(), speed, tier.durability());
    }
}
