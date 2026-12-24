package dev.kizuna.meridian.forge.shield;

import dev.kizuna.meridian.forge.ForgeMod;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.ItemLore;

/** 按 {@code data/meridian_forge/shield/*.json} 登记盾；举起和格挡走原版的格挡组件。 */
public final class Shields {
    private static final String TABLE = "shield";
    /** 挡一下掉多少耐久，照原版盾：伤害不到 3 不掉，往上每点掉一格，另加一格。 */
    private static final BlocksAttacks.ItemDamageFunction WEAR = new BlocksAttacks.ItemDamageFunction(3, 1, 1);
    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();
    private static final Map<String, ShieldSpec> SPECS = new LinkedHashMap<>();

    private Shields() { }

    public static void initialize() {
        JarTable.read(TABLE, ShieldSpec::parse).forEach(spec -> {
            SPECS.put(spec.id(), spec);
            ITEMS.put(spec.id(), register(spec));
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(output -> SPECS.values().stream()
                .filter(ShieldSpec::creative).forEach(spec -> output.accept(ITEMS.get(spec.id()))));
    }

    /** 登记过的盾，id → 物品，按文件名排序。 */
    public static Map<String, Item> items() {
        return Collections.unmodifiableMap(ITEMS);
    }

    private static Item register(ShieldSpec spec) {
        var key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(ForgeMod.MOD_ID, spec.id()));
        var repair = Identifier.parse(spec.repair());
        var lore = new ItemLore(List.of(Component.translatable("item." + ForgeMod.MOD_ID + "." + spec.id() + ".lore")));
        // 用 ShieldItem：第一人称举起时原版只给盾留出自己的摆法，别的格挡物品会被摆成横剑。
        return Registry.register(BuiltInRegistries.ITEM, key, new ShieldItem(new Item.Properties().setId(key)
                .durability(spec.durability())
                .repairable(BuiltInRegistries.ITEM.getOptional(repair)
                        .orElseThrow(() -> new IllegalStateException("修补料还没登记：" + repair)))
                .equippableUnswappable(EquipmentSlot.OFFHAND)
                .component(DataComponents.LORE, lore)
                .component(DataComponents.BREAK_SOUND, SoundEvents.SHIELD_BREAK)
                .delayedComponent(DataComponents.BLOCKS_ATTACKS, registries -> new BlocksAttacks((float) spec.delay(),
                        (float) spec.disable(),
                        List.of(new BlocksAttacks.DamageReduction((float) spec.angle(), Optional.empty(), 0, 1)), WEAR,
                        Optional.of(registries.getOrThrow(DamageTypeTags.BYPASSES_SHIELD)),
                        Optional.of(SoundEvents.SHIELD_BLOCK), Optional.of(SoundEvents.SHIELD_BREAK)))));
    }
}
