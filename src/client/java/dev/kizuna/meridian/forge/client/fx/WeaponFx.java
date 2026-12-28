package dev.kizuna.meridian.forge.client.fx;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.joml.Vector3f;

/**
 * 一件神兵的特效单，来自 {@code assets/<命名空间>/weapon_fx/<模型 id>.json}。坐标已换成物品模型空间里的格。
 * 给人看的说明字段（{@code _}、note、sound、sound_want 等）不读。
 */
public record WeaponFx(Idle idle, Flash draw, Flash sheathe, List<Trail> trails, Hit hit, Ground ground,
                       Map<Cue, String> sounds) {
    /** 拿着时的样子。 */
    public enum IdleKind { EMBER, TIDE, SPROUT, MIST, GLOW, SPARK, STAR }

    /** 打中时迸出来的东西。 */
    public enum HitKind { FROST, EMBER, ARC, SPLINTER, BONE, STAR }

    /** 什么时候出声。PULL、RELEASE 只有弓用。 */
    public enum Cue { DRAW, SHEATHE, PULL, RELEASE, HIT }

    /** @param every 走完一轮多少秒；fall 走到头往下掉 */
    public record Idle(IdleKind kind, Vector3f at, Vector3f from, Vector3f to, int color, float every, float size,
                       boolean fall) { }

    /** 出鞘、收鞘的一闪。 */
    public record Flash(int color, float seconds) { }

    /** 一道拖尾。width 是从刃尖往刃根占多长（0 到 1）。 */
    public record Trail(Vector3f from, Vector3f to, int color, int tailColor, float width, float seconds) { }

    public record Hit(HitKind kind, int color, int count) { }

    public record Ground(int color, float size) { }

    private static final float PIXELS = 16;
    private static final int MAX_COUNT = 32;
    private static final float MAX_SECONDS = 1;
    private static final float MAX_EVERY = 60;

    public static WeaponFx parse(JsonObject root) {
        Map<String, Vector3f> mounts = new HashMap<>();
        for (var entry : object(root, "mounts").entrySet()) {
            mounts.put(entry.getKey(), point(entry.getValue()));
        }
        JsonObject idle = object(root, "idle");
        Vector3f at = mount(mounts, text(idle, "at"));
        Vector3f from = at;
        Vector3f to = at;
        if (idle.has("path")) {
            from = mount(mounts, idle.getAsJsonArray("path").get(0).getAsString());
            to = mount(mounts, idle.getAsJsonArray("path").get(1).getAsString());
        }
        JsonObject hit = object(root, "hit");
        JsonObject ground = object(root, "ground");
        return new WeaponFx(
                new Idle(kind(IdleKind.class, idle), at, from, to, color(idle, "color"),
                        number(idle, "every", 0.1f, MAX_EVERY), number(idle, "size", 0.005f, 1),
                        idle.has("fall") && idle.get("fall").getAsBoolean()),
                flash(object(root, "draw")), flash(object(root, "sheathe")), trails(root.get("trail"), mounts),
                new Hit(kind(HitKind.class, hit), color(hit, "color"), (int) number(hit, "count", 0, MAX_COUNT)),
                new Ground(color(ground, "color"), number(ground, "size", 0, 2)), sounds(root));
    }

    private static Map<Cue, String> sounds(JsonObject root) {
        // 没写的那一下就不出声。
        Map<Cue, String> sounds = new EnumMap<>(Cue.class);
        if (root.has("sounds")) {
            object(root, "sounds").entrySet().forEach(entry -> sounds.put(
                    Cue.valueOf(entry.getKey().toUpperCase(Locale.ROOT)), entry.getValue().getAsString()));
        }
        return sounds;
    }

    private static List<Trail> trails(JsonElement raw, Map<String, Vector3f> mounts) {
        // 一道写对象，分叉的刃写数组。
        List<JsonObject> each = new ArrayList<>();
        if (raw == null) {
            throw new IllegalArgumentException("缺 trail");
        }
        if (raw.isJsonArray()) {
            raw.getAsJsonArray().forEach(one -> each.add(one.getAsJsonObject()));
        } else {
            each.add(raw.getAsJsonObject());
        }
        List<Trail> trails = new ArrayList<>();
        for (JsonObject one : each) {
            Vector3f from = mount(mounts, text(one, "from"));
            Vector3f to = mount(mounts, text(one, "to"));
            if (from.equals(to)) {
                // 弓：两端同一点，没有挥砍拖尾。
                continue;
            }
            trails.add(new Trail(from, to, color(one, "color"), color(one, "tail_color"),
                    number(one, "width", 0.01f, 1), number(one, "seconds", 0.05f, MAX_SECONDS)));
        }
        return List.copyOf(trails);
    }

    private static Flash flash(JsonObject json) {
        return new Flash(color(json, "color"), number(json, "seconds", 0.05f, MAX_SECONDS));
    }

    private static JsonObject object(JsonObject json, String key) {
        if (!json.has(key) || !json.get(key).isJsonObject()) {
            throw new IllegalArgumentException("缺 " + key);
        }
        return json.getAsJsonObject(key);
    }

    private static String text(JsonObject json, String key) {
        if (!json.has(key)) {
            throw new IllegalArgumentException("缺 " + key);
        }
        return json.get(key).getAsString();
    }

    private static <E extends Enum<E>> E kind(Class<E> type, JsonObject json) {
        return Enum.valueOf(type, text(json, "kind").toUpperCase(Locale.ROOT));
    }

    private static int color(JsonObject json, String key) {
        String text = text(json, key);
        if (!text.matches("#[0-9a-fA-F]{6}")) {
            throw new IllegalArgumentException(key + " 要写成 #rrggbb：" + text);
        }
        return Integer.parseInt(text.substring(1), 16);
    }

    private static float number(JsonObject json, String key, float min, float max) {
        if (!json.has(key)) {
            throw new IllegalArgumentException("缺 " + key);
        }
        float value = json.get(key).getAsFloat();
        if (!(value >= min && value <= max)) {
            throw new IllegalArgumentException(key + " 要在 " + min + " 到 " + max + " 之间：" + value);
        }
        return value;
    }

    private static Vector3f mount(Map<String, Vector3f> mounts, String name) {
        Vector3f found = mounts.get(name);
        if (found == null) {
            throw new IllegalArgumentException("mounts 里没有 " + name);
        }
        return found;
    }

    private static Vector3f point(JsonElement raw) {
        var array = raw.getAsJsonArray();
        Vector3f point = new Vector3f(array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat());
        if (!point.isFinite()) {
            throw new IllegalArgumentException("挂点不是有限数：" + raw);
        }
        return point.div(PIXELS);
    }
}
