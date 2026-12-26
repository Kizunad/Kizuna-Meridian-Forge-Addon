package dev.kizuna.meridian.forge.worn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.Test;

/** 穿戴兵器的登记和数据一一对得上：登记的每件都有加伤数据、模型、图标和文字，没有多出来的数据。 */
public class WornArmsDataTest {
    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Path ASSETS = RESOURCES.resolve("assets/meridian_forge");
    private static final Path REGISTRY = RESOURCES.resolve("bs3d/forge");

    private static Set<String> found(String pattern, String text) {
        var names = new TreeSet<String>();
        Pattern.compile(pattern).matcher(text).results().forEach(match -> names.add(match.group(1)));
        return names;
    }

    @Test
    public void everyPieceHasItsDataModelAndWords() throws IOException {
        String registry = Files.readString(REGISTRY.resolve("worn_arms.txtpb"));
        Set<String> items = found("(?m)^  id: \"meridian_forge:(\\w+)\"", registry);
        var data = new TreeSet<String>();
        try (var files = Files.list(RESOURCES.resolve("data/meridian_forge/worn_arms"))) {
            files.forEach(file -> data.add(file.getFileName().toString().replace(".json", "")));
        }
        assertEquals("登记和加伤数据对不上", items, data);
        for (String model : found("file: \"([^\"]+)\"", registry)) {
            assertTrue("缺模型 " + model, Files.isRegularFile(REGISTRY.resolve(model)));
        }
        assertEquals("有的没进创造标签页", items.size(),
                registry.lines().filter("  creative_tab: \"minecraft:combat\""::equals).count());
        String durable = Files.readString(RESOURCES.resolve("data/minecraft/tags/item/enchantable/durability.json"));
        for (String item : items) {
            assertTrue("缺物品定义 " + item, Files.isRegularFile(ASSETS.resolve("items/" + item + ".json")));
            assertTrue("缺图标 " + item, Files.isRegularFile(ASSETS.resolve("textures/item/" + item + ".png")));
            assertTrue(item + " 附不上耐久", durable.contains("\"meridian_forge:" + item + "\""));
            for (String language : new String[] {"zh_cn", "en_us"}) {
                var lang = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/" + language + ".json"))).getAsJsonObject();
                String key = "item.meridian_forge." + item;
                assertTrue(language + " 缺 " + key, lang.has(key) && lang.has(key + ".lore"));
            }
        }
    }
}
