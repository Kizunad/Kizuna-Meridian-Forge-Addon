package dev.kizuna.meridian.forge.clienttest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/**
 * 兵器进了游戏以后的实拍：拿着站、走、挥，弓拉开射到墙上，藤牌举起来挨打，最后看背包图标和掉在地上的样子。
 * 每段的帧存在运行目录旁的 arms-frames/段名/ 下，二十帧一秒，回来再合成 mp4。
 */
public final class ArmsRecording implements FabricClientGameTest {
    private static final Path FRAMES = Path.of("../arms-frames");
    private static final String TAKE = System.getProperty("meridian.forge.take", "");
    /** 掉在地上看的几件，从左到右摆开。 */
    private static final List<String> DROPPED = List.of("falling_star", "baleful_star", "tide_bone", "living_bough",
            "rattan_shield", "flowing_ember_yi", "frost_letter", "waking_thunder", "spring_mirror", "prairie_fire",
            "cloud_prop", "cold_halberd", "heat_halberd", "spine_whip", "swaying_light");
    /** 地上一排摆几件，看完换下一排。 */
    private static final int ROW = 5;
    /** 背包能摆下的格数；多出来的翻下一页。 */
    private static final int PAGE = 36;
    private static final int WIDTH = 960;
    private static final int HEIGHT = 540;
    private static final int FLOOR = 99;
    private static final int STAND = 100;
    private static final int FOV = 55;
    private static final int SETTLE = 40;
    private static final int SECOND = 20;
    /** 面朝南站，墙和靶子都在南边。 */
    private static final float SOUTH = 0;
    private static final int WALL = 8;
    private static final int SWINGS = 2;
    /** 头偏这么多、身子不跟着转，镜头就到了拿兵器那只手的斜前或斜后，看得见整件。 */
    private static final float ASIDE = 45;
    /** 第一人称低头看手里的兵器。 */
    private static final float DOWN = 25;
    private static final int SHOTS = 2;
    private static final int ARROWS = 16;
    /** 弓拉满要一秒，多举半秒看清楚。 */
    private static final int DRAW = SECOND + SECOND / 2;

    private ClientGameTestContext context;
    private TestServerContext host;
    private Path folder;
    private int frame;
    /** 界面按窗口原来的大小排版，截别的尺寸会被裁掉，拍界面时照窗口大小截。 */
    private boolean windowSize;

    @Override
    public void runTest(ClientGameTestContext test) {
        if (DivineRecording.only(TAKE)) {
            return;
        }
        context = test;
        try (var world = test.worldBuilder().create()) {
            host = world.getServer();
            for (String command : List.of("time set noon", "weather clear", "gamerule advance_time false",
                    "gamerule spawn_mobs false", "gamerule mob_drops false", "gamemode survival @a", "effect give @a resistance infinite 255 true",
                    "effect give @a saturation infinite 255 true",
                    "fill -12 " + FLOOR + " -12 12 " + FLOOR + " 12 minecraft:spruce_planks",
                    "fill -12 " + STAND + " -12 12 " + (STAND + 8) + " 12 minecraft:air",
                    "fill -3 " + STAND + " " + WALL + " 3 " + (STAND + 3) + " " + WALL + " minecraft:oak_planks")) {
                host.runCommand(command);
            }
            world.getConnection().waitForChunksRender();
            test.runOnClient(client -> {
                client.options.fov().set(FOV);
                if (!client.gui.hud.isHidden()) {
                    client.gui.hud.toggle();
                }
            });
            take("sword", "dingda_sword", this::sword);
            for (String blade : List.of("falling_star", "baleful_star", "tide_bone", "flowing_ember_yi", "frost_letter",
                    "waking_thunder", "spring_mirror")) {
                take(blade, blade, this::sword);
            }
            take("living_bough", "living_bough", this::bow);
            for (String good : List.of("dingda_spear", "menpai_staff", "menpai_brush", "prairie_fire", "cloud_prop",
                    "heat_halberd", "spine_whip", "swaying_light")) {
                take(good, good, this::hold);
            }
            take("cold_halberd", "cold_halberd", this::pair);
            take("shield", "rattan_shield", this::shield);
            take("icons", "falling_star", this::icons);
            Files.writeString(Path.of("../forge-client-results.txt"), "success=true\n");
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    private void take(String name, String item, Consumer<String> script) throws IOException {
        if (!TAKE.isEmpty() && !List.of(TAKE.split(",")).contains(name)) {
            return;
        }
        folder = FRAMES.resolve(name);
        Files.createDirectories(folder);
        // 上一趟留下的帧先清掉，不然比这趟长的那截会混进片子里。
        try (var old = Files.newDirectoryStream(folder, "*.png")) {
            for (var file : old) {
                Files.delete(file);
            }
        }
        frame = 0;
        windowSize = name.equals("icons");
        host.runCommand("kill @e[type=!player]");
        host.runCommand("tp @a 0 " + STAND + " 0 " + SOUTH + " 0");
        host.runOnServer(server -> {
            var player = player(server);
            player.getInventory().clearContent();
            player.getInventory().setSelectedSlot(0);
            var id = Identifier.fromNamespaceAndPath("meridian_forge", item);
            var stack = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
            if (stack.isEmpty()) {
                throw new AssertionError("游戏里没有这件兵器：" + id);
            }
            player.getInventory().setItem(0, stack);
        });
        script.accept(item);
        view(CameraType.FIRST_PERSON);
    }

    // ---- 剧本 ----

    private void sword(String item) {
        around();
        walk();
        // 前头不放靶子：正面看挥兵器，靶子会把人挡住。
        view(CameraType.THIRD_PERSON_FRONT);
        swing(SWINGS);
        inHand();
    }

    private void swing(int times) {
        for (int swing = 0; swing < times; swing++) {
            context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            roll(SECOND + SECOND / 2);
        }
    }

    /** 第一人称：平视挥一下，低头再挥一下。 */
    private void inHand() {
        view(CameraType.FIRST_PERSON);
        for (float pitch : new float[] {0, DOWN}) {
            context.getInput().lookAt(SOUTH, pitch);
            swing(1);
        }
        context.getInput().lookAt(SOUTH, 0);
    }

    /** 样子和握法为主：站着看一圈，正面挥一下，再看第一人称。 */
    private void hold(String item) {
        around();
        view(CameraType.THIRD_PERSON_FRONT);
        swing(1);
        inHand();
    }

    /** 寒暑是一对：寒在右手，暑在左手。 */
    private void pair(String item) {
        host.runOnServer(server -> player(server).setItemInHand(InteractionHand.OFF_HAND, new ItemStack(
                BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("meridian_forge", "heat_halberd")))));
        hold(item);
    }

    /** 正面看拉弓，第一人称再射一箭，箭钉在木墙上。 */
    private void bow(String item) {
        host.runOnServer(server -> player(server).getInventory().setItem(1, new ItemStack(
                BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("arrow")), ARROWS)));
        around();
        for (int shot = 0; shot < SHOTS; shot++) {
            view(shot == 0 ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
            context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
            roll(DRAW);
            context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
            roll(SECOND);
        }
    }

    private void shield(String item) {
        around();
        host.runCommand("summon husk 0 " + STAND + " 5 {Rotation:[180f,0f]}");
        view(CameraType.THIRD_PERSON_FRONT);
        context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        roll(SECOND * 5);
        view(CameraType.FIRST_PERSON);
        roll(SECOND * 3);
        context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        roll(SECOND);
        // 换到左手再举一次，正面、背面各看两秒。
        host.runCommand("kill @e[type=husk]");
        host.runOnServer(server -> {
            var inventory = player(server).getInventory();
            player(server).setItemInHand(InteractionHand.OFF_HAND, inventory.getItem(0).copy());
            inventory.setItem(0, ItemStack.EMPTY);
        });
        view(CameraType.THIRD_PERSON_FRONT);
        roll(SECOND);
        context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        roll(SECOND * 2);
        view(CameraType.THIRD_PERSON_BACK);
        roll(SECOND * 2);
        context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        roll(SECOND / 2);
    }

    /** 掉在地上的样子，再把这个仓的东西一页一页摆进背包看图标。 */
    private void icons(String item) {
        view(CameraType.FIRST_PERSON);
        context.getInput().lookAt(SOUTH, DOWN);
        for (int from = 0; from < DROPPED.size(); from += ROW) {
            var row = DROPPED.subList(from, Math.min(from + ROW, DROPPED.size()));
            host.runCommand("kill @e[type=item]");
            host.runOnServer(server -> {
                var level = player(server).level();
                for (int at = 0; at < row.size(); at++) {
                    var stack = new ItemStack(BuiltInRegistries.ITEM.getValue(
                            Identifier.fromNamespaceAndPath("meridian_forge", row.get(at))));
                    var entity = new ItemEntity(level, at - ROW / 2 + 0.5, STAND + 0.2, 3, stack, 0, 0, 0);
                    entity.setNeverPickUp();
                    level.addFreshEntity(entity);
                }
            });
            context.waitTicks(SECOND);
            roll(SECOND * 2);
        }
        var ids = BuiltInRegistries.ITEM.keySet().stream()
                .filter(id -> id.getNamespace().equals("meridian_forge")).sorted().toList();
        for (int from = 0; from < ids.size(); from += PAGE) {
            var page = ids.subList(from, Math.min(from + PAGE, ids.size()));
            host.runOnServer(server -> {
                var inventory = player(server).getInventory();
                inventory.clearContent();
                for (int at = 0; at < page.size(); at++) {
                    inventory.setItem(at, new ItemStack(BuiltInRegistries.ITEM.getValue(page.get(at))));
                }
            });
            // 原版的背包界面：看图标。
            context.runOnClient(client -> client.gui.setScreen(new InventoryScreen(client.player)));
            context.waitTicks(SECOND / 2);
            roll(SECOND * 2);
            context.runOnClient(client -> client.gui.setScreen(null));
        }
    }

    /** 站着看：正面一秒，右前方两秒，右后方一秒。 */
    private void around() {
        view(CameraType.THIRD_PERSON_FRONT);
        context.getInput().lookAt(SOUTH, 0);
        context.waitTicks(SETTLE);
        roll(SECOND);
        context.getInput().lookAt(SOUTH + ASIDE, 0);
        roll(SECOND * 2);
        view(CameraType.THIRD_PERSON_BACK);
        context.getInput().lookAt(SOUTH - ASIDE, 0);
        roll(SECOND);
        context.getInput().lookAt(SOUTH, 0);
        context.waitTicks(SECOND / 2);
    }

    private void walk() {
        view(CameraType.THIRD_PERSON_FRONT);
        host.runCommand("tp @a 0 " + STAND + " -6 " + SOUTH + " 0");
        context.waitTicks(SECOND / 2);
        context.getInput().holdKey(GLFW.GLFW_KEY_W);
        roll(SECOND * 2);
        context.getInput().releaseKey(GLFW.GLFW_KEY_W);
        host.runCommand("tp @a 0 " + STAND + " 0 " + SOUTH + " 0");
        context.waitTicks(SECOND / 2);
    }

    private void view(CameraType type) {
        context.runOnClient(client -> client.options.setCameraType(type));
        context.waitTick();
    }

    private void roll(int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            var file = folder.resolve("%05d.png".formatted(frame++));
            context.runOnClient(client -> {
                var window = client.getWindow();
                // 合片要偶数边长。
                ClientFrames.capture(client, file, windowSize ? window.getWidth() / 2 * 2 : WIDTH,
                        windowSize ? window.getHeight() / 2 * 2 : HEIGHT);
            });
            context.waitTick();
        }
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }
}
