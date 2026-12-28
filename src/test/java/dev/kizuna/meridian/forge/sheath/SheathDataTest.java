package dev.kizuna.meridian.forge.sheath;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/** 每只鞘的数据和 BS3D 挂件清单、模型分组对得上；图标、底图、剪辑各用各的。 */
public class SheathDataTest {
    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Path SPRITES = RESOURCES.resolve("assets/meridian_forge/textures/gui/sprites");
    private static final Path BS3D = RESOURCES.resolve("bs3d/forge");
    private static final String NAMESPACE = "meridian_forge:";
    private static final String CLIPS = "/assets/kizuna_players_animation/animations/";
    private static final String CLIP_PREFIX = "animation.kizuna_players_animation.player.";
    private static final double TICKS_PER_SECOND = 20;

    private static List<SheathSpec> sheaths() throws IOException {
        var sheaths = new ArrayList<SheathSpec>();
        try (var files = Files.list(RESOURCES.resolve("data/meridian_forge/sheaths"))) {
            for (Path file : files.sorted().toList()) {
                sheaths.add(SheathSpec.parse(file.getFileName().toString(), Files.readString(file)));
            }
        }
        assertFalse("一只鞘都没有", sheaths.isEmpty());
        return sheaths;
    }

    /** 清单里这一件的整段文字。 */
    private static String entry(SheathSpec spec) throws IOException {
        for (String item : Files.readString(BS3D.resolve("items.txtpb")).split("(?m)^items \\{")) {
            if (item.contains("id: \"" + NAMESPACE + spec.id() + "\"")) {
                return item;
            }
        }
        throw new AssertionError("挂件清单里没有 " + spec.id());
    }

    private static String field(String entry, String name) {
        Matcher matcher = Pattern.compile("\\b" + name + ": \"([^\"]*)\"").matcher(entry);
        assertTrue("挂件清单缺 " + name, matcher.find());
        return matcher.group(1);
    }

    @Test
    public void manifestTakesTheSameBlades() throws IOException {
        for (SheathSpec spec : sheaths()) {
            assertEquals(spec.id() + " 收的兵器", spec.blades(), field(entry(spec), "tag"));
        }
    }

    @Test
    public void modelHasEveryGroup() throws IOException {
        for (SheathSpec spec : sheaths()) {
            assertTrue(spec.id() + " 要按顶层组画", entry(spec).contains("MODEL_RENDER_MODE_RAW_SEGMENTS"));
            var groups = new HashSet<String>();
            JsonParser.parseString(Files.readString(BS3D.resolve(field(entry(spec), "file")))).getAsJsonObject()
                    .getAsJsonArray("outliner").forEach(group -> groups.add(group.getAsJsonObject().get("name").getAsString()));
            assertEquals(spec.id() + " 的模型分组", new HashSet<>(spec.groups()), groups);
        }
    }

    /** draw_ticks 是常人做完整段拔剑的刻数；和 PA 剪辑的长度对不上，就会被无故放慢或从半截接进去。 */
    @Test
    public void drawTicksMatchTheClip() throws IOException {
        for (SheathSpec spec : sheaths()) {
            String clip = field(entry(spec), "draw_animation").split(":")[1];
            Matcher ticks = Pattern.compile("\\bdraw_ticks: (\\d+)").matcher(entry(spec));
            assertTrue(spec.id() + " 缺 draw_ticks", ticks.find());
            try (var input = SheathDataTest.class.getResourceAsStream(CLIPS + clip + ".animation.json")) {
                assertNotNull("拔剑剪辑不在 PA 里：" + clip, input);
                double seconds = JsonParser.parseString(new String(input.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject()
                        .getAsJsonObject("animations").getAsJsonObject(CLIP_PREFIX + clip).get("animation_length").getAsDouble();
                assertEquals(spec.id() + " 的 draw_ticks 要等于剪辑全长", Math.round(seconds * TICKS_PER_SECOND),
                        Long.parseLong(ticks.group(1)));
            }
        }
    }

    /** stow_ticks 是收剑剪辑走到 release（剑回到鞘里）那一刻，不是整段长度；清单和数据里写的要是同一段。 */
    @Test
    public void stowTicksMatchTheRelease() throws IOException {
        for (SheathSpec spec : sheaths()) {
            String clip = field(entry(spec), "stow_animation").split(":")[1];
            assertEquals(spec.id() + " 的收剑剪辑，清单和数据要一致", spec.stowAnimation(), clip);
            Matcher ticks = Pattern.compile("\\bstow_ticks: (\\d+)").matcher(entry(spec));
            assertTrue(spec.id() + " 缺 stow_ticks", ticks.find());
            try (var input = SheathDataTest.class.getResourceAsStream(CLIPS + clip + ".animation.json")) {
                assertNotNull("收剑剪辑不在 PA 里：" + clip, input);
                var releases = JsonParser.parseString(new String(input.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject()
                        .getAsJsonObject("animations").getAsJsonObject(CLIP_PREFIX + clip).getAsJsonObject("timeline").entrySet().stream()
                        .filter(at -> at.getValue().toString().contains("\"release\"")).map(at -> Double.parseDouble(at.getKey())).toList();
                assertEquals(clip + " 要正好一个 release", 1, releases.size());
                assertEquals(spec.id() + " 的 stow_ticks 要等于 release 那一刻", Math.round(releases.getFirst() * TICKS_PER_SECOND),
                        Long.parseLong(ticks.group(1)));
            }
        }
    }

    /** 神兵不进创造标签页，它的鞘也不进；什么都不写的话 BS3D 会把它放进背包自己那一栏。 */
    @Test
    public void onlyTheOrdinaryScabbardIsInTheCreativeTabs() throws IOException {
        for (SheathSpec spec : sheaths()) {
            boolean ordinary = spec.id().equals("dingda_scabbard");
            assertEquals(spec.id() + " 进不进创造标签页", !ordinary, entry(spec).contains("hidden_from_creative: true"));
            assertEquals(spec.id() + " 的标签页", ordinary, entry(spec).contains("creative_tab: \"minecraft:combat\""));
        }
    }

    @Test
    public void nothingIsBorrowed() throws IOException {
        var stows = new HashSet<String>();
        for (SheathSpec spec : sheaths()) {
            assertTrue(spec.id() + " 的收剑剪辑和别的鞘重了", stows.add(spec.stowAnimation()));
        }
        for (String name : List.of("icon", "outline", "draw_animation", "file")) {
            var used = new HashSet<String>();
            for (SheathSpec spec : sheaths()) {
                String value = field(entry(spec), name);
                assertTrue(spec.id() + " 的 " + name + " 和别的鞘重了：" + value, used.add(value));
                if (name.equals("icon") || name.equals("outline")) {
                    assertTrue(spec.id() + " 用了别处的 " + value, value.startsWith(NAMESPACE)
                            && Files.isRegularFile(SPRITES.resolve(value.substring(NAMESPACE.length()) + ".png")));
                }
            }
        }
    }
}
