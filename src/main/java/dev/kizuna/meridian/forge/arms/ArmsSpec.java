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
 * @param attackDamage 面板上看到的攻击力，含空手的 1；弓不写，是 1
 * @param attackSpeed 面板上看到的攻速，每秒几下；弓不写，是 4
 * @param repair 修补料：物品 id，或带 # 的物品标签
 * @param tags 应当在哪些物品标签里；真正生效的是标签文件，单测核对两边
 * @param length 判定长度，米；真正生效的是 meridian_weapon_length，单测核对两边；弓不许写，是 0
 * @param arrowPower 只给弓：射出去的箭基础伤害乘几；不写是 1，寻常的弓只许 1
 * @param divine 神兵：数值不受下界合金的上限管
 * @param creative 进不进创造模式的战斗标签页；有背包图标才许写 true
 */
public record ArmsSpec(String id, String series, Kind kind, double attackDamage, double attackSpeed, int durability,
                       String repair, List<String> tags, double length, double arrowPower, boolean divine,
                       boolean creative) {
    /** 兵器的类别，决定按哪种原版物品登记。 */
    public enum Kind {
        SWORD(Handling.BLADE), SABER(Handling.BLADE), DAGGER(Handling.BLADE), SPEAR(Handling.THRUST),
        STAFF(Handling.BLUNT), HAMMER(Handling.BLUNT), WHIP(Handling.BLUNT), MACE(Handling.BLUNT),
        ODD(Handling.BLUNT), BOW(Handling.BOW);

        private final Handling handling;

        Kind(Handling handling) {
            this.handling = handling;
        }

        public Handling handling() {
            return handling;
        }
    }

    /** 拿在手里怎么用：同原版剑、同原版长矛（能平端冲刺）、只有平砍、同原版弓。 */
    public enum Handling { BLADE, THRUST, BLUNT, BOW }

    /** 下界合金剑的面板；寻常兵器单下和每秒都不许超过它。 */
    static final double NETHERITE_DAMAGE = 8;
    static final double NETHERITE_SPEED = 1.6;
    private static final double BARE_DAMAGE = 1;
    private static final double BARE_SPEED = 4;
    private static final double MAX_DAMAGE = 20;
    private static final double MAX_LENGTH = 4;
    private static final double PLAIN_ARROW = 1;
    private static final double MAX_ARROW_POWER = 1.3;
    private static final int MAX_DURABILITY = 10_000;
    private static final double ROUNDING = 1e-6;
    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_]*");
    private static final Pattern FULL_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Set<String> KEYS = Set.of("id", "series", "kind", "attack_damage", "attack_speed", "durability",
            "repair", "tags", "length", "arrow_power", "divine", "creative");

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
        double damage = bow && !root.has("attack_damage") ? BARE_DAMAGE
                : number(root, file, "attack_damage", BARE_DAMAGE, MAX_DAMAGE);
        double speed = bow && !root.has("attack_speed") ? BARE_SPEED
                : number(root, file, "attack_speed", 0.1, BARE_SPEED);
        double durability = number(root, file, "durability", 1, MAX_DURABILITY);
        check(durability == Math.rint(durability), file, "durability 要是整数：" + durability);
        String repair = text(root, file, "repair");
        check(FULL_ID.matcher(repair.startsWith("#") ? repair.substring(1) : repair).matches(), file,
                "repair 要写成 命名空间:名字，标签前面加 #：" + repair);
        var tags = tags(root, file);
        check(!bow || !root.has("length"), file, "弓的判定不加长，不要写 length");
        double length = bow ? 0 : number(root, file, "length", 0, MAX_LENGTH);
        check(bow || length > 0, file, "length 要大于 0");
        boolean divine = flag(root, file, "divine");
        check(bow || !root.has("arrow_power"), file, "只有弓能写 arrow_power");
        double arrowPower = root.has("arrow_power")
                ? number(root, file, "arrow_power", PLAIN_ARROW, MAX_ARROW_POWER) : PLAIN_ARROW;
        check(divine || arrowPower == PLAIN_ARROW, file, "寻常的弓 arrow_power 只许 1：" + arrowPower);
        if (!divine && !bow) {
            check(damage <= NETHERITE_DAMAGE + ROUNDING, file, "寻常兵器的 attack_damage 超过了下界合金剑：" + damage);
            check(damage * speed <= NETHERITE_DAMAGE * NETHERITE_SPEED + ROUNDING, file,
                    "寻常兵器的 attack_damage 乘 attack_speed 超过了下界合金剑：" + damage * speed);
        }
        return new ArmsSpec(id, series, kind, damage, speed, (int) durability, repair, tags, length, arrowPower,
                divine, flag(root, file, "creative"));
    }

    /** 攻击力修正值：面板数减去空手的 1。 */
    float damageModifier() {
        return (float) (attackDamage - BARE_DAMAGE);
    }

    /** 攻速修正值：面板数减去空手的 4。 */
    float speedModifier() {
        return (float) (attackSpeed - BARE_SPEED);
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
