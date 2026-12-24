package dev.kizuna.meridian.forge.shield;

import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;

/** 盾的登记表：写错拒绝，垂手和举起两个模型、贴图、文字齐全。 */
public class ShieldDataTest {
    private static final Path DATA = Path.of("src/main/resources/data/meridian_forge/shield");
    private static final Path ASSETS = Path.of("src/main/resources/assets/meridian_forge");

    private static ShieldSpec parse(String name, String text) {
        return ShieldSpec.parse(new JarTable.Row("shield/" + name, text));
    }

    @Test
    public void mistakesAreRefused() throws IOException {
        String good = Files.readString(DATA.resolve("rattan_shield.json"));
        parse("rattan_shield.json", good);
        assertThrows(IllegalArgumentException.class, () -> parse("rattan_shield.json", good.replace("260", "0")));
        assertThrows(IllegalArgumentException.class, () -> parse("rattan_shield.json", good.replace("260", "2.5")));
        assertThrows(IllegalArgumentException.class, () -> parse("rattan_shield.json", good.replace("minecraft:vine", "vine")));
    }

    @Test
    public void everyShieldHasItsLooks() throws IOException {
        try (var files = Files.list(DATA)) {
            for (Path file : files.toList()) {
                var spec = parse(file.getFileName().toString(), Files.readString(file));
                String definition = Files.readString(ASSETS.resolve("items/" + spec.id() + ".json"));
                for (String model : new String[] {"weapon/" + spec.id(), "weapon/" + spec.id() + "_blocking"}) {
                    assertTrue(spec.id() + " 没用上 " + model, definition.contains("meridian_forge:item/" + model + "\""));
                    assertTrue("缺模型 " + model, Files.isRegularFile(ASSETS.resolve("models/item/" + model + ".json")));
                }
                assertTrue("缺贴图 " + spec.id(), Files.isRegularFile(ASSETS.resolve("textures/item/weapon/" + spec.id() + ".png")));
                assertTrue(spec.id() + " 没有背包图标，不能进创造标签页",
                        !spec.creative() || Files.isRegularFile(ASSETS.resolve("textures/item/" + spec.id() + ".png")));
                for (String language : new String[] {"zh_cn", "en_us"}) {
                    var lang = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/" + language + ".json"))).getAsJsonObject();
                    String key = "item.meridian_forge." + spec.id();
                    assertTrue(language + " 缺 " + key, lang.has(key) && lang.has(key + ".lore"));
                }
            }
        }
    }
}
