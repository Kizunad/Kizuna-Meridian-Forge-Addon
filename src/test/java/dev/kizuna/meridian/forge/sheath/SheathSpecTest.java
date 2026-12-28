package dev.kizuna.meridian.forge.sheath;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class SheathSpecTest {
    private static final String GOOD = """
            {"id": "x", "blades": "minecraft:swords", "hilts": {"meridian_forge:dingda_sword": "hilt_dingda_sword"},
             "stow_animation": "x_sheath_stow"}""";

    private static void rejects(String from, String to, String field) {
        assertTrue("样例里没有 " + from, GOOD.contains(from));
        var failure = assertThrows(IllegalArgumentException.class, () -> SheathSpec.parse("x.json", GOOD.replace(from, to)));
        assertTrue(failure.getMessage(), failure.getMessage().contains("x.json") && failure.getMessage().contains(field));
    }

    @Test
    public void drawsTheHiltOfWhateverIsInside() {
        var spec = SheathSpec.parse("x.json", GOOD);
        assertEquals(List.of("sheath"), spec.segments(null));
        assertEquals(List.of("sheath", "hilt_dingda_sword"), spec.segments("meridian_forge:dingda_sword"));
        assertEquals(List.of("sheath", "hilt_plain"), spec.segments("minecraft:iron_sword"));
        assertEquals(List.of("sheath", "hilt_plain", "hilt_dingda_sword"), spec.groups());
    }

    @Test
    public void mistakesNameTheFileAndField() {
        rejects("\"id\": \"x\"", "\"id\": \"y\"", "文件名");
        rejects("minecraft:swords", "#minecraft:swords", "blades");
        rejects("hilt_dingda_sword", "sword", "hilt_");
        rejects("hilt_dingda_sword", "hilt_plain", "hilt_plain");
        rejects("meridian_forge:dingda_sword", "dingda_sword", "hilts");
        rejects("\"hilts\"", "\"hilt\"", "hilt");
        rejects("x_sheath_stow", "x_sheath_draw", "stow_animation");
    }
}
