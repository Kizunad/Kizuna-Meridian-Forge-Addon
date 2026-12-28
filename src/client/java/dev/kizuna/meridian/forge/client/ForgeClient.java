package dev.kizuna.meridian.forge.client;

import dev.kizuna.meridian.forge.client.fx.WeaponFxClient;
import net.fabricmc.api.ClientModInitializer;

/** 只在客户端做的登记：兵器特效从这里接。 */
public final class ForgeClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        WeaponFxClient.initializeClient();
    }
}
