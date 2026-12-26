package dev.kizuna.meridian.forge.worn;

import com.mojang.authlib.GameProfile;
import dev.kizuna.backpack3d.api.NpcEquipment;
import dev.kizuna.backpack3d.item.WearableItems;
import dev.kizuna.backpack3d.server.NpcWorn;
import dev.kizuna.backpack3d.server.PlayerStorage;
import dev.kizuna.bs3dgear.server.armor.WornGear;
import dev.kizuna.meridian.human.fabric.HumanLimbStrikes;
import dev.kizuna.meridian.technique.fabric.TechniqueFabric;
import dev.kizuna.meridian.technique.fabric.testing.RecordingConnection;
import dev.kizuna.meridian.technique.fabric.testing.TestPlayers;
import dev.kizuna.meridian.technique.protocol.pb.TechniqueMessages.ArmRules;
import dev.kizuna.meridian.technique.protocol.pb.TechniqueMessages.EffectIntent;
import dev.kizuna.meridian.technique.protocol.pb.TechniqueMessages.LimbStrike;
import dev.kizuna.meridian.technique.protocol.pb.TechniqueMessages.LimbStrikeIntent;
import dev.kizuna.meridian.technique.protocol.pb.TechniqueMessages.TechniqueEffect;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** 八件穿戴兵器真穿到身上：玩家普通左键加伤、磨身上那件；NPC 出拳、出爪按类别加伤，不磨。 */
public final class WornArmsGameTest {
    private static final double EPSILON = 1.0E-3;
    /** 空手攻速 4，五刻蓄满，多给几刻。 */
    private static final int CHARGE_TICKS = 20;
    private static final int NAME_LENGTH = 8;
    private static final double GAUNTLETS = 2.5;
    private static final double TIGER_CLAWS = 2.6;
    private static final double APART = 1.5;
    private static final String FIST_BOOK = "meridian_villager:sleeve_fist";
    private static final String FIST_FORM = "meridian_villager:crushing_fist";
    private static final String CLAW_TYPE = "meridian_story:hawk_wrist_twist";
    private static final List<String> ALL = List.of("iron_knuckles", "damask_gauntlets", "copper_fingers",
            "steel_fingers", "iron_claws", "tiger_claws", "iron_toe_boots", "damask_greaves");

    private static ItemStack piece(String name) {
        return WearableItems.create(Identifier.fromNamespaceAndPath("meridian_forge", name));
    }

    @GameTest
    public void everyPieceCanBeWornAndHasDurability(GameTestHelper test) {
        for (String name : ALL) {
            var npc = test.spawnWithNoFreeWill(EntityTypes.VINDICATOR, new BlockPos(3, 1, 3));
            var stack = piece(name);
            test.assertTrue(stack.getMaxDamage() > 0, name + " 没有耐久");
            NpcEquipment.wear(npc, stack);
            var worn = WornArms.worn(npc);
            test.assertTrue(worn.size() == 1 && worn.getFirst().stack().is(stack.getItem()), name + " 穿上以后读不到");
            npc.discard();
        }
        test.succeed();
    }

    @GameTest
    public void thePostSmithStocksEveryPiece(GameTestHelper test) {
        var shelves = List.of("common", "fine").stream().map(tier -> TagKey.create(Registries.ITEM,
                Identifier.fromNamespaceAndPath("meridian_merchants", "wares/weapons/" + tier))).toList();
        for (String name : ALL) {
            var stack = piece(name);
            test.assertTrue(shelves.stream().filter(stack::is).count() == 1, name + " 该正好上一档货架");
        }
        test.succeed();
    }

    @GameTest(maxTicks = 100)
    public void gauntletsHitHarderAndWearDown(GameTestHelper test) {
        var id = UUID.randomUUID();
        var level = test.getLevel();
        // 创造模式不掉耐久，测试玩家要真登录、真在生存模式。
        var player = new ServerPlayer(level.getServer(), level,
                new GameProfile(id, "worn_" + id.toString().substring(0, NAME_LENGTH)), ClientInformation.createDefault());
        var connection = new RecordingConnection(List.of());
        TestPlayers.logIn(player, connection);
        try {
            player.setGameMode(GameType.SURVIVAL);
            var at = test.absoluteVec(new Vec3(3.5, 1, 2.5));
            player.snapTo(at.x, at.y, at.z, 0, 0);
            float bare = plain(test, player);
            var storage = (PlayerStorage) player;
            storage.bs3d$setInventory(NpcWorn.wear(player, storage.bs3d$getInventory(), piece("damask_gauntlets"),
                    null /* placement */));
            float worn = plain(test, player);
            test.assertTrue(Math.abs(worn - bare - GAUNTLETS) < EPSILON,
                    "戴镔铁拳套的左键该多 " + GAUNTLETS + "，实际 " + bare + " → " + worn);
            int spent = WornGear.read(player).getFirst().stack().getDamageValue();
            test.assertTrue(spent == 1, "打中一下身上那件该磨 1 点，实际 " + spent);
        } finally {
            connection.disconnectFromClient();
        }
        test.succeed();
    }

    private static float plain(GameTestHelper test, ServerPlayer player) {
        // 测试连接不推动玩家逐刻更新：自己推，让蓄力走满；站在地上，不触发暴击。
        for (int tick = 0; tick < CHARGE_TICKS; tick++) {
            player.doTick();
        }
        player.setOnGround(true);
        var cow = new Dummy(test, player.position());
        player.attack(cow);
        return cow.only(test);
    }

    @GameTest
    public void npcTechniquesUseTheMatchingPiece(GameTestHelper test) {
        ArmRules rules = TechniqueFabric.service().registry().books().stream()
                .filter(book -> book.getId().equals(FIST_BOOK)).findFirst().orElseThrow().getArmRules();
        LimbStrike fist = TechniqueFabric.service().registry().findLatest(FIST_FORM).orElseThrow().getEffectsList()
                .stream().filter(TechniqueEffect::hasLimbStrike).map(TechniqueEffect::getLimbStrike)
                .findFirst().orElseThrow();
        LimbStrike claw = fist.toBuilder().setDamageTypeId(CLAW_TYPE).build();
        double base = rules.getBaseDamage().getValue();
        // 同一拳换兵器打，倍率都一样，剂量之比就是书级伤害之比。
        ratio(test, fist, rules, "damask_gauntlets", (base + GAUNTLETS) / base);
        ratio(test, claw, rules, "tiger_claws", (base + TIGER_CLAWS) / base);
        ratio(test, claw, rules, "damask_gauntlets", 1);
        ratio(test, fist, rules, "tiger_claws", 1);
        test.succeed();
    }

    private static void ratio(GameTestHelper test, LimbStrike strike, ArmRules rules, String worn, double expected) {
        Mob npc = test.spawnWithNoFreeWill(EntityTypes.VINDICATOR, new BlockPos(3, 1, 2));
        var at = test.absoluteVec(new Vec3(3.5, 1, 2.5));
        npc.snapTo(at.x, at.y, at.z, 0, 0);
        npc.setYHeadRot(0);
        npc.setYBodyRot(0);
        float bare = strike(test, npc, strike, rules);
        NpcEquipment.wear(npc, piece(worn));
        float armed = strike(test, npc, strike, rules);
        int spent = NpcEquipment.worn(npc).getFirst().stack().getDamageValue();
        npc.discard();
        test.assertTrue(bare > 0 && Math.abs(armed / bare - expected) < EPSILON,
                strike.getDamageTypeId() + " 穿 " + worn + "：该是 " + expected + " 倍，实际 " + bare + " → " + armed);
        test.assertTrue(spent == 0, "NPC 的 " + worn + " 磨损了 " + spent);
    }

    private static float strike(GameTestHelper test, Mob npc, LimbStrike strike, ArmRules rules) {
        var cow = new Dummy(test, npc.position().add(0, 0, APART));
        String id = UUID.randomUUID().toString();
        new HumanLimbStrikes(npc, new OnlyTarget(cow)).strike(EffectIntent.newBuilder()
                .setCastId(id).setEffectId(id).setTargetId(cow.getStringUUID())
                .setLimbStrike(LimbStrikeIntent.newBuilder().setStrike(strike).setArmRules(rules)).build());
        return cow.only(test);
    }

    /** 记下每次进伤害入口的剂量，不看实际掉多少血。 */
    private static final class Dummy extends Cow {
        private final List<Float> doses = new ArrayList<>();

        private Dummy(GameTestHelper test, Vec3 at) {
            super(EntityTypes.COW, test.getLevel());
            setNoAi(true);
            snapTo(at.x, at.y, at.z, 0, 0);
            test.getLevel().addFreshEntity(this);
        }

        @Override
        public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
            doses.add(amount);
            return super.hurtServer(level, source, amount);
        }

        private float only(GameTestHelper test) {
            discard();
            test.assertTrue(doses.size() == 1, "应当正好打中一次：" + doses);
            return doses.getFirst();
        }
    }

    private record OnlyTarget(LivingEntity target) implements HumanLimbStrikes.Host {
        @Override
        public boolean hittable(LivingEntity candidate) {
            return candidate == target;
        }

        @Override
        public Optional<LivingEntity> declaredTarget(EffectIntent effect, double reach) {
            return Optional.of(target);
        }

        @Override
        public double bootArmor() {
            return 0;
        }

        @Override
        public void wearBoots(int durabilityCost) { }

        @Override
        public SoundSource soundSource() {
            return SoundSource.HOSTILE;
        }
    }
}
