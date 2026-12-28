package dev.kizuna.meridian.forge.client.fx;

import dev.kizuna.playeranimation.animation.SwingWindow;
import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class HitWaitTest {
    private static List<HitWait.Playing> at(String clip, float time) {
        return List.of(new HitWait.Playing(clip, time,
                List.of(new SwingWindow(0.08f, 0.18f, SwingWindow.Part.MAIN, SwingWindow.Weight.LIGHT))));
    }

    @Test
    public void waitsForTheBladeToArrive() {
        HitWait wait = new HitWait(10);
        // 伤害先到、播放后到。
        assertFalse(wait.due(10, List.of()));
        assertFalse(wait.due(10.05, at("a", 0)));
        assertFalse("起挥不算到位", wait.due(10.15, at("a", 0.1f)));
        assertTrue(wait.due(10.24, at("a", 0.19f)));
    }

    @Test
    public void plainAttackWaitsPastTheWindup() {
        // 普攻的挥击段从 0 秒起，抬手那截不算到位。
        var swing = new SwingWindow(0, 0.5f, SwingWindow.Part.MAIN, SwingWindow.Weight.LIGHT, 0.1f, 0.25f);
        HitWait wait = new HitWait(10);
        assertFalse(wait.due(10, List.of(new HitWait.Playing("attack_main", 0, List.of(swing)))));
        assertFalse(wait.due(10.1, List.of(new HitWait.Playing("attack_main", 0.1f, List.of(swing)))));
        assertTrue(wait.due(10.18, List.of(new HitWait.Playing("attack_main", 0.18f, List.of(swing)))));
    }

    @Test
    public void formsThatHitMidSwingDoNotWait() {
        assertTrue(new HitWait(10).due(10, at("form", 0.1f)));
    }

    @Test
    public void nextSwingOrInterruptionReleasesTheHit() {
        HitWait wait = new HitWait(10);
        assertFalse(wait.due(10, at("a", 0)));
        assertTrue(wait.due(10.05, at("b", 0)));
    }

    @Test
    public void neverHangs() {
        assertFalse(new HitWait(10).due(10.05, List.of()));
        assertTrue(new HitWait(10).due(10.11, List.of()));
        assertFalse("上一下的收势里没有要挥的", new HitWait(10).due(10, at("a", 0.3f)));
        HitWait slow = new HitWait(10);
        assertFalse(slow.due(10, at("a", 0)));
        assertTrue(slow.due(10.41, at("a", 0.01f)));
        assertTrue("时间被改回去", new HitWait(10).due(2, at("a", 0)));
        assertFalse("对时往回退一刻，照等", new HitWait(10).due(9.95, at("a", 0)));
    }
}
