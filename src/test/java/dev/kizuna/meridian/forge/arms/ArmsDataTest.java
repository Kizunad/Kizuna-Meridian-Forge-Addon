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
