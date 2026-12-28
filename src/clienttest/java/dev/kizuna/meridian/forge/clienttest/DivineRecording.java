package dev.kizuna.meridian.forge.clienttest;

import dev.kizuna.meridian.forge.client.PairedArms;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * 兵器的近景，不点名时拍神兵：人站着，镜头绕到斜前、正侧、背后各看两秒，挥一下，再放慢挥一下，最后凑到兵器跟前看。
 * 机位照兵器画出来的实际位置算，长兵也整根在画面里。段名是 portrait_ 加物品名，每段另存一份 shots.txt 记各镜头起止帧。
 */
public final class DivineRecording implements FabricClientGameTest {
    /** 镜头位置和朝向，角度是游戏里的偏航和俯仰。 */
    public record View(Vec3 eye, float yaw, float pitch) {
        static View from(Vec3 eye, Vec3 target) {
            var along = target.subtract(eye).normalize();
            return new View(eye, (float) (Mth.atan2(-along.x, along.z) * Mth.RAD_TO_DEG),
                    (float) (-Math.asin(along.y) * Mth.RAD_TO_DEG));
        }
    }

    private static final Path FRAMES = Path.of("../arms-frames");
    private static final String PREFIX = "portrait_";
    private static final String TAKE = System.getProperty("meridian.forge.take", "");
    private static final List<String> DIVINE = List.of("flowing_ember_yi", "frost_letter", "waking_thunder",
            "spring_mirror", "prairie_fire", "cloud_prop", "cold_halberd", "spine_whip", "swaying_light");
    /** 盾牌另拍举起来的样子。 */
    private static final List<String> SHIELDS = List.of("rattan_shield", "iron_shield", "long_shield");
    /** 弓弩另拍一次上弦：{@link #DRAW} 刻里按住不放，放手后看上好矢的样子。 */
    private static final Map<String, Integer> DRAW = Map.of("hand_crossbow", 24, "repeating_crossbow", 78, "hunting_bow", 30);
    private static final int ARROWS = 16;
    private static final int WIDTH = 1280;
    private static final int HEIGHT = 720;
    private static final int FOV = 45;
    private static final double TALL = Math.tan(FOV / 2.0 * Mth.DEG_TO_RAD);
    private static final double WIDE = TALL * WIDTH / HEIGHT;
    /** 画面四边留一点空。 */
    private static final double FILL = 0.92;
    private static final int STAND = 100;
    private static final int SECOND = 20;
    private static final int SETTLE = 40;
    /** 人占画面高七成以上的机位；长兵装不下时才往后退。 */
    private static final double NEAR = 2.75;
    /** 挥动的画面最多退到这里，再远就看不清兵器。 */
    private static final double SWING_FAR = 3.6;
    /** 长矛直刺时伸得远，要退到这里枪尖才不出画面。 */
    private static final double THRUST_FAR = 5.2;
    private static final int SWING_TICKS = 14;
    /** 放慢时一刻画四张，就是四分之一速。 */
    private static final int SLOW = 4;
    private static final double CLOSE = 1;
    /** 站着的人占的地方。 */
    private static final AABB BODY = new AABB(-0.45, STAND, -0.25, 0.45, STAND + 1.9, 0.25);
    /** 右上臂正中：人面朝南，右手在西边。 */
    private static final Vec3 UPPER_ARM = new Vec3(-0.35, STAND + 1.15, 0);

    private static volatile View view;

    private ClientGameTestContext context;
    private TestServerContext host;
    private Path folder;
    private int frame;
    private final List<String> shots = new ArrayList<>();

    public static View view() {
        return view;
    }

    /** 别的录像借这台镜头；给空就还给玩家。 */
    static void show(View wanted) {
        view = wanted;
    }

    /** 只点了近景、量距离的段时，别的录像不必再开一局。 */
    static boolean only(String takes) {
        return !takes.isEmpty() && List.of(takes.split(",")).stream().allMatch(name -> name.startsWith(PREFIX)
                || name.equals(ReachRecording.TAKE));
    }

    @Override
    public void runTest(ClientGameTestContext test) {
        // 点了名的不论是不是神兵都拍；没点名只拍神兵。
        var wanted = TAKE.isEmpty() ? DIVINE : Arrays.stream(TAKE.split(","))
                .filter(name -> name.startsWith(PREFIX)).map(name -> name.substring(PREFIX.length())).toList();
        if (wanted.isEmpty()) {
            return;
        }
        context = test;
        try (var world = test.worldBuilder().create()) {
            host = world.getServer();
            // 四面素灰墙当背景，深色浅色的兵器都衬得出来。
            for (String command : List.of("time set noon", "weather clear", "gamerule advance_time false",
                    "gamerule spawn_mobs false", "gamemode survival @a", "effect give @a resistance infinite 255 true",
                    "effect give @a saturation infinite 255 true",
                    "fill -10 99 -10 10 110 10 minecraft:light_gray_concrete hollow",
                    "fill -10 110 -10 10 110 10 minecraft:air",
                    "fill -9 99 -9 9 99 9 minecraft:spruce_planks",
                    "tp @a 0 " + STAND + " 0 0 0")) {
                host.runCommand(command);
            }
            world.getConnection().waitForChunksRender();
            test.runOnClient(client -> {
                client.options.fov().set(FOV);
                client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                if (!client.gui.hud.isHidden()) {
                    client.gui.hud.toggle();
                }
            });
            for (String item : wanted) {
                film(item);
            }
            Files.writeString(Path.of("../forge-client-results.txt"), "success=true\n");
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        } finally {
            view = null;
        }
    }

    private void film(String item) throws IOException {
        folder = FRAMES.resolve(PREFIX + item);
        Files.createDirectories(folder);
        try (var old = Files.newDirectoryStream(folder)) {
            for (var file : old) {
                Files.delete(file);
            }
        }
        frame = 0;
        shots.clear();
        boolean pair = item.equals("cold_halberd");
        host.runCommand("tp @a 0 " + STAND + " 0 0 0");
        host.runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            player.getInventory().clearContent();
            player.getInventory().setSelectedSlot(0);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack(item));
            if (DRAW.containsKey(item)) {
                player.getInventory().setItem(1, new ItemStack(Items.ARROW, ARROWS));
            }
            if (pair) {
                player.setItemInHand(InteractionHand.OFF_HAND, stack("heat_halberd"));
            }
        });
        context.getInput().lookAt(0, 0);
        view = orbit(BODY.getCenter(), 45, 0, NEAR);
        context.waitTicks(SETTLE);
        var held = measure();
        // 一手一把的只给一件，左手那把由 PairedArms 画出来。
        boolean twin = pair || stack(item).is(PairedArms.PAIRED);
        var still = new ArrayList<>(corners(BODY));
        still.addAll(held);
        if (twin) {
            still.addAll(context.computeOnClient(client -> HeldItemProbe.leftHand()));
        }

        still("front", fit(still, 45, Double.MAX_VALUE));
        still("side", fit(still, 90, Double.MAX_VALUE));
        still("back", fit(still, 155, Double.MAX_VALUE));

        if (SHIELDS.contains(item)) {
            raise();
        }
        if (DRAW.containsKey(item)) {
            draw(DRAW.get(item));
        }

        // 先空挥一次，把挥动扫过的地方都算进画面，再正式拍。
        var swept = new ArrayList<>(still);
        press();
        for (int tick = 0; tick < SWING_TICKS; tick++) {
            context.waitTick();
            swept.addAll(measure());
        }
        context.waitTicks(SECOND);
        view = fit(swept, 45, DIVINE.contains(item) && !item.equals("prairie_fire") ? SWING_FAR : THRUST_FAR);
        for (int pace : new int[] {1, SLOW}) {
            press();
            int from = frame;
            for (int tick = 0; tick < SWING_TICKS; tick++) {
                context.waitTick();
                for (int part = 1; part <= pace; part++) {
                    capture((float) part / pace);
                }
            }
            mark(pace == 1 ? "swing" : "slow", from);
            context.waitTicks(SECOND);
        }

        close("close", held, 1);
        if (twin) {
            var left = context.computeOnClient(client -> HeldItemProbe.leftHand());
            if (left.isEmpty()) {
                throw new AssertionError("左手的兵器没有画出来：" + item);
            }
            close("close_left", left, -1);
        }
        if (item.equals("spine_whip")) {
            // 从正背后绕到右侧，看尾梢有没有穿过上臂。
            moving("upper_arm", SECOND * 3, at -> orbit(UPPER_ARM, Mth.lerp(at / (SECOND * 3F), 180, 100), 10, CLOSE));
        }
        Files.write(folder.resolve("shots.txt"), shots);
    }

    /** 按住右键举起来，等举稳了从斜前、正侧、背后各看两秒。 */
    private void raise() {
        context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        context.waitTicks(SECOND);
        var raised = new ArrayList<>(corners(BODY));
        raised.addAll(measure());
        still("raised_front", fit(raised, 45, Double.MAX_VALUE));
        still("raised_side", fit(raised, 90, Double.MAX_VALUE));
        still("raised_back", fit(raised, 155, Double.MAX_VALUE));
        context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        context.waitTicks(SECOND);
    }

    /** 从斜前近处看完一整次上弦，放手后再从斜前、正侧各看两秒。弓这时已把箭射出去了。 */
    private void draw(int ticks) {
        var at = orbit(new Vec3(0, STAND + 1.2, 0.3), 60, 10, NEAR / 2);
        context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        moving("draw", ticks, tick -> at);
        context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        context.waitTicks(2);
        still("loaded_front", at);
        still("loaded_side", orbit(new Vec3(0, STAND + 1.2, 0.3), 90, 0, NEAR / 2));
    }

    private static ItemStack stack(String item) {
        var id = Identifier.fromNamespaceAndPath("meridian_forge", item);
        var stack = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
        if (stack.isEmpty()) {
            throw new AssertionError("游戏里没有这件兵器：" + id);
        }
        return stack;
    }

    // ---- 镜头 ----

    private void still(String name, View at) {
        moving(name, SECOND * 2, tick -> at);
    }

    private void moving(String name, int ticks, IntFunction<View> path) {
        int from = frame;
        for (int tick = 0; tick < ticks; tick++) {
            view = path.apply(tick);
            capture(1);
            context.waitTick();
        }
        mark(name, from);
    }

    /** 离兵器一格，从外侧看，顺着长度慢慢移过去；{@code side} 为 1 看右手，-1 看左手。 */
    private void close(String name, List<Vec3> weapon, int side) {
        var start = farthest(weapon, weapon.getFirst());
        var end = farthest(weapon, start);
        double length = start.distanceTo(end);
        var axis = end.subtract(start).normalize();
        var outside = new Vec3(-side, 0.35, 0.5);
        var facing = outside.subtract(axis.scale(outside.dot(axis))).normalize();
        // 画面横着能装下的就不移，装不下的移到两头都看得见。
        double slide = Math.max(0, length - 2 * CLOSE * TALL * FILL) / 2;
        var middle = start.add(end).scale(0.5);
        int ticks = SECOND * 3;
        moving(name, ticks, tick -> {
            var target = middle.add(axis.scale(Mth.lerp(tick / (ticks - 1.0), -slide, slide)));
            return View.from(target.add(facing.scale(CLOSE)), target);
        });
    }

    private static Vec3 farthest(List<Vec3> points, Vec3 from) {
        return points.stream().max((a, b) -> Double.compare(a.distanceToSqr(from), b.distanceToSqr(from))).orElseThrow();
    }

    /** 绕着 {@code target} 看：0 是正面，90 是右手那侧，180 是背后。 */
    private static View orbit(Vec3 target, double around, double above, double distance) {
        return View.from(target.add(outward(around, above).scale(distance)), target);
    }

    private static Vec3 outward(double around, double above) {
        double turn = around * Mth.DEG_TO_RAD;
        double lift = above * Mth.DEG_TO_RAD;
        return new Vec3(-Math.sin(turn) * Math.cos(lift), Math.sin(lift), Math.cos(turn) * Math.cos(lift));
    }

    /** 平视，把这些点都收进画面的最近机位，不近于 {@link #NEAR}，不远于 {@code farthest}。 */
    private static View fit(List<Vec3> points, double around, double farthest) {
        var out = outward(around, 0);
        var across = new Vec3(out.z, 0, -out.x);
        double left = points.stream().mapToDouble(across::dot).min().orElseThrow();
        double right = points.stream().mapToDouble(across::dot).max().orElseThrow();
        double low = points.stream().mapToDouble(Vec3::y).min().orElseThrow();
        double high = points.stream().mapToDouble(Vec3::y).max().orElseThrow();
        var target = across.scale((left + right) / 2).add(0, (low + high) / 2, 0);
        double distance = NEAR;
        for (var point : points) {
            var offset = point.subtract(target);
            double reach = Math.max(Math.abs(offset.dot(across)) / (WIDE * FILL), Math.abs(offset.y) / (TALL * FILL));
            distance = Math.max(distance, reach + offset.dot(out));
        }
        return View.from(target.add(out.scale(Math.min(distance, farthest))), target);
    }

    private static List<Vec3> corners(AABB box) {
        var corners = new ArrayList<Vec3>();
        for (double x : new double[] {box.minX, box.maxX}) {
            for (double y : new double[] {box.minY, box.maxY}) {
                for (double z : new double[] {box.minZ, box.maxZ}) {
                    corners.add(new Vec3(x, y, z));
                }
            }
        }
        return corners;
    }

    // ---- 截帧 ----

    /** 重画一帧，量出右手兵器现在的位置。 */
    private List<Vec3> measure() {
        var points = context.computeOnClient(client -> {
            HeldItemProbe.clear();
            ClientFrames.draw(client, WIDTH, HEIGHT);
            return HeldItemProbe.rightHand();
        });
        if (points.isEmpty()) {
            throw new AssertionError("右手的兵器没有画出来");
        }
        return points;
    }

    private void press() {
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
    }

    private void capture(float partial) {
        var file = folder.resolve("%05d.png".formatted(frame++));
        context.runOnClient(client -> ClientFrames.capture(client, file, WIDTH, HEIGHT, partial));
    }

    private void mark(String name, int from) {
        shots.add(name + " " + from + " " + frame);
    }
}
