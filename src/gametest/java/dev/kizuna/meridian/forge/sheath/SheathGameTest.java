package dev.kizuna.meridian.forge.sheath;

import com.mojang.authlib.GameProfile;
import dev.kizuna.backpack3d.api.AccessoryAppearance;
import dev.kizuna.backpack3d.item.AccessoryItems;
import dev.kizuna.backpack3d.protocol.StackCodec;
import dev.kizuna.backpack3d.protocol.Volumes;
import dev.kizuna.backpack3d.protocol.pb.VolumeProtocol.QuickSlotRef;
import dev.kizuna.backpack3d.protocol.pb.VolumeProtocol.WornAccessory;
import dev.kizuna.backpack3d.server.AccessoryDraws;
import dev.kizuna.backpack3d.server.HeldRedirect;
import dev.kizuna.backpack3d.server.PlayerStorage;
import dev.kizuna.backpack3d.service.TransferService;
import dev.kizuna.meridian.forge.ForgeMod;
import dev.kizuna.meridian.technique.fabric.testing.RecordingConnection;
import dev.kizuna.meridian.technique.fabric.testing.TestPlayers;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** 十只鞘真挂到身上：自己那把收得进、画自己的柄；取的时候先播动作再到手，收的时候剑到鞘口才离手。 */
public final class SheathGameTest {
    private static final int SHEATHS = 10;
    private static final int NAME_LENGTH = 8;
    /** 进服后身体接好要几刻。 */
    private static final int READY = 10;
    /** 取剑整段最长 35 刻，身体再差也只放慢到 1.5 倍。 */
    private static final int DRAWN = READY + 60;
    /** 收剑到鞘口最早 18 刻；快的身体也不会在这之前收完。 */
    private static final int STOWING = DRAWN + 5;
    private static final int STOWED = DRAWN + 60;

    private record Wearer(SheathSpec spec, ItemStack blade, ServerPlayer player, RecordingConnection connection,
            String accessory) {
        private boolean holding() {
            return player.getMainHandItem().is(blade.getItem());
        }
    }

    private static ItemStack blade(SheathSpec spec) {
        var id = Identifier.parse(spec.hilts().keySet().stream().sorted().findFirst().orElseThrow());
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(id).orElseThrow());
    }

    private static Identifier type(SheathSpec spec) {
        return Identifier.fromNamespaceAndPath(ForgeMod.MOD_ID, spec.id());
    }

    @GameTest
    public void everySheathTakesItsBladeAndShowsTheRightHilt(GameTestHelper test) {
        var sheaths = SheathTable.read();
        test.assertTrue(sheaths.size() == SHEATHS, "该有 " + SHEATHS + " 只鞘，实际 " + sheaths.size());
        for (SheathSpec spec : sheaths) {
            var tag = TagKey.create(Registries.ITEM, Identifier.parse(spec.blades()));
            for (var hilt : spec.hilts().entrySet()) {
                var stack = new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(hilt.getKey())).orElseThrow());
                test.assertTrue(stack.is(tag), spec.id() + " 收不进 " + hilt.getKey());
                var drawn = AccessoryAppearance.segments(type(spec), List.of(stack));
                test.assertTrue(drawn.equals(List.of(SheathSpec.SHEATH, hilt.getValue())),
                        spec.id() + " 插着 " + hilt.getKey() + " 画的是 " + drawn);
            }
            var empty = AccessoryAppearance.segments(type(spec), List.of(ItemStack.EMPTY));
            test.assertTrue(empty.equals(List.of(SheathSpec.SHEATH)), spec.id() + " 空着画的是 " + empty);
        }
        test.succeed();
    }

    @GameTest(maxTicks = STOWED + 20)
    public void everyBladeIsDrawnAndReturnedWithItsOwnMotion(GameTestHelper test) {
        var wearers = new ArrayList<Wearer>();
        for (SheathSpec spec : SheathTable.read()) {
            wearers.add(wear(test, spec));
        }
        test.runAfterDelay(READY, () -> {
            for (Wearer wearer : wearers) {
                HeldRedirect.switchBar(wearer.player(), true, QuickSlotRef.newBuilder()
                        .setAccessory(wearer.accessory()).setSlot(0).build());
                // 剪辑缺了或名字写错，快捷栏会让它立刻到手。
                test.assertTrue(wearer.player().getMainHandItem().isEmpty(), wearer.spec().id() + " 没播取剑动作，剑立刻到手了");
            }
        });
        test.runAfterDelay(DRAWN, () -> {
            for (Wearer wearer : wearers) {
                test.assertTrue(wearer.holding(), wearer.spec().id() + " 取完剑没到手");
                AccessoryDraws.stow(wearer.player());
                test.assertTrue(wearer.holding(), wearer.spec().id() + " 没播收剑动作，剑立刻没了");
            }
        });
        test.runAfterDelay(STOWING, () -> {
            for (Wearer wearer : wearers) {
                test.assertTrue(wearer.holding(), wearer.spec().id() + " 剑还没到鞘口手就空了");
            }
        });
        test.runAfterDelay(STOWED, () -> {
            for (Wearer wearer : wearers) {
                var player = wearer.player();
                test.assertTrue(!HeldRedirect.active(player) && player.getMainHandItem().isEmpty(),
                        wearer.spec().id() + " 收完手里还有 " + player.getMainHandItem());
                test.assertTrue(contents(player).getFirst().is(wearer.blade().getItem()), wearer.spec().id() + " 收完剑不在鞘里");
                wearer.connection().disconnectFromClient();
            }
            test.succeed();
        });
    }

    private static List<ItemStack> contents(ServerPlayer player) {
        var worn = ((PlayerStorage) player).bs3d$getInventory().getWornAccessories(0);
        return AccessoryItems.contents(StackCodec.decode(worn.getStackNbt(), player.registryAccess()), player.registryAccess());
    }

    private static Wearer wear(GameTestHelper test, SheathSpec spec) {
        var level = test.getLevel();
        var id = UUID.randomUUID();
        var player = new ServerPlayer(level.getServer(), level,
                new GameProfile(id, "sheath_" + id.toString().substring(0, NAME_LENGTH)), ClientInformation.createDefault());
        var connection = new RecordingConnection(List.of());
        TestPlayers.logIn(player, connection);
        player.setGameMode(GameType.SURVIVAL);
        var at = test.absoluteVec(new Vec3(3.5, 1, 3.5));
        player.snapTo(at.x, at.y, at.z, 0, 0);
        var blade = blade(spec);
        ItemStack sheath = AccessoryItems.create(type(spec));
        AccessoryItems.setContents(sheath, List.of(blade.copy()), player.registryAccess());
        String accessory = AccessoryItems.identity(sheath);
        var storage = (PlayerStorage) player;
        var data = storage.bs3d$getInventory();
        // 穿戴是前置状态，直接写存档；取和收走正式入口。
        storage.bs3d$setInventory(data.toBuilder().setFormatVersion(TransferService.SAVE_VERSION)
                .setRevision(data.getRevision() + 1).clearWornAccessories()
                .addWornAccessories(WornAccessory.newBuilder().setId(accessory)
                        .setStackNbt(StackCodec.encode(sheath, player.registryAccess()))
                        .setLayer(AccessoryItems.type(sheath).layer()).setBaseSize(Volumes.UNIT))
                .build());
        return new Wearer(spec, blade, player, connection, accessory);
    }
}
