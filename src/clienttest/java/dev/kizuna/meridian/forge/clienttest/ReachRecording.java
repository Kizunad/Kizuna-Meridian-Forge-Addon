package dev.kizuna.meridian.forge.clienttest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * 空手、匕首、剑、棍、枪依次打同一个不动的靶子：每件站到刚好够得着的地方真点一下左键，再退半格点一下。
 * 头一下必须打着，退开以后必须打空。俯视、侧面各拍一遍，地上一格一道线。段名 reach。
 */
public final class ReachRecording implements FabricClientGameTest {
    static final String TAKE = "reach";
    private static final Path FOLDER = Path.of("../arms-frames/reach");
    private static final List<String> WEAPONS = List.of("", "dingda_dagger", "dingda_sword", "dingda_staff", "dingda_spear");
    private static final int WIDTH = 1280;
    private static final int HEIGHT = 720;
    private static final int FOV = 45;
    private static final int FLOOR = 99;
    private static final int STAND = 100;
    private static final int SECOND = 20;
    private static final int SETTLE = 40;
    /** 靶子站在原点，朝着人的那一面在这么远。 */
    private static final double FACE = 0.3;
    /** 站得比最远处近一点点，免得卡在边上。 */
    private static final double INSIDE = 0.1;
    private static final double STEP_BACK = 0.5;
    private static final double MIDDLE = -2.2;
    /** 从头顶正往下看，靶子在画面右边。 */
    private static final DivineRecording.View TOP =
            new DivineRecording.View(new Vec3(0, STAND + 9, MIDDLE), -90, 90);
    private static final DivineRecording.View SIDE =
            DivineRecording.View.from(new Vec3(-7.5, STAND + 1.6, MIDDLE), new Vec3(0, STAND + 1, MIDDLE));

    private ClientGameTestContext context;
    private TestServerContext host;
    private int frame;
    private final List<String> shots = new ArrayList<>();
    /** 该打着没打着、该打空没打空的，全拍完再一起报。 */
    private final List<String> wrong = new ArrayList<>();

    static boolean wanted(String takes) {
        return takes.isEmpty() || List.of(takes.split(",")).contains(TAKE);
    }

    @Override
    public void runTest(ClientGameTestContext test) {
        if (!wanted(System.getProperty("meridian.forge.take", ""))) {
            return;
        }
        context = test;
        try (var world = test.worldBuilder().create()) {
            host = world.getServer();
            Files.createDirectories(FOLDER);
            try (var old = Files.newDirectoryStream(FOLDER, "*.png")) {
                for (var file : old) {
                    Files.delete(file);
                }
            }
            for (String command : List.of("time set noon", "weather clear", "gamerule advance_time false",
                    "gamerule spawn_mobs false", "gamerule mob_drops false", "gamemode survival @a",
                    "effect give @a saturation infinite 255 true",
                    "fill -12 " + FLOOR + " -12 12 " + FLOOR + " 12 minecraft:spruce_planks",
                    "fill -12 " + STAND + " -12 12 " + (STAND + 12) + " 12 minecraft:air")) {
                host.runCommand(command);
            }
            // 地上一格深一格浅，数得出隔了几格。
            for (int row = -8; row < 0; row += 2) {
                host.runCommand("fill -12 " + FLOOR + " " + row + " 12 " + FLOOR + " " + row + " minecraft:birch_planks");
            }
            world.getConnection().waitForChunksRender();
            test.runOnClient(client -> {
                client.options.fov().set(FOV);
                client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                if (!client.gui.hud.isHidden()) {
                    client.gui.hud.toggle();
                }
            });
            for (var view : List.of(TOP, SIDE)) {
                DivineRecording.show(view);
                for (String weapon : WEAPONS) {
                    film(view == TOP ? "top" : "side", weapon);
                }
            }
            Files.write(FOLDER.resolve("shots.txt"), shots);
            if (!wrong.isEmpty()) {
                throw new AssertionError(String.join("；", wrong));
            }
            Files.writeString(Path.of("../forge-client-results.txt"), "success=true\n");
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        } finally {
            DivineRecording.show(null);
        }
    }

    private void film(String view, String weapon) {
        double reach = host.computeOnServer(server -> {
            var stack = weapon.isEmpty() ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM
                    .getOptional(Identifier.fromNamespaceAndPath("meridian_forge", weapon)).orElseThrow());
            var player = player(server);
            player.getInventory().clearContent();
            player.getInventory().setSelectedSlot(0);
            player.getInventory().setItem(0, stack);
            return (double) player.getAttackRangeWith(stack).effectiveMaxRange(player);
        });
        int from = frame;
        click(weapon, reach - INSIDE, true);
        int apart = frame;
        click(weapon, reach + STEP_BACK, false);
        shots.add(String.format(Locale.ROOT, "%s,%s,%.2f,%d,%d,%d", view, weapon.isEmpty() ? "bare" : weapon, reach, from, apart, frame));
    }

    /** 站到离靶子这么远的地方，蓄满力点一下左键，看靶子挨没挨打。 */
    private void click(String weapon, double distance, boolean lands) {
        // 整数坐标会被挪到格子正中，一律写小数。每下换一个新靶子，挨打的账从头记。
        host.runCommand(String.format(Locale.ROOT, "tp @a 0.0 %d %.3f 0 0", STAND, -FACE - distance));
        host.runOnServer(server -> posts(server).forEach(Mob::discard));
        host.runCommand("summon husk 0.0 " + STAND + " 0.0 {NoAI:1b,Rotation:[180f,0f],PersistenceRequired:1b}");
        context.getInput().lookAt(0, 0);
        context.waitTicks(SETTLE);
        roll(SECOND / 2);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        roll(SECOND + SECOND / 2);
        // 人形的血条归身体宿主管，空手一拳看不出掉血，所以看它记下的「谁打的」。当场倒下、拍完已经没了的也算打着。
        boolean hit = host.computeOnServer(server -> posts(server).stream().noneMatch(post -> post.getLastHurtByMob() == null));
        if (hit != lands) {
            wrong.add(String.format(Locale.ROOT, "%s 站在 %.2f 格外%s", weapon.isEmpty() ? "空手" : weapon, distance,
                    lands ? "没打着" : "还打得着"));
        }
    }

    private void roll(int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            var file = FOLDER.resolve("%05d.png".formatted(frame++));
            context.runOnClient(client -> ClientFrames.capture(client, file, WIDTH, HEIGHT));
            context.waitTick();
        }
    }

    private static List<Husk> posts(MinecraftServer server) {
        return player(server).level().getEntitiesOfClass(Husk.class,
                new AABB(-2, STAND - 1, -2, 2, STAND + 3, 2));
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }
}
