package dev.kizuna.meridian.forge.arms;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/** 弩的模型还没做好，用例先用这两把没有模型的样子；数同手弩、十矢连弩。 */
public final class SampleCrossbows implements ModInitializer {
    static final int HAND_CHARGE = 18;
    static final int MAGAZINE = 10;
    static final int SHOT_TICKS = 10;
    static Item hand;
    static Item repeating;

    @Override
    public void onInitialize() {
        hand = register("sample_hand_crossbow", new ArmsSpec.Crossbow(HAND_CHARGE, 2.4, 1, 0));
        repeating = register("sample_repeating_crossbow", new ArmsSpec.Crossbow(70, 1.9, MAGAZINE, SHOT_TICKS));
    }

    private static Item register(String name, ArmsSpec.Crossbow spec) {
        var key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("meridian_forge_gametest", name));
        return Registry.register(BuiltInRegistries.ITEM, key,
                new ArmsCrossbow(new Item.Properties().setId(key).durability(450), spec));
    }
}
