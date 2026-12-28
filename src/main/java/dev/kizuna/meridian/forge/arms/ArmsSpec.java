package dev.kizuna.meridian.forge.arms;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 一件兵器的登记数据，一份 {@code data/meridian_forge/arms/<id>.json}。写错一项就报出文件名和字段。
 *
 * @param attackDamage 面板上看到的攻击力，含空手的 1；弓弩不写，是 1
 * @param attackSpeed 面板上看到的攻速，每秒几下；弓弩不写，是 4
 * @param repair 修补料：物品 id，或带 # 的物品标签
 * @param tags 应当在哪些物品标签里；真正生效的是标签文件，单测核对两边
 * @param length 握点到尖的长度，米，照手持模型量；两手使的棍出手时把往后滑，至少算全长的七成。左键和招式的距离都从它算，
 *               招式读的是 meridian_weapon_length，单测核对模型和两边的数；弓弩不许写，是 0
 * @param unfolds 软兵器：拿在手里收着，甩开比模型长；不写是 false，长度就得和模型对得上
 * @param arrowPower 只给弓：射出去的箭基础伤害乘几；不写是 1，寻常的弓只许 1
 * @param crossbow 只给弩，而且必写；别的是 null
 * @param divine 神兵：数值不受下界合金的上限管
 * @param creative 进不进创造模式的战斗标签页；有背包图标才许写 true
 */
public record ArmsSpec(String id, String series, Kind kind, double attackDamage, double attackSpeed, int durability,
                       String repair, List<String> tags, double length, boolean unfolds, double arrowPower,
                       Crossbow crossbow, boolean divine, boolean creative) {
    /**
     * 弩的手感；原版弩是 25 刻、3.15、一矢。
     *
     * @param chargeTicks 上一次弦几刻，匣弩连装满一匣在内
     * @param arrowSpeed 矢速，格每刻；矢的伤害跟着矢速走
     * @param magazine 一次装几矢
     * @param shotTicks 匣弩两矢之间隔几刻；一次一矢的不许写，是 0
     */
    public record Crossbow(int chargeTicks, double arrowSpeed, int magazine, int shotTicks) { }

    /** 兵器的类别，决定按哪种原版物品登记。 */
    public enum Kind {
        SWORD(Handling.BLADE), SABER(Handling.BLADE), DAGGER(Handling.BLADE), SPEAR(Handling.THRUST),
        STAFF(Handling.BLUNT), HAMMER(Handling.BLUNT), WHIP(Handling.BLUNT), MACE(Handling.BLUNT),
        ODD(Handling.BLUNT), SPADE(Handling.SPADE), BOW(Handling.BOW),
        CROSSBOW(Handling.CROSSBOW);

        private final Handling handling;

        Kind(Handling handling) {
            this.handling = handling;
        }

        public Handling handling() {
            return handling;
        }
    }

    /** 拿在手里怎么用：同原版剑、同原版长矛（能平端冲刺）、只有平砍、同原版铲（能挖土铲路）、同原版弓、同原版弩。 */
    public enum Handling {
        BLADE, THRUST, BLUNT, SPADE, BOW, CROSSBOW;

        /** 弓弩：不拿来砍，没有近战数值和判定长度。 */
        boolean ranged() {
            return this == BOW || this == CROSSBOW;
        }
    }

    /** 下界合金剑的面板；寻常兵器单下和每秒都不许超过它，镔铁的重兵器单下另算。 */
    static final double NETHERITE_DAMAGE = 8;
    static final double NETHERITE_SPEED = 1.6;
    /** 镔铁的锤和锏单下能到下界合金斧，每秒仍不许超过下界合金剑。 */
    private static final double HEAVY_DAMAGE = 10;
    private static final String DAMASK = "damask";
    private static final Set<Kind> HEAVY = Set.of(Kind.HAMMER, Kind.MACE);
    /** 近战每秒最多几下：受击间隔是 10 刻，再快的第二下白打，反而吃亏。人形仓 SwingRateGameTest 量过。 */
    private static final double MAX_SWINGS = 2;
    private static final double BARE_DAMAGE = 1;
    private static final double BARE_SPEED = 4;
    private static final double MAX_DAMAGE = 20;
    private static final double MAX_LENGTH = 4;
    private static final double PLAIN_ARROW = 1;
    private static final double MAX_ARROW_POWER = 1.3;
    private static final int MIN_CHARGE = 10;
    private static final int MAX_CHARGE = 100;
    private static final double MIN_ARROW_SPEED = 1;
    /** 原版弩的矢速；寻常的弩不许更快。 */
    private static final double MAX_ARROW_SPEED = 3.15;
    private static final int MAX_MAGAZINE = 10;
    /** 挨了一下有 10 刻不吃同样的伤害，连得再快也是白射。 */
    private static final int MIN_SHOT_TICKS = 10;
    private static final int MAX_SHOT_TICKS = 40;
    private static final int MAX_DURABILITY = 10_000;
    private static final double ROUNDING = 1e-6;
    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_]*");
    private static final Pattern FULL_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Set<String> KEYS = Set.of("id", "series", "kind", "attack_damage", "attack_speed", "durability",
            "repair", "tags", "length", "unfolds", "arrow_power", "crossbow", "divine", "creative");
    private static final Set<String> CROSSBOW_KEYS = Set.of("charge_ticks", "arrow_speed", "magazine", "shot_ticks");

    /** @param file 文件名（不带目录），要和里面的 id 对得上 */
    public static ArmsSpec parse(String file, String text) {
        JsonObject root;
        try {
            root = JsonParser.parseString(text).getAsJsonObject();
        } catch (JsonParseException | IllegalStateException failure) {
            throw invalid(file, "不是一个 JSON 对象");
        }
        for (String key : root.keySet()) {
            check(KEYS.contains(key), file, "不认识的字段 " + key);
        }
        String id = text(root, file, "id");
        check(ID.matcher(id).matches(), file, "id 只许小写字母、数字、下划线：" + id);
        check(file.equals(id + ".json"), file, "id 和文件名对不上：" + id);
        String series = text(root, file, "series");
        check(ID.matcher(series).matches(), file, "series 只许小写字母、数字、下划线：" + series);
        Kind kind = kind(text(root, file, "kind"), file);
        boolean bow = kind.handling() == Handling.BOW;
        boolean ranged = kind.handling().ranged();
        double damage = ranged && !root.has("attack_damage") ? BARE_DAMAGE
                : number(root, file, "attack_damage", BARE_DAMAGE, MAX_DAMAGE);
        double speed = ranged && !root.has("attack_speed") ? BARE_SPEED
                : number(root, file, "attack_speed", 0.1, ranged ? BARE_SPEED : MAX_SWINGS);
        int durability = whole(root, file, "durability", 1, MAX_DURABILITY);
        String repair = text(root, file, "repair");
        check(FULL_ID.matcher(repair.startsWith("#") ? repair.substring(1) : repair).matches(), file,
                "repair 要写成 命名空间:名字，标签前面加 #：" + repair);
        check(kind != Kind.SPADE || repair.startsWith("#"), file, "铲的 repair 只许写标签：" + repair);
        var tags = tags(root, file);
        check(!ranged || !root.has("length"), file, "弓弩的判定不加长，不要写 length");
        double length = ranged ? 0 : number(root, file, "length", 0, MAX_LENGTH);
        check(ranged || length > 0, file, "length 要大于 0");
        check(!ranged || !root.has("unfolds"), file, "弓弩不要写 unfolds");
        boolean unfolds = root.has("unfolds") && flag(root, file, "unfolds");
        boolean divine = flag(root, file, "divine");
        check(bow || !root.has("arrow_power"), file, "只有弓能写 arrow_power");
        double arrowPower = root.has("arrow_power")
                ? number(root, file, "arrow_power", PLAIN_ARROW, MAX_ARROW_POWER) : PLAIN_ARROW;
        check(divine || arrowPower == PLAIN_ARROW, file, "寻常的弓 arrow_power 只许 1：" + arrowPower);
        var crossbow = crossbow(root, file, kind);
        if (!divine && !ranged) {
            double heaviest = series.equals(DAMASK) && HEAVY.contains(kind) ? HEAVY_DAMAGE : NETHERITE_DAMAGE;
            check(damage <= heaviest + ROUNDING, file, "寻常兵器的 attack_damage 超过了 " + heaviest + "：" + damage);
            check(damage * speed <= NETHERITE_DAMAGE * NETHERITE_SPEED + ROUNDING, file,
                    "寻常兵器的 attack_damage 乘 attack_speed 超过了下界合金剑：" + damage * speed);
        }
        return new ArmsSpec(id, series, kind, damage, speed, durability, repair, tags, length, unfolds, arrowPower,
                crossbow, divine, flag(root, file, "creative"));
    }

    /** 攻击力修正值：面板数减去空手的 1。 */
    float damageModifier() {
        return (float) (attackDamage - BARE_DAMAGE);
    }

    /** 攻速修正值：面板数减去空手的 4。 */
    float speedModifier() {
        return (float) (attackSpeed - BARE_SPEED);
    }

    private static Crossbow crossbow(JsonObject root, String file, Kind kind) {
        boolean wanted = kind.handling() == Handling.CROSSBOW;
        check(root.has("crossbow") == wanted, file, wanted ? "弩要写 crossbow" : "只有弩能写 crossbow");
        if (!wanted) {
            return null;
        }
        check(root.get("crossbow").isJsonObject(), file, "crossbow 不是一个 JSON 对象");
        var table = root.getAsJsonObject("crossbow");
        for (String key : table.keySet()) {
            check(CROSSBOW_KEYS.contains(key), file, "crossbow 里不认识的字段 " + key);
        }
        int magazine = whole(table, file, "magazine", 1, MAX_MAGAZINE);
        check(magazine > 1 || !table.has("shot_ticks"), file, "一次一矢的弩不要写 shot_ticks");
        return new Crossbow(whole(table, file, "charge_ticks", MIN_CHARGE, MAX_CHARGE),
                number(table, file, "arrow_speed", MIN_ARROW_SPEED, MAX_ARROW_SPEED), magazine,
                magazine > 1 ? whole(table, file, "shot_ticks", MIN_SHOT_TICKS, MAX_SHOT_TICKS) : 0);
    }

    private static int whole(JsonObject root, String file, String key, int minimum, int maximum) {
        double value = number(root, file, key, minimum, maximum);
        check(value == Math.rint(value), file, key + " 要是整数：" + value);
        return (int) value;
    }

    private static Kind kind(String name, String file) {
        for (Kind kind : Kind.values()) {
            if (kind.name().toLowerCase(Locale.ROOT).equals(name)) {
                return kind;
            }
        }
        throw invalid(file, "不认识的 kind：" + name);
    }

    private static List<String> tags(JsonObject root, String file) {
        check(root.has("tags") && root.get("tags").isJsonArray(), file, "缺 tags，或者不是数组");
        var tags = new ArrayList<String>();
        for (JsonElement element : root.getAsJsonArray("tags")) {
            check(element.isJsonPrimitive() && element.getAsJsonPrimitive().isString(), file, "tags 里要都是字符串");
            String tag = element.getAsString();
            check(FULL_ID.matcher(tag).matches(), file, "tags 要写成 命名空间:名字，不带 #：" + tag);
            check(!tags.contains(tag), file, "tags 写重了：" + tag);
            tags.add(tag);
        }
        return List.copyOf(tags);
    }

    private static String text(JsonObject root, String file, String key) {
        check(root.has(key) && root.get(key).isJsonPrimitive() && root.getAsJsonPrimitive(key).isString(), file,
                "缺 " + key + "，或者不是字符串");
        return root.get(key).getAsString();
    }

    private static double number(JsonObject root, String file, String key, double minimum, double maximum) {
        check(root.has(key) && root.get(key).isJsonPrimitive() && root.getAsJsonPrimitive(key).isNumber(), file,
                "缺 " + key + "，或者不是数");
        double value = root.get(key).getAsDouble();
        check(value >= minimum && value <= maximum, file, key + " 要在 " + minimum + " 到 " + maximum + " 之间：" + value);
        return value;
    }

    private static boolean flag(JsonObject root, String file, String key) {
        check(root.has(key) && root.get(key).isJsonPrimitive() && root.getAsJsonPrimitive(key).isBoolean(), file,
                "缺 " + key + "，或者不是 true、false");
        return root.get(key).getAsBoolean();
    }

    private static void check(boolean fine, String file, String problem) {
        if (!fine) {
            throw invalid(file, problem);
        }
    }

    private static IllegalArgumentException invalid(String file, String problem) {
        return new IllegalArgumentException("arms/" + file + "：" + problem);
    }
}
