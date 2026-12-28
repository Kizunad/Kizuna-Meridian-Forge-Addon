package dev.kizuna.meridian.forge.arms;

import dev.kizuna.meridian.forge.ForgeMod;
import dev.kizuna.meridian.technique.fabric.world.TechniqueWeaponReach;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.Weapon;

/**
 * 按 {@code data/meridian_forge/arms/*.json} 登记兵器，一件一份。登记物品时数据包还没读，
 * 所以从模组自己的 JAR 里直接读，/reload 不生效。
 */
public final class ArmsTable {
    private static final String DIRECTORY = "data/" + ForgeMod.MOD_ID + "/arms";
    private static final String JSON_SUFFIX = ".json";
    private static final int WEAR_PER_HIT = 1;
    private static final Map<String, ArmsSpec> SPECS = new LinkedHashMap<>();
    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();

    private ArmsTable() { }

    public static void initialize() {
        read().forEach(spec -> {
            SPECS.put(spec.id(), spec);
            ITEMS.put(spec.id(), register(spec));
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(output -> SPECS.values().stream()
                .filter(ArmsSpec::creative).forEach(spec -> output.accept(ITEMS.get(spec.id()))));
    }

    /** 登记过的兵器，id → 物品，按文件名排序。 */
    public static Map<String, Item> items() {
        return Collections.unmodifiableMap(ITEMS);
    }

    /** 登记数据，id → 数据。 */
    public static Map<String, ArmsSpec> specs() {
        return Collections.unmodifiableMap(SPECS);
    }

    private static List<ArmsSpec> read() {
        Path directory = FabricLoader.getInstance().getModContainer(ForgeMod.MOD_ID).orElseThrow().findPath(DIRECTORY)
                .orElseThrow(() -> new IllegalStateException("JAR 里没有 " + DIRECTORY));
        try (var files = Files.list(directory)) {
            return files.filter(file -> file.getFileName().toString().endsWith(JSON_SUFFIX))
                    .map(ArmsTable::parse).sorted(Comparator.comparing(ArmsSpec::id)).toList();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static ArmsSpec parse(Path file) {
        try {
            return ArmsSpec.parse(file.getFileName().toString(), Files.readString(file));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static Item register(ArmsSpec spec) {
        var key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(ForgeMod.MOD_ID, spec.id()));
        var lore = new ItemLore(List.of(Component.translatable("item." + ForgeMod.MOD_ID + "." + spec.id() + ".lore")));
        var properties = repairable(handled(new Item.Properties().setId(key), spec), spec.repair())
                .component(DataComponents.LORE, lore);
        if (spec.divine()) {
            properties = properties.rarity(Rarity.EPIC).fireResistant();
        }
        return Registry.register(BuiltInRegistries.ITEM, key, switch (spec.kind().handling()) {
            case BOW -> new ArmsBow(properties, spec.arrowPower());
            case CROSSBOW -> new ArmsCrossbow(properties, spec.crossbow());
            // 原版铲的构造里自己写面板、耐久、挖掘和修补料。
            case SPADE -> new ShovelItem(material(spec, 0), spec.damageModifier(), spec.speedModifier(), properties);
            case BLADE, THRUST, BLUNT -> new Item(properties);
        });
    }

    private static Item.Properties handled(Item.Properties properties, ArmsSpec spec) {
        return switch (spec.kind().handling()) {
            case BLADE -> properties.sword(material(spec, 0), spec.damageModifier(), spec.speedModifier())
                    .component(DataComponents.ATTACK_RANGE, TechniqueWeaponReach.swing(spec.length()));
            // 平端冲刺那几个数同原版铁矛；挥一下的秒数由攻速定，伤害写在材质的加成里，刺多远按自己的长度。
            case THRUST -> properties.spear(material(spec, spec.damageModifier()), (float) (1 / spec.attackSpeed()),
                    0.95F, 0.6F, 2.5F, 11.0F, 6.75F, 5.1F, 11.25F, 4.6F)
                    .component(DataComponents.ATTACK_RANGE, TechniqueWeaponReach.thrust(spec.length()));
            case BLUNT -> properties.durability(spec.durability()).enchantable(ToolMaterial.IRON.enchantmentValue())
                    .attributes(attributes(spec)).component(DataComponents.WEAPON, new Weapon(WEAR_PER_HIT))
                    .component(DataComponents.ATTACK_RANGE, TechniqueWeaponReach.swing(spec.length()));
            // 面板、耐久由原版铲的构造写。
            case SPADE -> properties.component(DataComponents.ATTACK_RANGE, TechniqueWeaponReach.swing(spec.length()));
            case BOW, CROSSBOW -> properties.durability(spec.durability()).enchantable(ToolMaterial.IRON.enchantmentValue());
        };
    }

    /** 挖掘和附魔能力同铁；修补料随后由 {@link #repairable} 换成自己的。 */
    private static ToolMaterial material(ArmsSpec spec, float damageBonus) {
        return new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, spec.durability(), ToolMaterial.IRON.speed(), damageBonus,
                ToolMaterial.IRON.enchantmentValue(), spec.kind() == ArmsSpec.Kind.SPADE
                        ? TagKey.create(Registries.ITEM, Identifier.parse(spec.repair().substring(1))) : ItemTags.IRON_TOOL_MATERIALS);
    }

    private static ItemAttributeModifiers attributes(ArmsSpec spec) {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, spec.damageModifier(),
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, spec.speedModifier(),
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build();
    }

    private static Item.Properties repairable(Item.Properties properties, String repair) {
        if (repair.startsWith("#")) {
            return properties.repairable(TagKey.create(Registries.ITEM, Identifier.parse(repair.substring(1))));
        }
        var id = Identifier.parse(repair);
        return properties.repairable(BuiltInRegistries.ITEM.getOptional(id)
                .orElseThrow(() -> new IllegalStateException("修补料还没登记：" + id)));
    }
}
