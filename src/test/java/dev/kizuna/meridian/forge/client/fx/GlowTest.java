package dev.kizuna.meridian.forge.client.fx;

import java.util.List;
import java.util.function.Consumer;
import org.joml.Vector3f;
import org.junit.Test;

import static org.junit.Assert.assertTrue;

/** 原版的发光渲染只画正面：绕反了的片在游戏里一点也看不见，也不报错。镜头在原点。 */
public final class GlowTest {
    private static final int WHITE = 0xffffff;
    /** 前后左右上下都看一遍。 */
    private static final List<Vector3f> AROUND = List.of(new Vector3f(0, 0, 3), new Vector3f(0, 0, -3),
            new Vector3f(3, 1, 0), new Vector3f(-3, -1, 0), new Vector3f(1, -3, 1), new Vector3f(1, 3, 1));

    @Test
    public void dotsAndPuffsFaceTheCamera() {
        for (Vector3f center : AROUND) {
            facing(glow -> glow.dot(center, 0.1f, WHITE, 1));
            facing(glow -> glow.puff(center, 0.2f, WHITE, 1));
        }
    }

    @Test
    public void linesFaceTheCamera() {
        for (Vector3f from : AROUND) {
            facing(glow -> glow.line(from, new Vector3f(from).add(0.3f, 0.5f, 0.2f), 0.02f, WHITE, 1, 1));
            facing(glow -> glow.line(from, new Vector3f(from).sub(0.3f, 0.5f, 0.2f), 0.02f, WHITE, 1, 1));
        }
    }

    @Test
    public void groundDiscIsSeenFromAbove() {
        facing(glow -> glow.disc(new Vector3f(0.5f, -1.6f, 2), 0.5f, WHITE, 1));
    }

    private static void facing(Consumer<Glow> paint) {
        Glow glow = new Glow();
        paint.accept(glow);
        float[] points = glow.points();
        assertTrue("什么也没画", points.length > 0);
        for (int quad = 0; quad < points.length; quad += 4 * Glow.STRIDE) {
            // 四边形按 0-1-2、2-3-0 两个三角形画；中心重复的那种只有一个有面积。
            Vector3f normal = normal(points, quad, 0, 1, 2).add(normal(points, quad, 2, 3, 0));
            Vector3f at = corner(points, quad, 2);
            assertTrue("背对镜头：第 " + quad / 4 / Glow.STRIDE + " 片", normal.dot(at) < 0);
        }
    }

    private static Vector3f normal(float[] points, int quad, int first, int second, int third) {
        Vector3f origin = corner(points, quad, first);
        return corner(points, quad, second).sub(origin).cross(corner(points, quad, third).sub(origin));
    }

    private static Vector3f corner(float[] points, int quad, int index) {
        int at = quad + index * Glow.STRIDE;
        return new Vector3f(points[at], points[at + 1], points[at + 2]);
    }
}
