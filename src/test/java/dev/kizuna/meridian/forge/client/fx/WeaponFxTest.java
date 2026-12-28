package dev.kizuna.meridian.forge.client.fx;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public final class WeaponFxTest {
    private static JsonObject sheet() {
        return JsonParser.parseString("""
                {"idle": {"at": "fx_core", "kind": "ember", "color": "#c2401c", "every": 1.6, "size": 0.04,
                          "path": ["fx_edge_a", "fx_edge_b"], "fall": true, "note": "说明不读"},
                 "draw": {"color": "#ff9440", "seconds": 0.45, "sound": null},
                 "sheathe": {"color": "#8a2a14", "seconds": 0.35},
                 "trail": {"from": "fx_edge_a", "to": "fx_edge_b", "color": "#d8552a", "tail_color": "#2a1512",
                           "width": 0.6, "seconds": 0.28},
                 "hit": {"kind": "ember", "color": "#ff8a3c", "count": 9},
                 "ground": {"color": "#c2401c", "size": 0.5},
                 "mounts": {"fx_edge_a": [8, 11, 8], "fx_edge_b": [8, 32, 8], "fx_core": [8, 18, 8]}}
                """).getAsJsonObject();
    }

    @Test
    public void readsColorsAndTurnsPixelsIntoBlocks() {
        WeaponFx fx = WeaponFx.parse(sheet());
        assertEquals(0xC2401C, fx.idle().color());
        assertEquals(2f, fx.trails().getFirst().to().y, 0);
        assertTrue(fx.idle().fall());
    }

    @Test
    public void forkedBladeGivesSeveralTrailsAndBowGivesNone() {
        JsonObject forked = sheet();
        var both = JsonParser.parseString("[]").getAsJsonArray();
        both.add(forked.get("trail"));
        both.add(forked.get("trail").deepCopy());
        forked.add("trail", both);
        assertEquals(2, WeaponFx.parse(forked).trails().size());
        JsonObject bow = sheet();
        bow.getAsJsonObject("trail").addProperty("to", "fx_edge_a");
        assertTrue(WeaponFx.parse(bow).trails().isEmpty());
    }

    @Test
    public void readsStarKinds() {
        JsonObject star = sheet();
        star.getAsJsonObject("idle").addProperty("kind", "star");
        star.getAsJsonObject("hit").addProperty("kind", "star");
        WeaponFx fx = WeaponFx.parse(star);
        assertEquals(WeaponFx.IdleKind.STAR, fx.idle().kind());
        assertEquals(WeaponFx.HitKind.STAR, fx.hit().kind());
    }

    @Test
    public void soundsAreOptionalButNamesAreChecked() {
        assertTrue(WeaponFx.parse(sheet()).sounds().isEmpty());
        JsonObject loud = sheet();
        loud.add("sounds", JsonParser.parseString("{\"draw\": \"a:b\", \"release\": \"a:c\"}"));
        assertEquals("a:c", WeaponFx.parse(loud).sounds().get(WeaponFx.Cue.RELEASE));
        loud.getAsJsonObject("sounds").addProperty("shout", "a:d");
        assertThrows(IllegalArgumentException.class, () -> WeaponFx.parse(loud));
    }

    @Test
    public void refusesBadSheets() {
        JsonObject mount = sheet();
        mount.getAsJsonObject("idle").addProperty("at", "fx_nowhere");
        JsonObject color = sheet();
        color.getAsJsonObject("hit").addProperty("color", "red");
        JsonObject seconds = sheet();
        seconds.getAsJsonObject("trail").addProperty("seconds", 9);
        for (JsonObject bad : new JsonObject[] {mount, color, seconds}) {
            assertThrows(IllegalArgumentException.class, () -> WeaponFx.parse(bad));
        }
    }

    @Test
    public void levelReadsBackWhatItWrites() {
        for (WeaponFxLevel level : WeaponFxLevel.values()) {
            assertEquals(level, WeaponFxLevel.parse(level.id()));
        }
        assertEquals(WeaponFxLevel.FULL, WeaponFxLevel.parse(null));
        assertThrows(IllegalArgumentException.class, () -> WeaponFxLevel.parse("bright"));
    }
}
