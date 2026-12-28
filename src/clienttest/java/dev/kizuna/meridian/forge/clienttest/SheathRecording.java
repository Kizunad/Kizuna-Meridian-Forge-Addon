package dev.kizuna.meridian.forge.clienttest;

import dev.kizuna.backpack3d.item.AccessoryItems;
import dev.kizuna.backpack3d.protocol.StackCodec;
import dev.kizuna.backpack3d.protocol.Volumes;
import dev.kizuna.backpack3d.protocol.pb.VolumeProtocol.QuickSlotRef;
import dev.kizuna.backpack3d.protocol.pb.VolumeProtocol.WornAccessory;
import dev.kizuna.backpack3d.server.AccessoryDraws;
import dev.kizuna.backpack3d.server.HeldRedirect;
import dev.kizuna.backpack3d.server.PlayerStorage;
import dev.kizuna.backpack3d.service.TransferService;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 十只鞘连着自己那把兵器的实拍：挂着站一会儿，取出来，拿稳，再收回去，前后两个机位各一遍。取和收都走正式入口。
 * 只在 -ParmsTake 写了 sheath（全部）或某只鞘的物品名时拍；帧存在 arms-frames/sheath_物品名-机位/ 下，二十帧一秒。
 */
public final class SheathRecording implements FabricClientGameTest {
    private static final String TAKE = System.getProperty("meridian.forge.take", "");
    private static final Path FRAMES = Path.of("../arms-frames");
    private static final int WIDTH = 1280;
    private static final int HEIGHT = 720;
    private static final int FLOOR = 99;
    private static final int STAND = 100;
    private static final int SETTLE = 20;
    /** 取之前先看清鞘挂在哪、柄朝哪边。 */
    private static final int HANGING = 16;
    /** 取剑最长 35 刻，收剑整段 40 刻上下，都多留一点看拿稳和收势。 */
    private static final int DRAW = 50;
    private static final int STOW = 52;
    private static final float PITCH = 8;
    private static final int FOV = 42;
    /** 长戟背在背上高过头顶、低过膝盖，要放宽。 */
    private static final int LONG_FOV = 58;

    /** 镜头从哪一侧看，人朝南不动：正数偏人的左边，负数偏右边，零是正后，一百八是正面。 */
    private enum Hang {
        BACK(150, -45), LEFT_HIP(130, 60), WAIST(-130, -35);

        private final float front;
        private final float rear;

        Hang(float front, float rear) {
            this.front = front;
            this.rear = rear;
        }
    }

    private record Shot(String sheath, String blade, Hang hang, int fov) { }

    private static final List<Shot> SHOTS = List.of(
            new Shot("dingda_scabbard", "dingda_sword", Hang.LEFT_HIP, FOV),
            new Shot("falling_star_sheath", "falling_star", Hang.BACK, FOV),
            new Shot("baleful_star_sheath", "baleful_star", Hang.BACK, FOV),
            new Shot("tide_bone_sheath", "tide_bone", Hang.LEFT_HIP, FOV),
            new Shot("flowing_ember_yi_sheath", "flowing_ember_yi", Hang.LEFT_HIP, FOV),
            new Shot("frost_letter_sheath", "frost_letter", Hang.LEFT_HIP, FOV),
            new Shot("waking_thunder_sheath", "waking_thunder", Hang.BACK, FOV),
            new Shot("spring_mirror_sheath", "spring_mirror", Hang.WAIST, FOV),
            new Shot("cold_halberd_sheath", "cold_halberd", Hang.BACK, LONG_FOV),
            new Shot("heat_halberd_sheath", "heat_halberd", Hang.BACK, LONG_FOV));

    private ClientGameTestContext context;
    private TestServerContext host;

    @Override
    public void runTest(ClientGameTestContext test) {
        var takes = List.of(TAKE.split(","));
        var wanted = SHOTS.stream().filter(shot -> takes.contains("sheath") || takes.contains(shot.sheath())).toList();
        if (wanted.isEmpty()) {
            return;
        }
        context = test;
        try (var world = test.worldBuilder().create()) {
            host = world.getServer();
            for (String command : List.of("time set noon", "weather clear", "gamerule advance_time false",
                    "gamerule spawn_mobs false", "gamemode survival @a", "effect give @a saturation infinite 255 true",
                    "fill -12 " + FLOOR + " -12 12 " + FLOOR + " 12 minecraft:spruce_planks",
                    "fill -12 " + STAND + " -12 12 " + (STAND + 8) + " 12 minecraft:air", "tp @a 0 " + STAND + " 0 0 0")) {
                host.runCommand(command);
            }
            world.getConnection().waitForChunksRender();
            test.runOnClient(client -> {
                client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                if (!client.gui.hud.isHidden()) {
                    client.gui.hud.toggle();
                }
            });
            for (Shot shot : wanted) {
                film(shot, "front", shot.hang().front);
                film(shot, "rear", shot.hang().rear);
            }
            // 存图是异步的，关世界前等最后几张写完。
            context.waitTicks(SETTLE);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    private void film(Shot shot, String view, float camera) throws IOException {
        String name = "sheath_" + shot.sheath() + "-" + view;
        Path folder = FRAMES.resolve(name);
        Files.createDirectories(folder);
        // 上一趟留下的帧先清掉，不然比这趟长的那截会混进片子里。
        try (var old = Files.newDirectoryStream(folder, "*.png")) {
            for (var file : old) {
                Files.delete(file);
            }
        }
        host.runOnServer(server -> wear(player(server), shot));
        context.runOnClient(client -> {
            // 进服时别的附属会自己弹界面，挡住镜头。
            client.gui.setScreen(null);
            client.options.fov().set(shot.fov());
        });
        context.waitTicks(SETTLE);
        int stowAt = HANGING + DRAW;
        for (int index = 0; index < stowAt + STOW; index++) {
            if (index == HANGING) {
                host.runOnServer(server -> HeldRedirect.switchBar(player(server), true, QuickSlotRef.newBuilder()
                        .setAccessory(((PlayerStorage) player(server)).bs3d$getInventory().getWornAccessories(0).getId())
                        .setSlot(0).build()));
            }
            if (index == stowAt) {
                if (!host.computeOnServer(server -> player(server).getMainHandItem().is(blade(shot).getItem()))) {
                    throw new AssertionError(name + "：取完兵器没到手");
                }
                host.runOnServer(server -> AccessoryDraws.stow(player(server)));
            }
            frame(folder.resolve("%05d.png".formatted(index)), camera);
        }
        if (host.computeOnServer(server -> HeldRedirect.active(player(server)) || !player(server).getMainHandItem().isEmpty())) {
            throw new AssertionError(name + "：收完手里还拿着东西");
        }
    }

    /** 过一刻，镜头转过去截一张再转回来：人一直朝南，躯干不跟着镜头走。 */
    private void frame(Path file, float camera) {
        context.waitTick();
        context.runOnClient(client -> {
            look(client, camera, PITCH);
            ClientFrames.capture(client, file, WIDTH, HEIGHT);
            look(client, 0, 0);
        });
    }

    private static void look(Minecraft client, float yaw, float pitch) {
        var player = client.player;
        player.setYRot(yaw);
        player.yRotO = yaw;
        player.setXRot(pitch);
        player.xRotO = pitch;
        player.setYHeadRot(0);
        player.yHeadRotO = 0;
        player.setYBodyRot(0);
        player.yBodyRotO = 0;
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private static ItemStack blade(Shot shot) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("meridian_forge", shot.blade()))
                .orElseThrow());
    }

    /** 穿戴是前置状态，直接写存档，每次整套换掉。 */
    private static void wear(ServerPlayer player, Shot shot) {
        ItemStack sheath = AccessoryItems.create(Identifier.fromNamespaceAndPath("meridian_forge", shot.sheath()));
        AccessoryItems.setContents(sheath, List.of(blade(shot)), player.registryAccess());
        var storage = (PlayerStorage) player;
        var data = storage.bs3d$getInventory();
        storage.bs3d$setInventory(data.toBuilder().setFormatVersion(TransferService.SAVE_VERSION)
                .setRevision(data.getRevision() + 1).clearWornAccessories().clearBar()
                .addWornAccessories(WornAccessory.newBuilder().setId(AccessoryItems.identity(sheath))
                        .setStackNbt(StackCodec.encode(sheath, player.registryAccess()))
                        .setLayer(AccessoryItems.type(sheath).layer()).setBaseSize(Volumes.UNIT))
                .build());
    }
}
