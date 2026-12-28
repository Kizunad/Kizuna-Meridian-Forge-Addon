package dev.kizuna.meridian.forge;

import dev.kizuna.meridian.forge.arms.ArmsTable;
import dev.kizuna.meridian.forge.divine.DivineArm;
import dev.kizuna.meridian.forge.hidden.HiddenWeapons;
import dev.kizuna.meridian.forge.rules.ForgeSettings;
import dev.kizuna.meridian.forge.sheath.SheathTable;
import dev.kizuna.meridian.forge.shield.Shields;
import dev.kizuna.meridian.forge.worn.WornArms;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

/** 铸造：天材地宝的方块和料，兵器、神兵、暗器和盾。 */
public final class ForgeMod implements ModInitializer {
    public static final String MOD_ID = "meridian_forge";
    private static ForgeSettings settings;

    public static ForgeSettings settings() {
        return settings;
    }

    @Override
    public void onInitialize() {
        settings = ForgeSettings.load(FabricLoader.getInstance().getConfigDir().resolve(ForgeSettings.FILE));
        ForgeMaterials.initialize();
        RareFinds.initialize();
        DivineArm.initialize();
        // 修补料可能是天材，放在材料后面。
        ArmsTable.initialize();
        HiddenWeapons.initialize();
        Shields.initialize();
        WornArms.initialize();
        SheathTable.initialize();
    }
}
