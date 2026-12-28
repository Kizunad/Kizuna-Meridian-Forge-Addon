package dev.kizuna.meridian.forge.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * 一把神兵这一帧的全部光点光带，攒成一次提交。坐标以镜头为原点，叠加发光、不写贴图。
 * 数全在攒的时候算好，真正写顶点时只照抄。原版这种渲染只画正面，四个角要绕着让正面朝镜头。
 */
final class Glow {
    static final int STRIDE = 7;
    private static final float CORE = 0.45f;
    private static final float HALO_ALPHA = 0.35f;
    private static final int PUFF_SIDES = 10;
    private static final float TINY = 1.0e-6f;

    private final FloatArrayList data = new FloatArrayList();

    /**
     * 朝着镜头的一个方点：中间一块亮的，外面一圈往外淡没。
     * 这种渲染会写深度，两片叠在同一平面上会互相抢出网格纹，所以外圈绕着亮块画，不垫在底下。
     */
    void dot(Vector3f center, float half, int color, float alpha) {
        Vector3f right = right(center);
        Vector3f up = up(center, right);
        for (int side = 0; side < 4; side += 1) {
            vertex(corner(center, right, up, side, half * CORE), color, alpha * HALO_ALPHA);
            vertex(corner(center, right, up, side, half), color, 0);
            vertex(corner(center, right, up, side + 1, half), color, 0);
            vertex(corner(center, right, up, side + 1, half * CORE), color, alpha * HALO_ALPHA);
        }
        for (int side = 0; side < 4; side += 1) {
            vertex(corner(center, right, up, side, half * CORE), color, alpha);
        }
    }

    /** 朝着镜头的一团雾：中间也淡，边上没有。 */
    void puff(Vector3f center, float radius, int color, float alpha) {
        Vector3f right = right(center);
        Vector3f up = up(center, right);
        for (int index = 0; index < PUFF_SIDES; index += 1) {
            vertex(center, color, alpha);
            vertex(center, color, alpha);
            vertex(around(center, right, up, 2 * Math.PI * index / PUFF_SIDES, radius), color, 0);
            vertex(around(center, right, up, 2 * Math.PI * (index + 1) / PUFF_SIDES, radius), color, 0);
        }
    }

    private static Vector3f right(Vector3f center) {
        Vector3f toward = center.lengthSquared() < TINY ? new Vector3f(0, 0, 1) : new Vector3f(center);
        return side(toward.normalize(), new Vector3f(0, 1, 0));
    }

    private static Vector3f up(Vector3f center, Vector3f right) {
        Vector3f toward = center.lengthSquared() < TINY ? new Vector3f(0, 0, 1) : new Vector3f(center);
        return new Vector3f(right).cross(toward).normalize();
    }

    private static Vector3f corner(Vector3f center, Vector3f right, Vector3f up, int index, float half) {
        return around(center, right, up, Math.PI * (2 * index + 1) / 4, half * Mth.SQRT_OF_TWO);
    }

    private static Vector3f around(Vector3f center, Vector3f right, Vector3f up, double angle, float radius) {
        return new Vector3f(center).fma((float) Math.cos(angle) * radius, right)
                .fma((float) Math.sin(angle) * radius, up);
    }

    /** 朝着镜头的一段细条，两头各有各的亮度。 */
    void line(Vector3f from, Vector3f to, float half, int color, float fromAlpha, float toAlpha) {
        Vector3f along = new Vector3f(to).sub(from);
        if (along.lengthSquared() < TINY) {
            return;
        }
        Vector3f side = side(along.normalize(), new Vector3f(from).add(to)).mul(half);
        vertex(new Vector3f(from).add(side), color, fromAlpha);
        vertex(new Vector3f(from).sub(side), color, fromAlpha);
        vertex(new Vector3f(to).sub(side), color, toAlpha);
        vertex(new Vector3f(to).add(side), color, toAlpha);
    }

    /** 平放在地上的一圈微光，中间亮、边上没有。 */
    void disc(Vector3f center, float radius, int color, float alpha) {
        int sides = 12;
        for (int index = 0; index < sides; index += 1) {
            vertex(center, color, alpha);
            vertex(center, color, alpha);
            vertex(rim(center, radius, index + 1, sides), color, 0);
            vertex(rim(center, radius, index, sides), color, 0);
        }
    }

    private static Vector3f rim(Vector3f center, float radius, int index, int sides) {
        double angle = 2 * Math.PI * index / sides;
        return new Vector3f(center).add((float) Math.cos(angle) * radius, 0, (float) Math.sin(angle) * radius);
    }

    private static Vector3f side(Vector3f direction, Vector3f reference) {
        Vector3f side = new Vector3f(direction).cross(reference);
        if (side.lengthSquared() < TINY) {
            side = new Vector3f(direction).cross(1, 0, 0);
        }
        if (side.lengthSquared() < TINY) {
            side = new Vector3f(direction).cross(0, 0, 1);
        }
        return side.normalize();
    }

    private void vertex(Vector3f at, int color, float alpha) {
        data.add(at.x);
        data.add(at.y);
        data.add(at.z);
        data.add((color >> 16 & 255) / 255f);
        data.add((color >> 8 & 255) / 255f);
        data.add((color & 255) / 255f);
        data.add(Math.clamp(alpha, 0, 1));
    }

    /** 攒下的顶点，每个七个数：位置三个、颜色三个、亮度一个。 */
    float[] points() {
        return data.toFloatArray();
    }

    void submit(SubmitNodeCollector collector, Identifier model) {
        if (data.isEmpty()) {
            return;
        }
        float[] points = points();
        collector.submitCustomGeometry(new PoseStack(), RenderTypes.lightning(), (pose, buffer) ->
                WeaponFxLibrary.INSTANCE.guard(model, () -> {
                    for (int at = 0; at < points.length; at += STRIDE) {
                        buffer.addVertex(pose, points[at], points[at + 1], points[at + 2])
                                .setColor(points[at + 3], points[at + 4], points[at + 5], points[at + 6]);
                    }
                }));
    }
}
