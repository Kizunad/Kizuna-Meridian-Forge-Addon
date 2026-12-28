package dev.kizuna.meridian.forge.arms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.junit.Test;

/** 每件兵器的登记数据和真正生效的标签、判定长度、模型、贴图、文字对得上。 */
public class ArmsDataTest {
    private static final Path DATA = Path.of("src/main/resources/data");
    private static final Path ASSETS = Path.of("src/main/resources/assets/meridian_forge");
    private static final String NAMESPACE = "meridian_forge:";
    /** 登记的长度和模型最多差几米。 */
    private static final double LENGTH_SLACK = 0.03;
    /** 棍握在中段，出手时把往后滑：至少从离尾两成的地方算起。 */
    private static final double STAFF_SHARE = 0.8;

    private static JsonObject json(Path file) throws IOException {
        assertTrue("缺 " + file, Files.isRegularFile(file));
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private static List<ArmsSpec> arms() throws IOException {
        var arms = new ArrayList<ArmsSpec>();
        try (var files = Files.list(DATA.resolve("meridian_forge/arms"))) {
            for (Path file : files.sorted().toList()) {
                arms.add(ArmsSpec.parse(file.getFileName().toString(), Files.readString(file)));
            }
        }
        assertFalse("一件兵器都没有", arms.isEmpty());
        return arms;
    }

    /** 物品定义里提到的所有模型。 */
    private static void models(JsonElement element, List<String> found) {
        if (element.isJsonArray()) {
            element.getAsJsonArray().forEach(child -> models(child, found));
        } else if (element.isJsonObject()) {
            element.getAsJsonObject().entrySet().forEach(entry -> {
                if (entry.getKey().equals("model") && entry.getValue().isJsonPrimitive()) {
                    found.add(entry.getValue().getAsString());
                }
                models(entry.getValue(), found);
            });
        }
    }

    @Test
    public void tagsMatch() throws IOException {
        for (ArmsSpec spec : arms()) {
            for (String tag : spec.tags()) {
                String[] parts = tag.split(":");
                var values = json(DATA.resolve(parts[0] + "/tags/item/" + parts[1] + ".json")).getAsJsonArray("values");
                assertTrue(spec.id() + " 不在标签 " + tag, values.asList().stream()
                        .anyMatch(value -> value.isJsonPrimitive() && value.getAsString().equals(NAMESPACE + spec.id())));
            }
        }
    }

    @Test
    public void lengthsMatch() throws IOException {
        var lengths = new HashMap<String, Double>();
        json(DATA.resolve("meridian_forge/meridian_weapon_length/arms.json")).getAsJsonArray("entries").forEach(entry ->
                lengths.put(entry.getAsJsonObject().get("item").getAsString(), entry.getAsJsonObject().get("length").getAsDouble()));
        for (ArmsSpec spec : arms()) {
            // 弓弩的判定不加长，长度表里不该有它。
            Double expected = spec.kind().handling().ranged() ? null : (Double) spec.length();
            assertEquals(spec.id() + " 的判定长度", expected, lengths.get(NAMESPACE + spec.id()));
        }
    }

    @Test
    public void lengthsFollowTheModels() throws IOException {
        var wrong = new ArrayList<String>();
        for (ArmsSpec spec : arms()) {
            if (spec.kind().handling().ranged()) {
                continue;
            }
            double measured = measured(spec);
            // 软兵器收在手里，甩开只会更长；别的都要和模型一样长。
            boolean fits = spec.unfolds() ? spec.length() > measured : Math.abs(spec.length() - measured) <= LENGTH_SLACK;
            if (!fits) {
                wrong.add(String.format("%s 写的是 %.2f，模型量出来 %.2f", spec.id(), spec.length(), measured));
            }
        }
        assertTrue("arms/*.json 的 length 和手持模型对不上：" + wrong, wrong.isEmpty());
    }

    /** 手持模型里握点到尖的长度；背包图标那种平面模型不算。 */
    private static double measured(ArmsSpec spec) throws IOException {
        var models = new ArrayList<String>();
        models(json(ASSETS.resolve("items/" + spec.id() + ".json")), models);
        double longest = 0;
        for (String name : models) {
            var model = json(ASSETS.resolve("models/" + name.substring(NAMESPACE.length()) + ".json"));
            if (model.has("elements")) {
                var size = HeldModel.measure(model);
                longest = Math.max(longest, spec.kind() == ArmsSpec.Kind.STAFF
                        ? Math.max(size.tip(), STAFF_SHARE * size.total()) : size.tip());
            }
        }
        assertTrue(spec.id() + " 没有能量长度的手持模型", longest > 0);
        return longest;
    }

    @Test
    public void everyArmHasModelsAndTextures() throws IOException {
        for (ArmsSpec spec : arms()) {
            var models = new ArrayList<String>();
            models(json(ASSETS.resolve("items/" + spec.id() + ".json")), models);
            assertFalse(spec.id() + " 没有模型", models.isEmpty());
            for (String model : models) {
                assertTrue(spec.id() + " 用了别处的模型 " + model, model.startsWith(NAMESPACE));
                var textures = json(ASSETS.resolve("models/" + model.substring(NAMESPACE.length()) + ".json")).getAsJsonObject("textures");
                for (var texture : textures.entrySet()) {
                    String name = texture.getValue().getAsString();
                    assertTrue(model + " 缺贴图 " + name, name.startsWith(NAMESPACE)
                            && Files.isRegularFile(ASSETS.resolve("textures/" + name.substring(NAMESPACE.length()) + ".png")));
                }
            }
        }
    }

    /** 一手一把的，左手那把照模型的左手摆法画，漏写会画在手腕正中。 */
    @Test
    public void pairedArmsPoseBothHands() throws IOException {
        var paired = arms().stream().filter(spec -> spec.tags().contains(NAMESPACE + "paired")).toList();
        assertEquals("登记和标签对不上", json(DATA.resolve("meridian_forge/tags/item/paired.json")).getAsJsonArray("values").size(),
                paired.size());
        for (ArmsSpec spec : paired) {
            var display = json(ASSETS.resolve("models/item/weapon/" + spec.id() + ".json")).getAsJsonObject("display");
            assertTrue(spec.id() + " 缺一只手的摆法", display.has("thirdperson_righthand") && display.has("thirdperson_lefthand"));
        }
    }

    @Test
    public void creativeArmsHaveIcons() throws IOException {
        for (ArmsSpec spec : arms()) {
            assertTrue(spec.id() + " 没有背包图标，不能进创造标签页", !spec.creative()
                    || Files.isRegularFile(ASSETS.resolve("textures/item/" + spec.id() + ".png")));
        }
    }

    @Test
    public void everyArmHasItsNameAndLore() throws IOException {
        for (String language : List.of("zh_cn", "en_us")) {
            var lang = json(ASSETS.resolve("lang/" + language + ".json"));
            for (ArmsSpec spec : arms()) {
                String key = "item.meridian_forge." + spec.id();
                assertTrue(language + " 缺 " + key, lang.has(key) && lang.has(key + ".lore"));
            }
        }
    }
}
