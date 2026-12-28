package dev.kizuna.meridian.forge.client.fx;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 拿着时的样子和出鞘的一闪。全由时间算出来，不存粒子：旁人看到的和自己看到的一样，十把同屏也只是几十个方块面。
 */
final class IdlePainter {
    private static final int EMBERS = 3;
    private static final int NODES = 6;
    private static final int PUFFS = 4;
    private static final int BENDS = 4;
    /** 火星走到刃尖用这一轮的多少，剩下的时间往下掉。 */
    private static final float CLIMB = 0.7f;
    private static final float DROP = 0.35f;
    private static final int MOTES = 3;
    private static final float SCATTER = 0.12f;
    private static final float RISE = 0.18f;
    /** 出鞘的光走到剑尖时那颗十字星芒，一臂多长。 */
    private static final float GLINT = 0.16f;
    private static final float FLASH_HALF_WIDTH = 0.022f;
    /** 一闪里光头走完全长用多少时间，剩下的用来暗下去。 */
    private static final float FLASH_TRAVEL = 0.6f;

    private IdlePainter() {
        // 只有静态画法。
    }

    /** @param space 物品模型空间到镜头坐标 */
    static void idle(Glow glow, WeaponFx.Idle idle, Matrix4f space, double seconds, int seed, float strength) {
        // 每个人的节奏错开，免得一排人一起闪。
        float turn = (float) (((seconds / idle.every()) + seed * 0.37) % 1);
        switch (idle.kind()) {
            case EMBER -> embers(glow, idle, space, turn, strength);
            case TIDE -> tide(glow, idle, space, turn, strength);
            case SPROUT -> sprout(glow, idle, space, turn, strength);
            case MIST -> mist(glow, idle, space, turn, strength);
            case GLOW -> glow.dot(at(space, idle.at()), idle.size() * (1 + 0.3f * wave(turn)), idle.color(),
                    strength * (0.4f + 0.4f * wave(turn)));
            case STAR -> star(glow, idle, space, turn, strength);
            case SPARK -> spark(glow, idle, space, turn, seconds, strength);
        }
    }

    private static void embers(Glow glow, WeaponFx.Idle idle, Matrix4f space, float turn, float strength) {
        for (int index = 0; index < EMBERS; index++) {
            float life = (turn + index / (float) EMBERS) % 1;
            float climb = Math.min(1, life / CLIMB);
            Vector3f point = at(space, new Vector3f(idle.from()).lerp(idle.to(), climb));
            float alpha = Math.min(1, life * 6);
            if (life > CLIMB) {
                float gone = (life - CLIMB) / (1 - CLIMB);
                // 镜头坐标没有转视角，竖直方向就是世界的上下。
                point.y += (idle.fall() ? -DROP : DROP) * gone * gone;
                alpha = 1 - gone;
            }
            glow.dot(point, idle.size() * (1 - 0.4f * climb), idle.color(), strength * alpha);
        }
    }

    private static void star(Glow glow, WeaponFx.Idle idle, Matrix4f space, float turn, float strength) {
        if (turn < CLIMB) {
            float climb = turn / CLIMB;
            Vector3f point = at(space, new Vector3f(idle.from()).lerp(idle.to(), climb));
            glow.dot(point, idle.size(), idle.color(), strength * Math.min(1, climb * 6));
            return;
        }
        // 到了刃尖化成三粒更小的，散开着往上升。
        float gone = (turn - CLIMB) / (1 - CLIMB);
        Vector3f tip = at(space, idle.to());
        for (int index = 0; index < MOTES; index++) {
            double angle = 2 * Math.PI * index / MOTES;
            Vector3f point = new Vector3f(tip).add((float) Math.cos(angle) * SCATTER * gone,
                    RISE * gone * (1 + 0.3f * index), (float) Math.sin(angle) * SCATTER * gone);
            glow.dot(point, idle.size() * 0.5f, idle.color(), strength * (1 - gone));
        }
    }

    private static void tide(Glow glow, WeaponFx.Idle idle, Matrix4f space, float turn, float strength) {
        // 一节节亮过去再退回来。
        float head = (turn < 0.5f ? turn * 2 : 2 - turn * 2) * (NODES - 1);
        for (int index = 0; index < NODES; index++) {
            float near = Math.max(0, 1 - Math.abs(index - head) / 1.6f);
            Vector3f point = new Vector3f(idle.from()).lerp(idle.to(), (index + 0.5f) / NODES);
            glow.dot(at(space, point), idle.size(), idle.color(), strength * near * 0.8f);
        }
    }

    private static void sprout(Glow glow, WeaponFx.Idle idle, Matrix4f space, float turn, float strength) {
        // 前三成长出来，停一会儿，再缩回去；其余时间没有。
        float grown = turn < 0.3f ? turn / 0.3f : turn < 0.6f ? 1 : turn < 0.8f ? (0.8f - turn) / 0.2f : 0;
        if (grown <= 0) {
            return;
        }
        Vector3f root = at(space, idle.at());
        for (int side = -1; side <= 1; side += 2) {
            Vector3f tip = new Vector3f(root).add(side * idle.size() * grown, idle.size() * 1.6f * grown, 0);
            glow.line(root, tip, idle.size() * 0.25f * grown, idle.color(), strength * 0.9f, strength * 0.5f);
        }
    }

    private static void mist(Glow glow, WeaponFx.Idle idle, Matrix4f space, float turn, float strength) {
        for (int index = 0; index < PUFFS; index++) {
            float life = (turn + index / (float) PUFFS) % 1;
            Vector3f point = at(space, new Vector3f(idle.from()).lerp(idle.to(), (index + 0.5f) / PUFFS));
            point.y -= 0.25f * life;
            glow.puff(point, idle.size() * (1 + 2 * life), idle.color(), strength * 0.35f * wave(life));
        }
    }

    private static void spark(Glow glow, WeaponFx.Idle idle, Matrix4f space, float turn, double seconds,
                              float strength) {
        // 每轮只在开头跳一下，折线每二十分之一秒换个样子。
        if (turn > 0.15f) {
            return;
        }
        long shape = (long) (seconds * 20);
        Vector3f last = at(space, idle.from());
        for (int index = 1; index <= BENDS; index++) {
            Vector3f next = at(space, new Vector3f(idle.from()).lerp(idle.to(), index / (float) BENDS));
            if (index < BENDS) {
                next.add(jitter(shape, index), jitter(shape, index + 31), jitter(shape, index + 67));
            }
            glow.line(last, next, idle.size() * 0.3f, idle.color(), strength, strength);
            last = next;
        }
    }

    private static float jitter(long shape, int index) {
        double raw = Math.sin(shape * 12.9898 + index * 78.233) * 43758.5453;
        return (float) (raw - Math.floor(raw) - 0.5) * 0.12f;
    }

    /** 一道光从刃根走到刃尖再暗下去；age 是 0 到 1。 */
    static void flash(Glow glow, WeaponFx.Idle idle, WeaponFx.Flash flash, Matrix4f space, float age) {
        float head = Math.min(1, age / FLASH_TRAVEL);
        float fade = age < FLASH_TRAVEL ? 1 : 1 - (age - FLASH_TRAVEL) / (1 - FLASH_TRAVEL);
        Vector3f tail = at(space, new Vector3f(idle.from()).lerp(idle.to(), Math.max(0, head - 0.6f)));
        Vector3f front = at(space, new Vector3f(idle.from()).lerp(idle.to(), head));
        glow.line(tail, front, FLASH_HALF_WIDTH, flash.color(), 0, fade);
        glow.dot(front, FLASH_HALF_WIDTH * 2.5f, flash.color(), fade);
        if (idle.kind() == WeaponFx.IdleKind.STAR && age >= FLASH_TRAVEL) {
            Vector3f blade = at(space, idle.to()).sub(at(space, idle.from())).normalize();
            Vector3f across = new Vector3f(front).cross(blade);
            if (across.lengthSquared() < 1e-6f) {
                return;
            }
            across.normalize();
            for (Vector3f arm : new Vector3f[] {blade, across}) {
                for (int side = -1; side <= 1; side += 2) {
                    Vector3f end = new Vector3f(front).add(new Vector3f(arm).mul(side * GLINT * fade));
                    glow.line(front, end, FLASH_HALF_WIDTH * 0.5f, flash.color(), fade, 0);
                }
            }
        }
    }

    private static float wave(float turn) {
        return (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * turn));
    }

    private static Vector3f at(Matrix4f space, Vector3f point) {
        return space.transformPosition(new Vector3f(point));
    }
}
