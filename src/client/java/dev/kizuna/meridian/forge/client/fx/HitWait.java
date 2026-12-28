package dev.kizuna.meridian.forge.client.fx;

import dev.kizuna.playeranimation.animation.SwingWindow;
import java.util.List;

/**
 * 一次命中的火星和声音什么时候出。左键的伤害在点下去那一刻就结算，兵刃还要几刻才挥到，
 * 所以等主手这一下劈到正前方；功法的式结算时兵刃正在挥，不用等。
 */
final class HitWait {
    /** 出手的人此刻在播的一段剪辑。 */
    record Playing(String clip, float time, List<SwingWindow> swings) { }

    /** 播放的消息可能比伤害晚到，这么久还没看见要挥的剪辑就不等了，秒。 */
    private static final double GRACE_SECONDS = 0.1;
    /** 服务器对时、帧间插值会让时钟往回退一两刻，这么多以内照等，秒。 */
    private static final double CLOCK_SLIP_SECONDS = 0.1;
    /** 最多等这么久，秒：剪辑卡住、被放慢也不拖到打完老半天才亮。 */
    private static final double LONGEST_SECONDS = 0.4;

    private final double born;
    private String clip;
    private float arrives;

    HitWait(double born) {
        this.born = born;
    }

    /** 每帧问一次，true 就该出了。 */
    boolean due(double now, List<Playing> playing) {
        double waited = now - born;
        // 换了世界、时间被改回去：不留着。
        if (waited < -CLOCK_SLIP_SECONDS || waited >= LONGEST_SECONDS) {
            return true;
        }
        if (clip != null) {
            // 换了下一下、被打断：这一下不会再到了。
            return playing.stream().noneMatch(each -> each.clip().equals(clip) && each.time() < arrives);
        }
        for (Playing each : playing) {
            for (SwingWindow swing : each.swings()) {
                if (swing.part() != SwingWindow.Part.MAIN) {
                    continue;
                }
                // 普攻从起手就算挥击，真正劈下去的是画风痕的那一截；兵刃走到这一截的一半就在人正前方。
                float middle = (swing.trailStart() + swing.trailEnd()) / 2;
                if (swing.trails(each.time())) {
                    return true;
                }
                if (swing.trailStart() > each.time() && middle - each.time() <= LONGEST_SECONDS) {
                    clip = each.clip();
                    arrives = middle;
                    return false;
                }
            }
        }
        return waited >= GRACE_SECONDS;
    }
}
