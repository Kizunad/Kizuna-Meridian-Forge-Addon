package dev.kizuna.meridian.forge.hidden;

import static org.junit.Assert.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.Test;

/** 每件暗器的图标、手里的模型、文字、配方齐全，另有飞行和停住的模型，Hidden-Weapons 附属按名字取。 */
public class HiddenWeaponsDataTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/meridian_forge");
    private static final Path RECIPES = Path.of("src/main/resources/data/meridian_forge/recipe");
    private static final List<String> FLYING = List.of("sleeve_bolt", "plum_dart", "iron_lotus_seed", "locust_stone");

    private static void exists(Path file) {
        assertTrue("缺 " + file, Files.isRegularFile(file));
    }

    private static void model(String name) {
        exists(ASSETS.resolve("items/" + name + ".json"));
        exists(ASSETS.resolve("models/item/weapon/" + name + ".json"));
        exists(ASSETS.resolve("textures/item/weapon/" + name + ".png"));
    }

    private static void item(String id) throws IOException {
        model(id);
        exists(ASSETS.resolve("models/item/" + id + ".json"));
        exists(ASSETS.resolve("textures/item/" + id + ".png"));
        exists(RECIPES.resolve(id + ".json"));
        for (String language : List.of("zh_cn", "en_us")) {
            var lang = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/" + language + ".json"))).getAsJsonObject();
            String key = "item.meridian_forge." + id;
            assertTrue(language + " 缺 " + key, lang.has(key) && lang.has(key + ".lore"));
        }
    }

    @Test
    public void everyHiddenWeaponIsComplete() throws IOException {
        for (String id : FLYING) {
            item(id);
            model(id + "_fly");
            model(id + "_stuck");
        }
    }
}
