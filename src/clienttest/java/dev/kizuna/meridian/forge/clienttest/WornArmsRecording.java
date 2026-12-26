package dev.kizuna.meridian.forge.clienttest;

import dev.kizuna.backpack3d.item.WearableItems;
import dev.kizuna.backpack3d.protocol.pb.VolumeProtocol.SavedInventory;
import dev.kizuna.backpack3d.server.NpcWorn;
import dev.kizuna.backpack3d.server.PlayerStorage;
import dev.kizuna.playeranimation.client.PlayerAnimations;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.resources.Identifier;

/**
 * 八件穿戴兵器穿在身上的实拍：站着看一圈，再放握拳、爪、张手三段剪辑（靴子放一段蹬腿），看它们跟不跟手指和脚尖。
 * 只在 -ParmsTake 没写或写了 worn 时拍；帧存在 arms-frames/worn_物品名/ 下，二十帧一秒。
 */
public final class WornArmsRecording implements FabricClientGameTest {
    private static final String TAKE = System.getProperty("meridian.forge.take", "");
    private static final Path FRAMES = Path.of("../arms-frames");
    private static final List<String> HANDS = List.of("iron_knuckles", "damask_gauntlets", "copper_fingers",
            "steel_fingers", "iron_claws", "tiger_claws");
    private static final List<String> BOOTS = List.of("iron_toe_boots", "damask_greaves");
    /** 镜头离人四格、对着眼睛：收窄视角才看得清手指。 */
    private static final int CLOSE = 32;
    /** 放宽到连脚一起拍进去：靴子，和身子压低、手落到腰下的剪辑用。 */
    private static final int WHOLE = 50;
    private static final List<Clip> HAND_CLIPS = List.of(new Clip("villager_crushing_fist", 60, CLOSE),
            new Clip("quanjiao_zhua", 20, CLOSE), new Clip("sand_palm_strike", 46, WHOLE));
    private static final List<Clip> BOOT_CLIPS = List.of(new Clip("peddler_push_kick", 100, WHOLE));
    private static final int WIDTH = 960;
    private static final int HEIGHT = 540;
    private static final int FLOOR = 99;
    private static final int STAND = 100;
    private static final int SETTLE = 40;
    private static final int STILL = 20;
    private static final int GAP = 10;
    /** 头偏这么多、身子不跟着转，镜头就到了斜前方。 */
    private static final float[] SIDES = {0, 45};

    private ClientGameTestContext context;
    private TestServerContext host;
    private Path folder;
    private int frame;

    private record Clip(String name, int ticks, int fov) { }

    @Override
    public void runTest(ClientGameTestContext test) {
        if (!TAKE.isEmpty() && !List.of(TAKE.split(",")).contains("worn")) {
            return;
        }
        context = test;
        try (var world = test.worldBuilder().create()) {
            host = world.getServer();
            for (String command : List.of("time set noon", "weather clear", "gamerule advance_time false",
                    "gamerule spawn_mobs false", "gamemode survival @a", "effect give @a saturation infinite 255 true",
                    "fill -8 " + FLOOR + " -8 8 " + FLOOR + " 8 minecraft:spruce_planks",
                    "fill -8 " + STAND + " -8 8 " + (STAND + 6) + " 8 minecraft:air", "tp @a 0 " + STAND + " 0 0 0")) {
                host.runCommand(command);
            }
            world.getConnection().waitForChunksRender();
            test.runOnClient(client -> {
                if (!client.gui.hud.isHidden()) {
                    client.gui.hud.toggle();
                }
            });
            for (String item : HANDS) {
                film(item, HAND_CLIPS, CLOSE);
            }
            for (String item : BOOTS) {
                film(item, BOOT_CLIPS, WHOLE);
            }
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    private void film(String item, List<Clip> clips, int stillFov) throws IOException {
        folder = FRAMES.resolve("worn_" + item);
        Files.createDirectories(folder);
        // 上一趟留下的帧先清掉，不然比这趟长的那截会混进片子里。
        try (var old = Files.newDirectoryStream(folder, "*.png")) {
            for (var file : old) {
                Files.delete(file);
            }
        }
        frame = 0;
        host.runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            player.getInventory().clearContent();
            var stack = WearableItems.create(Identifier.fromNamespaceAndPath("meridian_forge", item));
            ((PlayerStorage) player).bs3d$setInventory(NpcWorn.wear(player, SavedInventory.getDefaultInstance(), stack,
                    null /* placement */));
        });
        context.runOnClient(client -> {
            // 进服时别的附属会自己弹界面，挡住镜头。
            client.gui.setScreen(null);
            client.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        });
        zoom(stillFov);
        context.getInput().lookAt(0, 0);
        context.waitTicks(SETTLE);
        for (float side : SIDES) {
            context.getInput().lookAt(side, 0);
            roll(STILL);
        }
        for (Clip clip : clips) {
            zoom(clip.fov());
            for (float side : SIDES) {
                context.getInput().lookAt(side, 0);
                context.waitTicks(GAP);
                context.runOnClient(client -> PlayerAnimations.play(client.player.getUUID(), clip.name()));
                roll(clip.ticks());
                context.runOnClient(client -> PlayerAnimations.stopAll(client.player.getUUID()));
            }
        }
    }

    private void zoom(int fov) {
        context.runOnClient(client -> client.options.fov().set(fov));
    }

    private void roll(int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            var file = folder.resolve("%05d.png".formatted(frame++));
            context.runOnClient(client -> ClientFrames.capture(client, file, WIDTH, HEIGHT));
            context.waitTick();
        }
    }
}
