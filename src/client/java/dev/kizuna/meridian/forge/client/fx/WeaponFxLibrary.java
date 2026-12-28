package dev.kizuna.meridian.forge.client.fx;

import com.google.gson.JsonParser;
import dev.kizuna.meridian.forge.divine.DivineArm;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 全部特效单，按神兵记号里的模型 id 找。读坏的、画的时候出过错的：正式包把这一件退回没有特效、警告一次；开发环境照抛。
 */
public final class WeaponFxLibrary implements ResourceManagerReloadListener {
    static final WeaponFxLibrary INSTANCE = new WeaponFxLibrary();
    private static final Logger LOG = LoggerFactory.getLogger("meridian_forge");
    private static final String FOLDER = "weapon_fx";
    private static final String SUFFIX = ".json";

    private volatile Map<Identifier, WeaponFx> sheets = Map.of();
    private final Set<Identifier> broken = new HashSet<>();

    private WeaponFxLibrary() {
        // 单例，随资源重载。
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        broken.clear();
        MountPoints.clear();
        Map<Identifier, WeaponFx> loaded = new HashMap<>();
        manager.listResources(FOLDER, file -> file.getPath().endsWith(SUFFIX)).forEach((file, resource) -> {
            String path = file.getPath();
            Identifier model = file.withPath(path.substring(FOLDER.length() + 1, path.length() - SUFFIX.length()));
            guard(model, () -> {
                try (var reader = resource.openAsReader()) {
                    loaded.put(model, WeaponFx.parse(JsonParser.parseReader(reader).getAsJsonObject()));
                } catch (IOException failure) {
                    throw new IllegalStateException("读不了 " + file, failure);
                }
            });
        });
        sheets = Map.copyOf(loaded);
    }

    static Identifier model(ItemStack stack) {
        return stack.isEmpty() ? null : Identifier.tryBuild("meridian_forge", DivineArm.model(stack));
    }

    /** 没有特效单、或这件出过错时返回 null。 */
    WeaponFx find(Identifier model) {
        return model == null || broken.contains(model) ? null : sheets.get(model);
    }

    /** 每一处用到特效单的代码都套在这里面，包括真正写顶点的回调。 */
    void guard(Identifier model, Runnable body) {
        try {
            body.run();
        } catch (RuntimeException failure) {
            if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
                throw failure;
            }
            if (broken.add(model)) {
                LOG.warn("神兵 {} 的特效出错，这一件不再显示特效，重载资源后再试", model, failure);
            }
        }
    }
}
