package dev.kizuna.meridian.forge.client.settings;

import dev.kizuna.meridian.forge.client.fx.WeaponFxLevel;
import dev.kizuna.meridian.ui.api.settings.SettingsPageCatalog;
import dev.kizuna.meridian.ui.api.settings.SettingsPageContext;
import dev.kizuna.meridian.ui.api.settings.SettingsPageProvider;
import dev.kizuna.meridian.ui.api.settings.SettingsPageSession;
import dev.kizuna.meridian.ui.api.settings.SettingsRegistration;
import dev.kizuna.meridian.ui.client.settings.SettingsWidgets;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** 设置里的「神兵特效」页：一个按钮轮换三档，点一下就生效并存盘，没有草稿。 */
public final class WeaponFxSettingsPage implements SettingsRegistration, SettingsPageProvider {
    static final String LEVEL_ID = "weapon-fx-level";
    private static final String KEY = "meridian_forge.settings.weapon_fx.";
    /** 排在要害图标页之后。 */
    private static final int ORDER = 30;

    @Override
    public void register(SettingsPageCatalog catalog) {
        catalog.register(this);
    }

    @Override
    public Identifier id() {
        return Identifier.fromNamespaceAndPath("meridian_forge", "weapon_fx");
    }

    @Override
    public Component title() {
        return Component.translatable(KEY + "title");
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public SettingsPageSession create(SettingsPageContext context) {
        return new Session(context);
    }

    private static final class Session implements SettingsPageSession {
        private final FlowLayout root = UIContainers.verticalFlow(Sizing.fill(SettingsWidgets.FULL), Sizing.content());
        private final ButtonComponent level;

        Session(SettingsPageContext context) {
            root.gap(SettingsWidgets.GAP);
            level = SettingsWidgets.button(context.runtime(), "", () -> {
                WeaponFxLevel.choose(WeaponFxLevel.current().next());
                refresh();
            });
            level.id(LEVEL_ID);
            root.child(level);
            refresh();
        }

        private void refresh() {
            String now = WeaponFxLevel.current().id();
            level.setMessage(Component.translatable(KEY + "option", Component.translatable(KEY + now)));
            level.tooltip(Component.translatable(KEY + now + ".hint"));
        }

        @Override
        public UIComponent component() {
            return root;
        }

        @Override
        public boolean dirty() {
            return false;
        }

        @Override
        public void close() {
            // 没有预览和持续输入要释放。
        }
    }
}
