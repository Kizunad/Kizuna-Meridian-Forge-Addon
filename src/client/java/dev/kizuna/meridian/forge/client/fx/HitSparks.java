package dev.kizuna.meridian.forge.client.fx;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** 打中时迸出来的东西：位置在世界里，和出手的人、挨打的人都脱开，几分之一秒就没。 */
final class HitSparks {
    /** 每种的脾气。speed 格每秒，gravity 格每秒方，streak 大于 0 时画成顺着去向的细条。 */
    private record Nature(float speed, float spread, float gravity, float drag, float life, float size,
                          float streak) { }

    private record Spark(Vec3 at, Vec3 speed, Nature nature, double born, float life) { }

    /** 一次命中。 */
    private record Burst(Identifier model, int color, List<Spark> sparks, double ends) { }

    /** 同屏最多这么多次命中，旧的先丢。 */
    private static final int MAX_BURSTS = 24;
    private final List<Burst> bursts = new ArrayList<>();

    private static Nature nature(WeaponFx.HitKind kind) {
        return switch (kind) {
            case FROST -> new Nature(1.6f, 1, 1.5f, 3, 0.6f, 0.035f, 0);
            case EMBER -> new Nature(4.5f, 0.6f, 14, 1, 0.45f, 0.03f, 0.03f);
            case ARC -> new Nature(9, 1.2f, 0, 10, 0.16f, 0.018f, 0.05f);
            case SPLINTER -> new Nature(3.2f, 0.7f, 11, 1, 0.55f, 0.02f, 0.05f);
            // 星屑四散，重力是反的，慢下来以后往上飘一点再灭。
            case STAR -> new Nature(2.4f, 2.2f, -1.6f, 5, 0.7f, 0.032f, 0);
            case BONE -> new Nature(1.1f, 1.3f, 0.8f, 4, 0.8f, 0.045f, 0);
        };
    }

    /** @param away 从出手的人指向挨打的人，单位长 */
    void burst(Identifier model, WeaponFx.Hit hit, Vec3 at, Vec3 away, double now, RandomSource random) {
        Nature nature = nature(hit.kind());
        List<Spark> sparks = new ArrayList<>();
        for (int index = 0; index < hit.count(); index++) {
            Vec3 loose = new Vec3(random.nextGaussian(), random.nextGaussian() + 0.4, random.nextGaussian());
            Vec3 heading = away.add(loose.scale(nature.spread() * 0.6)).normalize();
            float quick = 0.5f + random.nextFloat() * 0.7f;
            sparks.add(new Spark(at, heading.scale(nature.speed() * quick), nature, now,
                    nature.life() * (0.6f + 0.4f * random.nextFloat())));
        }
        if (bursts.size() >= MAX_BURSTS) {
            bursts.removeFirst();
        }
        bursts.add(new Burst(model, hit.color(), sparks, now + nature.life()));
    }

    void clear() {
        bursts.clear();
    }

    void paint(Vec3 camera, double now, java.util.function.BiConsumer<Identifier, Glow> each) {
        // 时钟往回跳（换世界）的也清掉。
        bursts.removeIf(burst -> now > burst.ends() || burst.ends() - now > 2);
        for (Burst burst : bursts) {
            Glow glow = new Glow();
            for (Spark spark : burst.sparks()) {
                paint(glow, spark, burst.color(), camera, (float) (now - spark.born()));
            }
            each.accept(burst.model(), glow);
        }
    }

    private static void paint(Glow glow, Spark spark, int color, Vec3 camera, float age) {
        if (age < 0 || age >= spark.life()) {
            return;
        }
        Nature nature = spark.nature();
        // 带阻力的抛物线，直接算出此刻的位置，不逐帧累加，掉帧也不走样。
        double slowed = (1 - Math.exp(-nature.drag() * age)) / nature.drag();
        Vec3 now = spark.at().add(spark.speed().scale(slowed)).add(0, -0.5 * nature.gravity() * age * age, 0);
        Vector3f point = now.subtract(camera).toVector3f();
        float alpha = 1 - age / spark.life();
        if (nature.streak() > 0) {
            Vec3 speed = spark.speed().scale(Math.exp(-nature.drag() * age)).add(0, -nature.gravity() * age, 0);
            Vector3f back = now.subtract(speed.scale(nature.streak())).subtract(camera).toVector3f();
            glow.line(back, point, nature.size() * 0.5f, color, 0, alpha);
        }
        glow.dot(point, nature.size(), color, alpha);
    }
}
