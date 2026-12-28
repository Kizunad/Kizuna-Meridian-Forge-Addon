package dev.kizuna.meridian.forge.client.fx;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 设置里的「神兵特效」：全开、减弱（只留拖尾和命中）、关。只记在本机，改了立刻生效。 */
public enum WeaponFxLevel {
    FULL, REDUCED, OFF;

    private static final Logger LOG = LoggerFactory.getLogger("meridian_forge");
    private static final String FILE = "meridian-forge-client.properties";
    private static final String KEY = "weapon_effects";
    private static volatile WeaponFxLevel current = FULL;

    public static WeaponFxLevel current() {
        return current;
    }

    /** 客户端启动时读一次。读不了、认不出都按全开，不拦着进游戏。 */
    static void load() {
        Path file = file();
        if (!Files.exists(file)) {
            return;
        }
        Properties saved = new Properties();
        try (var input = Files.newInputStream(file)) {
            saved.load(input);
            current = parse(saved.getProperty(KEY));
        } catch (IOException | IllegalArgumentException failure) {
            LOG.warn("神兵特效的设置读不了，按全开处理：{}", file, failure);
        }
    }

    /** 换一档并存盘；存不进去只记日志，这次游戏里照样生效。 */
    public static void choose(WeaponFxLevel level) {
        current = level;
        Properties saved = new Properties();
        saved.setProperty(KEY, level.id());
        Path file = file();
        try {
            Files.createDirectories(file.getParent());
            try (var output = Files.newOutputStream(file)) {
                saved.store(output, "full / reduced / off");
            }
        } catch (IOException failure) {
            LOG.warn("神兵特效的设置存不进去：{}", file, failure);
        }
    }

    /** 没写算全开，写了认不出的抛 IllegalArgumentException。 */
    static WeaponFxLevel parse(String text) {
        return text == null ? FULL : valueOf(text.trim().toUpperCase(Locale.ROOT));
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public WeaponFxLevel next() {
        return values()[(ordinal() + 1) % values().length];
    }

    /** 拿着、出鞘、收鞘、地上。 */
    public boolean ambient() {
        return this == FULL;
    }

    /** 拖尾、命中。 */
    public boolean combat() {
        return this != OFF;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE);
    }
}
