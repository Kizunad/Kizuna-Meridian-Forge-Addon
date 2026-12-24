package dev.kizuna.meridian.forge.shield;

import java.util.Set;

/**
 * 一面能举的盾，一份 {@code data/meridian_forge/shield/<id>.json}。
 *
 * @param delay 举起来多少秒后才挡得住；原版盾 0.25
 * @param angle 左右各挡多少度；原版盾 90
 * @param disable 被斧子劈开后歇多久的倍数；原版盾 1
 * @param repair 修补用的物品 id
 * @param creative 进不进创造模式的战斗标签页；有背包图标才许写 true
 */
public record ShieldSpec(String id, int durability, double delay, double angle, double disable, String repair,
                         boolean creative) {
    private static final Set<String> KEYS = Set.of("id", "durability", "delay", "angle", "disable", "repair", "creative");
    private static final int MAX_DURABILITY = 10_000;
    private static final double MAX_DELAY = 2;
    private static final double HALF_TURN = 180;
    private static final double MAX_DISABLE = 4;

    public static ShieldSpec parse(JarTable.Row row) {
        row.only(KEYS);
        return new ShieldSpec(row.id(), row.whole("durability", 1, MAX_DURABILITY), row.number("delay", 0, MAX_DELAY),
                row.number("angle", 1, HALF_TURN), row.number("disable", 0, MAX_DISABLE), row.fullId("repair"),
                row.flag("creative"));
    }
}
