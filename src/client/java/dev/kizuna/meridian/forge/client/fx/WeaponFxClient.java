package dev.kizuna.meridian.forge.client.fx;

import dev.kizuna.playeranimation.animation.AnimationPlayer;
import dev.kizuna.playeranimation.client.HeldItemEffects;
import dev.kizuna.playeranimation.client.PlayerAnimationClient;
import dev.kizuna.playeranimation.client.PlayerPlayback;
import dev.kizuna.playeranimation.client.SwingTrails;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 神兵特效的总接线：拿着时、出鞘收鞘、拖尾、命中、掉在地上。全在客户端算，不发包，谁拿着都看得见。
 *
 * <p>哪件物品有特效只看它的模型 id 有没有对应的特效单，不查账、不向服务端问。</p>
 */
public final class WeaponFxClient {
    /** 离镜头这么远以外的不算，格。 */
    private static final double FAR = 32;
    /** 第一人称收着点画，不挡眼。 */
    private static final float FIRST_PERSON_STRENGTH = 0.6f;
    private static final float GROUND_ALPHA = 0.22f;
    private static final float GROUND_LIFT = 0.03f;
    private static final float SOUND_VOLUME = 0.7f;
    private static final double TICKS_PER_SECOND = 20;
    /** 原版弓拉不到这么久松手不出箭，刻。 */
    private static final int SHORTEST_PULL = 3;

    /** 已经打中、等兵刃挥到的一下。 */
    private record Pending(LivingEntity attacker, Entity target, Identifier model, HitWait timing) { }

    private static final HitSparks SPARKS = new HitSparks();
    private static final List<Pending> PENDING = new ArrayList<>();
    /** 上一刻各人主手里的神兵（没拿神兵记 null），没有这个键就是刚看见。 */
    private static Map<Integer, Identifier> inHand = new HashMap<>();
    /** 各人最近一次把神兵换到手上的时刻。 */
    private static final Map<Integer, Double> DRAWN_AT = new HashMap<>();
    /** 正在拉神兵弓的人，拉了多少刻。 */
    private static final Map<Integer, Integer> PULLING = new HashMap<>();
    private static List<ItemEntity> onGround = List.of();
    private static ClientLevel seenLevel;

    /** 由 ForgeClient 在客户端启动时调一次。 */
    public static void initializeClient() {
        WeaponFxLevel.load();
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                Identifier.fromNamespaceAndPath("meridian_forge", "weapon_fx"), WeaponFxLibrary.INSTANCE);
        HeldItemEffects.register(WeaponFxClient::held);
        SwingTrails.styleBy(WeaponFxClient::trails);
        ClientTickEvents.END_CLIENT_TICK.register(WeaponFxClient::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(WeaponFxClient::render);
    }

    private WeaponFxClient() {
        // 只有静态入口。
    }

    private static double clock() {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return 0;
        }
        return (client.level.getGameTime() + client.getDeltaTracker().getGameTimeDeltaPartialTick(false))
                / TICKS_PER_SECOND;
    }

    private static HeldItemEffects.Drawing held(HeldItemEffects.Held held) {
        Identifier model = WeaponFxLibrary.model(held.stack());
        WeaponFx fx = WeaponFxLibrary.INSTANCE.find(model);
        if (fx == null || !WeaponFxLevel.current().ambient()) {
            return null;
        }
        LivingEntity holder = held.entity();
        Matrix4f display = MountPoints.display(model, held.stack(), held.display(), holder);
        double now = clock();
        int seed = holder.getId();
        float strength = held.view() == HeldItemEffects.View.BODY ? 1 : FIRST_PERSON_STRENGTH;
        // 只有主手算出鞘。
        Double drawn = held.arm() == holder.getMainArm() ? DRAWN_AT.get(seed) : null;
        return (matrices, collector, light) -> WeaponFxLibrary.INSTANCE.guard(model, () -> {
            Matrix4f space = new Matrix4f(matrices.last().pose()).mul(display);
            Glow glow = new Glow();
            IdlePainter.idle(glow, fx.idle(), space, now, seed, strength);
            float age = drawn == null ? 1 : (float) ((now - drawn) / fx.draw().seconds());
            if (age >= 0 && age < 1) {
                IdlePainter.flash(glow, fx.idle(), fx.draw(), space, age);
            }
            glow.submit(collector, model);
        });
    }

    private static List<SwingTrails.Style> trails(LivingEntity entity, HumanoidArm arm, ItemStack stack) {
        Identifier model = WeaponFxLibrary.model(stack);
        WeaponFx fx = WeaponFxLibrary.INSTANCE.find(model);
        if (fx == null || !WeaponFxLevel.current().combat()) {
            return List.of();
        }
        List<SwingTrails.Style> styles = new ArrayList<>();
        WeaponFxLibrary.INSTANCE.guard(model, () -> {
            var context = arm == HumanoidArm.LEFT ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                    : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
            Matrix4f display = MountPoints.display(model, stack, context, entity);
            for (WeaponFx.Trail trail : fx.trails()) {
                Vector3f inner = new Vector3f(trail.to()).lerp(trail.from(), trail.width());
                styles.add(new SwingTrails.Style(display.transformPosition(inner),
                        display.transformPosition(new Vector3f(trail.to())), trail.color(), trail.tailColor(),
                        trail.seconds(), true /* everyone */));
            }
        });
        return styles;
    }

    private static void tick(Minecraft client) {
        if (client.level != seenLevel) {
            // 换世界、断线：编号会重用，旧的全清。
            seenLevel = client.level;
            inHand = new HashMap<>();
            DRAWN_AT.clear();
            PULLING.clear();
            SPARKS.clear();
            PENDING.clear();
            onGround = List.of();
        }
        if (client.level == null) {
            return;
        }
        Vec3 camera = client.gameRenderer.mainCamera().position();
        Map<Integer, Identifier> now = new HashMap<>();
        List<ItemEntity> ground = new ArrayList<>();
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity.distanceToSqr(camera) > FAR * FAR) {
                continue;
            }
            if (entity instanceof ItemEntity item && sheet(item.getItem()) != null) {
                ground.add(item);
            } else if (entity instanceof LivingEntity living) {
                Identifier model = sheet(living.getMainHandItem());
                now.put(living.getId(), model);
                if (inHand.containsKey(living.getId())) {
                    changed(client.level, living, inHand.get(living.getId()), model);
                }
                pull(client.level, living, model);
            }
        }
        inHand = now;
        onGround = ground;
        DRAWN_AT.keySet().retainAll(now.keySet());
        PULLING.keySet().retainAll(now.keySet());
    }

    /** 弓拉开、松手各响一声。拉弓的样子本来就同步给旁人，不另发包。 */
    private static void pull(ClientLevel level, LivingEntity holder, Identifier model) {
        boolean pulling = model != null && holder.isUsingItem() && holder.getUseItem() == holder.getMainHandItem()
                && holder.getMainHandItem().getUseAnimation() == ItemUseAnimation.BOW;
        if (pulling) {
            if (PULLING.merge(holder.getId(), 1, Integer::sum) == 1) {
                sound(level, holder, model, WeaponFx.Cue.PULL);
            }
            return;
        }
        Integer pulled = PULLING.remove(holder.getId());
        // 换了东西不算放箭。
        if (pulled != null && pulled >= SHORTEST_PULL && model != null
                && model.equals(inHand.get(holder.getId()))) {
            sound(level, holder, model, WeaponFx.Cue.RELEASE);
        }
    }

    /** 有特效单才返回模型 id。 */
    private static Identifier sheet(ItemStack stack) {
        Identifier model = WeaponFxLibrary.model(stack);
        return WeaponFxLibrary.INSTANCE.find(model) == null ? null : model;
    }

    private static void changed(ClientLevel level, LivingEntity holder, Identifier before, Identifier after) {
        if (java.util.Objects.equals(before, after)) {
            return;
        }
        boolean ambient = WeaponFxLevel.current().ambient();
        if (before != null && ambient) {
            // 收鞘时兵器已不在手上，手上没处画光；鞘上那一下等 bs3d 的挂件回调。
            sound(level, holder, before, WeaponFx.Cue.SHEATHE);
        }
        DRAWN_AT.remove(holder.getId());
        if (after != null) {
            DRAWN_AT.put(holder.getId(), clock());
            if (ambient) {
                sound(level, holder, after, WeaponFx.Cue.DRAW);
            }
        }
    }

    private static void sound(ClientLevel level, Entity where, Identifier model, WeaponFx.Cue cue) {
        WeaponFx fx = WeaponFxLibrary.INSTANCE.find(model);
        if (fx == null || !fx.sounds().containsKey(cue)) {
            return;
        }
        WeaponFxLibrary.INSTANCE.guard(model, () -> {
            Identifier id = Identifier.parse(fx.sounds().get(cue));
            var sound = BuiltInRegistries.SOUND_EVENT.getOptional(id)
                    .orElseThrow(() -> new IllegalArgumentException("没有这个声音：" + id));
            level.playLocalSound(where.getX(), where.getY(0.6), where.getZ(), sound, SoundSource.PLAYERS,
                    SOUND_VOLUME, 1, false /* distanceDelay */);
        });
    }

    /** 收到原版的伤害通知：近身打中或神兵弓射中、出手的人主手拿着神兵，就在碰上的地方迸一下；近身的等兵刃挥到。 */
    public static void struck(ClientboundDamageEventPacket packet) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !WeaponFxLevel.current().combat()) {
            return;
        }
        Entity target = level.getEntity(packet.entityId());
        if (target == null || !(level.getEntity(packet.sourceCauseId()) instanceof LivingEntity attacker)
                || attacker == target) {
            return;
        }
        Identifier model = sheet(attacker.getMainHandItem());
        // 隔着东西打中的只认弓：拿着剑扔出去的、点着的火都不算这把剑打的。
        boolean direct = packet.sourceCauseId() == packet.sourceDirectId();
        if (model == null || direct == (attacker.getMainHandItem().getUseAnimation() == ItemUseAnimation.BOW)) {
            return;
        }
        if (direct) {
            PENDING.add(new Pending(attacker, target, model, new HitWait(clock())));
        } else {
            burst(level, attacker, target, model);
        }
    }

    /** 兵刃挥到了的，各迸一下。 */
    private static void strikeDue(ClientLevel level, double now, float partial) {
        if (PENDING.isEmpty()) {
            return;
        }
        double animation = PlayerPlayback.now(partial);
        List<Pending> due = PENDING.stream()
                .filter(hit -> hit.timing().due(now, playing(hit.attacker(), animation))).toList();
        PENDING.removeAll(due);
        for (Pending hit : due) {
            burst(level, hit.attacker(), hit.target(), hit.model());
        }
    }

    private static List<HitWait.Playing> playing(LivingEntity attacker, double now) {
        var playback = PlayerAnimationClient.PLAYBACK;
        List<HitWait.Playing> playing = new ArrayList<>();
        // 玩家一层；生物两层：显式的动作，和自动层里的左键连击。
        for (AnimationPlayer player : java.util.Arrays.asList(playback.player(attacker.getUUID()),
                playback.entity(attacker.getId()), playback.automaticEntity(attacker.getId()))) {
            if (player != null) {
                player.active(now).forEach(each -> playing.add(
                        new HitWait.Playing(each.entry().id(), each.time(), each.entry().swings())));
            }
        }
        return playing;
    }

    private static void burst(ClientLevel level, LivingEntity attacker, Entity target, Identifier model) {
        sound(level, target, model, WeaponFx.Cue.HIT);
        if (WeaponFxLibrary.INSTANCE.find(model) == null) {
            return;
        }
        WeaponFxLibrary.INSTANCE.guard(model, () -> {
            Vec3 eye = attacker.getEyePosition();
            var box = target.getBoundingBox();
            Vec3 at = new Vec3(Mth.clamp(eye.x, box.minX, box.maxX),
                    Mth.clamp(eye.y - 0.3, box.minY + box.getYsize() * 0.4, box.minY + box.getYsize() * 0.85),
                    Mth.clamp(eye.z, box.minZ, box.maxZ));
            Vec3 away = box.getCenter().subtract(attacker.getBoundingBox().getCenter()).normalize();
            SPARKS.burst(model, WeaponFxLibrary.INSTANCE.find(model).hit(), at, away, clock(), level.getRandom());
        });
    }

    private static void render(LevelRenderContext context) {
        Vec3 camera = context.levelState().cameraRenderState.pos;
        var collector = context.submitNodeCollector();
        double now = clock();
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        if (seenLevel != null && seenLevel == Minecraft.getInstance().level) {
            strikeDue(seenLevel, now, partial);
        }
        SPARKS.paint(camera, now, (model, glow) -> glow.submit(collector, model));
        if (!WeaponFxLevel.current().ambient()) {
            return;
        }
        for (ItemEntity item : onGround) {
            Identifier model = sheet(item.getItem());
            if (model == null || item.isRemoved()) {
                continue;
            }
            WeaponFxLibrary.INSTANCE.guard(model, () -> {
                WeaponFx.Ground ground = WeaponFxLibrary.INSTANCE.find(model).ground();
                Vector3f center = item.getPosition(partial).add(0, GROUND_LIFT, 0).subtract(camera).toVector3f();
                float breath = 0.8f + 0.2f * (float) Math.sin(now * 2 + item.getId());
                Glow glow = new Glow();
                glow.disc(center, ground.size(), ground.color(), GROUND_ALPHA * breath);
                glow.submit(collector, model);
            });
        }
    }
}
