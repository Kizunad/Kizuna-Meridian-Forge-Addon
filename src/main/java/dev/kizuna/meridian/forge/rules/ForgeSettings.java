package dev.kizuna.meridian.forge.rules;

import dev.kizuna.meridian.config.TomlFile;
import java.nio.file.Path;
import java.util.Set;
import org.tomlj.TomlTable;

/**
 * config/meridian-forge.toml：定打兵器的价钱、工期、用料和两档的数，还有灵泉一口够舀几瓶。
 * 旧文件缺的键按默认补上写回；不认识的键、越界的值、比下界合金还强的寻常兵器一律拒绝启动。
 */
public record ForgeSettings(double depositShare, Tier wrought, Tier refined, Spring spring) {
    /**
     * 灵泉的泉眼。
     *
     * @param servings 满的时候够舀几瓶
     * @param refillDays 舀走的一瓶要几天才回来
     */
    public record Spring(int servings, double refillDays) {
        private static final int DAY = 24_000;

        public int refillTicks() {
            return (int) Math.ceil(refillDays * DAY);
        }
    }

    /**
     * 一档兵器。
     *
     * @param iron 用几块料
     * @param lightSpeed 轻的那把每秒出几下；重的见 {@link OrderRules#stats}
     */
    public record Tier(int price, double days, int iron, double lightDamage, double heavyDamage, double lightSpeed,
                       int durability) { }

    public static final String FILE = "meridian-forge.toml";
    private static final String DEFAULT_RESOURCE = "/" + FILE;
    private static final TomlFile TOML = new TomlFile(FILE);
    private static final Set<String> KEYS = Set.of("deposit_share", "wrought", "refined", "spring");
    private static final Set<String> SPRING_KEYS = Set.of("servings", "refill_days");
    /** 泉眼的方块状态最多记这么多份。 */
    public static final int MAX_SERVINGS = 8;
    private static final Set<String> TIER_KEYS =
            Set.of("price", "days", "iron", "light_damage", "heavy_damage", "light_speed", "durability");
    /** 下界合金剑拿在手上的攻击力和攻速，寻常兵器单下、每秒都不许超过它。 */
    public static final double NETHERITE_DAMAGE = 8;
    public static final double NETHERITE_SPEED = 1.6;
    private static final int MAX_PRICE = 100_000;
    private static final int MAX_IRON = 64;
    private static final int MAX_DURABILITY = 2031;
    private static final double MAX_DAYS = 100;
    private static final double MIN_DAYS = 0.01;
    private static final double MAX_SPEED = 4;
    private static final double MIN_SPEED = 0.1;

    public static ForgeSettings load(Path path) {
        return TomlFile.load(path, ForgeSettings.class, DEFAULT_RESOURCE, ForgeSettings::parse);
    }

    public static ForgeSettings defaults() {
        return parse(TomlFile.resource(ForgeSettings.class, DEFAULT_RESOURCE));
    }

    public static ForgeSettings parse(String text) {
        TomlTable root = TOML.parse(text);
        TOML.checkKeys(root, KEYS, "");
        return new ForgeSettings(number(root, "", "deposit_share", 0, 1), tier(root, "wrought"), tier(root, "refined"),
                spring(root));
    }

    private static Spring spring(TomlTable root) {
        TomlTable table = root.getTable("spring");
        if (table == null) {
            throw TOML.invalid("缺 [spring]");
        }
        TOML.checkKeys(table, SPRING_KEYS, "spring.");
        return new Spring(whole(table, "spring.", "servings", MAX_SERVINGS),
                number(table, "spring.", "refill_days", MIN_DAYS, MAX_DAYS));
    }

    private static Tier tier(TomlTable root, String name) {
        TomlTable table = root.getTable(name);
        if (table == null) {
            throw TOML.invalid("缺 [" + name + "]");
        }
        String at = name + ".";
        TOML.checkKeys(table, TIER_KEYS, at);
        var tier = new Tier(whole(table, at, "price", MAX_PRICE), number(table, at, "days", MIN_DAYS, MAX_DAYS),
                whole(table, at, "iron", MAX_IRON), number(table, at, "light_damage", 1, NETHERITE_DAMAGE),
                number(table, at, "heavy_damage", 1, NETHERITE_DAMAGE),
                number(table, at, "light_speed", MIN_SPEED, MAX_SPEED), whole(table, at, "durability", MAX_DURABILITY));
        if (tier.heavyDamage < tier.lightDamage) {
            throw TOML.invalid(at + "heavy_damage 不能小于 light_damage");
        }
        if (tier.lightDamage * tier.lightSpeed > NETHERITE_DAMAGE * NETHERITE_SPEED) {
            throw TOML.invalid(at + "light_damage 乘 light_speed 超过了下界合金剑");
        }
        return tier;
    }

    private static double number(TomlTable table, String at, String key, double minimum, double maximum) {
        double value = TOML.finiteNumber(table, key, at + key);
        if (value < minimum || value > maximum) {
            throw TOML.invalid(at + key + " 要在 " + minimum + " 到 " + maximum + " 之间：" + value);
        }
        return value;
    }

    private static int whole(TomlTable table, String at, String key, int maximum) {
        int value = TOML.positiveInteger(table, key, at + key);
        if (value > maximum) {
            throw TOML.invalid(at + key + " 最多 " + maximum + "：" + value);
        }
        return value;
    }
}
