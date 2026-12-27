package dev.kizuna.meridian.forge.arms;

import com.mojang.authlib.GameProfile;
import dev.kizuna.meridian.technique.fabric.TechniqueFabric;
import dev.kizuna.meridian.technique.fabric.testing.RecordingConnection;
import dev.kizuna.meridian.technique.fabric.testing.TestPlayers;
import dev.kizuna.meridian.technique.fabric.world.TechniqueAimAssist;
import dev.kizuna.meridian.technique.fabric.world.TechniqueWorldEffects;
import dev.kizuna.meridian.technique.protocol.pb.TechniqueMessages.BaseDamageSource;
import dev.kizuna.meridian.technique.protocol.pb.TechniqueMessages.EffectIntent;
import dev.kizuna.meridian.technique.protocol.pb.TechniqueMessages.Hand;
import dev.kizuna.meridian.technique.protocol.pb.TechniqueMessages.HeldItemCategory;
import dev.kizuna.meridian.technique.protocol.pb.TechniqueMessages.HeldItemRules;
import dev.kizuna.meridian.technique.protocol.pb.TechniqueMessages.InjuryKind;
import dev.kizuna.meridian.technique.protocol.pb.TechniqueMessages.Quantity;
import dev.kizuna.meridian.technique.protocol.pb.TechniqueMessages.TechniqueEffect;
import dev.kizuna.meridian.technique.protocol.pb.TechniqueMessages.Unit;
import dev.kizuna.meridian.technique.protocol.pb.TechniqueMessages.WeaponStrike;
import dev.kizuna.meridian.technique.protocol.pb.TechniqueMessages.WeaponStrikeIntent;
import java.util.List;
import java.util.UUID;
import java.util.function.DoubleConsumer;
import java.util.function.DoublePredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 一个出手的人和一个木桩：木桩一点点往外挪，每挪一步真打一下，记最后掉血的那一步。
 * 距离一律从出手的人脚下中心量到木桩朝着他的那一面。
 */
final class ReachRange implements AutoCloseable {
    private static final Vec3 STAND = new Vec3(3.5, 1, 0.5);
    private static final double STEP = 0.05;
    private static final double NEAREST = 0.35;
    private static final double FARTHEST = 6.7;
    /** 没轮到的人停在正上方；横着挪会进隔壁用例的场地。 */
    private static final double AWAY = 12;
    private static final int SETTLE_TICKS = 3;
    private static final int NAME_LENGTH = 8;
    /** 一趟要挨上百下，血条放厚，免得半路打死。 */
    private static final double POST_HEALTH = 1000;

    /** 打得着的最近和最远；一步都打不着时两头都是 0。 */
    record Span(double near, double far) { }

    private final GameTestHelper test;
    private final Mob post;
    private final Mob guard;
    private final ServerPlayer player;
    private final RecordingConnection connection = new RecordingConnection(List.of());

    ReachRange(GameTestHelper test) {
        this.test = test;
        var level = test.getLevel();
        var id = UUID.randomUUID();
        player = new ServerPlayer(level.getServer(), level,
                new GameProfile(id, "reach_" + id.toString().substring(0, NAME_LENGTH)), ClientInformation.createDefault());
        TestPlayers.logIn(player, connection);
        player.setGameMode(GameType.SURVIVAL);
        // 玩家的辅助瞄准会多吸 0.75 格，NPC 没有；这里量兵器本身，关掉。
        TechniqueAimAssist.prefer(id, TechniqueAimAssist.Preference.OFF);
        // 尸壳这类人形的血条归身体宿主管，回满会被拦下；苦力怕一样 0.6 格宽，没有身体。
        post = test.spawnWithNoFreeWill(EntityTypes.CREEPER, BlockPos.containing(STAND));
        post.setNoAi(true /* noAi */);
        post.getAttribute(Attributes.MAX_HEALTH).setBaseValue(POST_HEALTH);
        guard = test.spawnWithNoFreeWill(EntityTypes.VINDICATOR, BlockPos.containing(STAND));
        guard.setNoAi(true /* noAi */);
    }

    /** 玩家左键：准星先按手里兵器的范围找人，找得到才打；枪矛走原版的刺。 */
    Span playerClick(ItemStack stack) {
        hold(player, stack);
        return span(distance -> {
            var piercing = stack.get(DataComponents.PIERCING_WEAPON);
            if (piercing != null) {
                piercing.attack(player, EquipmentSlot.MAINHAND);
            } else if (player.getAttackRangeWith(stack).getClosesetHit(player, 1, entity -> entity == post)
                    instanceof EntityHitResult) {
                player.attack(post);
            }
        }, player);
    }

    /** NPC 平砍：原版近战目标的那道够得着判定过了才出手。 */
    Span mobClick(ItemStack stack) {
        hold(guard, stack);
        return span(distance -> {
            if (guard.isWithinMeleeAttackRange(post)) {
                guard.doHurtTarget(test.getLevel(), post);
            }
        }, guard);
    }

    /** 真功法里头一下兵器打击，走正式的打击执行器。 */
    Span form(boolean byPlayer, ItemStack stack, String technique) {
        LivingEntity actor = byPlayer ? player : guard;
        hold(actor, stack);
        var strike = TechniqueFabric.service().registry().findLatest(technique).orElseThrow().getEffectsList().stream()
                .filter(TechniqueEffect::hasWeaponStrike).map(TechniqueEffect::getWeaponStrike).findFirst().orElseThrow();
        return span(distance -> new TechniqueWorldEffects(actor, () -> TechniqueWorldEffects.Policy.PLAYER_NO_BREAK,
                candidate -> candidate == post, (striker, source, work) -> work.run(), "minecraft")
                .strike(intent(strike)), actor);
    }

    private static EffectIntent intent(WeaponStrike strike) {
        // 只看够不够得着：伤害定死 1 点，不算磨损。
        var plain = strike.toBuilder().setLastStrike(false).setMainHandDamageTypeId("minecraft:generic")
                .setOffHandDamageTypeId("minecraft:generic");
        var rules = HeldItemRules.newBuilder().addCategories(HeldItemCategory.newBuilder().setId("any")
                .setBaseDamageSource(BaseDamageSource.FIXED_DAMAGE)
                .setBaseDamage(Quantity.newBuilder().setValue(1).setUnit(Unit.DAMAGE_POINT))
                .setInjuryKind(InjuryKind.CUTTING));
        return EffectIntent.newBuilder().setCastId(UUID.randomUUID().toString()).setEffectId("reach")
                .setSelectedHand(Hand.MAIN_HAND)
                .setWeaponStrike(WeaponStrikeIntent.newBuilder().setStrike(plain).setHeldItemRules(rules)).build();
    }

    private void hold(LivingEntity actor, ItemStack stack) {
        var away = test.absoluteVec(STAND.add(0, AWAY, 0));
        player.snapTo(away.x, away.y, away.z, 180, 0);
        guard.snapTo(away.x, away.y, away.z, 180, 0);
        var at = test.absoluteVec(STAND);
        actor.snapTo(at.x, at.y, at.z, 0, 0);
        actor.setYHeadRot(0);
        actor.setYBodyRot(0);
        if (!stack.isEmpty()) {
            // 金矛只经得起三十来下，量到一半不能断。
            stack.set(DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE);
        }
        actor.setItemInHand(InteractionHand.MAIN_HAND, stack);
        // 推几刻，让手里兵器的属性修正生效。
        for (int tick = 0; tick < SETTLE_TICKS; tick++) {
            if (actor == player) {
                player.doTick();
            } else {
                actor.tick();
            }
        }
        actor.snapTo(at.x, at.y, at.z, 0, 0);
        actor.setYHeadRot(0);
    }

    private Span span(DoubleConsumer attack, LivingEntity actor) {
        DoublePredicate lands = distance -> {
            var at = test.absoluteVec(STAND.add(0, 0, distance + post.getBbWidth() / 2));
            post.snapTo(at.x, at.y, at.z, 180, 0);
            post.setHealth(post.getMaxHealth());
            test.assertTrue(post.getHealth() == post.getMaxHealth(), "木桩的血没回满，量出来的不能信：" + post.getHealth());
            post.invulnerableTime = 0;
            attack.accept(distance);
            boolean hurt = post.getHealth() < post.getMaxHealth();
            post.setDeltaMovement(Vec3.ZERO);
            return hurt;
        };
        double near = 0;
        double far = 0;
        for (int step = 0; NEAREST + step * STEP <= FARTHEST; step++) {
            double distance = NEAREST + step * STEP;
            if (lands.test(distance)) {
                near = near == 0 ? distance : near;
                far = distance;
            }
        }
        return new Span(near, far);
    }

    @Override
    public void close() {
        TechniqueAimAssist.forget(player.getUUID());
        connection.disconnectFromClient();
        post.discard();
        guard.discard();
    }
}
