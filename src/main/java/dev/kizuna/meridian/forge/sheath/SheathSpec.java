package dev.kizuna.meridian.forge.sheath;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 一只鞘，一份 {@code data/meridian_forge/sheaths/<id>.json}：哪把兵器插在里面时画哪个柄。
 * 挂在哪、怎么拔、收哪些兵器写在 BS3D 挂件清单里，这里的 {@code blades} 只给单测核对。
 *
 * @param id 挂件 id，不带命名空间
 * @param blades 收哪些兵器：物品标签，不带 #，和挂件清单那一格的过滤一样
 * @param hilts 兵器的物品 id → 模型里的柄组；不在表里的画 {@link #PLAIN}
 * @param stowAnimation 收回鞘里的剪辑 id，每只鞘各一段；拔出来的那段写在挂件清单的 draw_animation
 */
public record SheathSpec(String id, String blades, Map<String, String> hilts, String stowAnimation) {
    /** 鞘身，总画。 */
    public static final String SHEATH = "sheath";
    /** 表里没有的兵器共用的寻常柄。 */
    public static final String PLAIN = "hilt_plain";
    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_]*");
    private static final Pattern FULL_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern HILT = Pattern.compile("hilt_[a-z0-9_]+");
    private static final Set<String> KEYS = Set.of("id", "blades", "hilts", "stow_animation");
    private static final Pattern STOW = Pattern.compile("[a-z][a-z0-9_]*_sheath_stow");

    /** @param file 文件名（不带目录），要和里面的 id 对得上 */
    public static SheathSpec parse(String file, String text) {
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
        check(ID.matcher(id).matches() && file.equals(id + ".json"), file, "id 和文件名对不上：" + id);
        String blades = text(root, file, "blades");
        check(FULL_ID.matcher(blades).matches(), file, "blades 要写成 命名空间:名字，不带 #：" + blades);
        check(root.has("hilts") && root.get("hilts").isJsonObject(), file, "缺 hilts，或者不是对象");
        var hilts = new LinkedHashMap<String, String>();
        var table = root.getAsJsonObject("hilts");
        for (String item : table.keySet()) {
            check(FULL_ID.matcher(item).matches(), file, "hilts 的键要写成 命名空间:名字：" + item);
            String hilt = text(table, file, item);
            check(HILT.matcher(hilt).matches() && !hilt.equals(PLAIN), file, "柄组要叫 hilt_ 加名字，不能是 " + PLAIN + "：" + hilt);
            hilts.put(item, hilt);
        }
        String stow = text(root, file, "stow_animation");
        check(STOW.matcher(stow).matches(), file, "stow_animation 要以 _sheath_stow 结尾，不带命名空间：" + stow);
        return new SheathSpec(id, blades, Map.copyOf(hilts), stow);
    }

    /** @param item 插在里面的物品 id；空鞘（拔在手里也算空）写 null */
    public List<String> segments(String item) {
        return item == null ? List.of(SHEATH) : List.of(SHEATH, hilts.getOrDefault(item, PLAIN));
    }

    /** 模型里必须有的顶层组。 */
    public List<String> groups() {
        var groups = new ArrayList<>(List.of(SHEATH, PLAIN));
        hilts.values().stream().distinct().sorted().forEach(groups::add);
        return groups;
    }

    private static String text(JsonObject root, String file, String key) {
        check(root.has(key) && root.get(key).isJsonPrimitive() && root.getAsJsonPrimitive(key).isString(), file,
                "缺 " + key + "，或者不是字符串");
        return root.get(key).getAsString();
    }

    private static void check(boolean fine, String file, String problem) {
        if (!fine) {
            throw invalid(file, problem);
        }
    }

    private static IllegalArgumentException invalid(String file, String problem) {
        return new IllegalArgumentException("sheaths/" + file + "：" + problem);
    }
}
