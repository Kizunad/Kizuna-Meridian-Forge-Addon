package dev.kizuna.meridian.forge.hidden;

import dev.kizuna.meridian.forge.ForgeMod;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemLore;

/** 暗器的物品，在这里只是普通物品；怎么瞄、怎么发由 Hidden-Weapons 附属管，它按这些 id 认；袖箭筒和镖囊是挂件，也在那边登记。 */
public final class HiddenWeapons {
    private static final int BUNDLE = 32;
    private static final int DARTS = 16;
    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();

    private HiddenWeapons() { }

    public static void initialize() {
        register("sleeve_bolt", BUNDLE);
        register("plum_dart", DARTS);
        register("iron_lotus_seed", BUNDLE);
        register("locust_stone", BUNDLE);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT)
                .register(output -> ITEMS.values().forEach(output::accept));
    }

    /** 登记过的暗器，id → 物品。 */
    public static Map<String, Item> items() {
        return Collections.unmodifiableMap(ITEMS);
    }

    private static void register(String id, int stack) {
        var key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(ForgeMod.MOD_ID, id));
        var lore = new ItemLore(List.of(Component.translatable("item." + ForgeMod.MOD_ID + "." + id + ".lore")));
        ITEMS.put(id, Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key)
                .stacksTo(stack).component(DataComponents.LORE, lore))));
    }
}
