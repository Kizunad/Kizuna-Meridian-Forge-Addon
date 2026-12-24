package dev.kizuna.meridian.forge;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.registry.StrippableBlockRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * 天材：随野外的产地出现，采一处少一处，不能合成也不能再种。
 * 建木是神树，不怕火（不进会烧的原木标签），比寻常木头难砍。
 */
public final class ForgeMaterials {
    /** 黑曜石是 50，陨铁略快一点；要钻石镐。 */
    private static final float ORE_HARDNESS = 40;
    private static final float BLAST_PROOF = 1200;
    private static final float WOOD_HARDNESS = 4;
    private static final float OLD_BARK_HARDNESS = 6;
    private static final float WOOD_RESISTANCE = 6;
    private static final float LEAVES_HARDNESS = 0.2F;
    private static final float HEART_HARDNESS = 20;
    private static final int ORE_LIGHT = 3;
    private static final int HEART_LIGHT = 7;
    private static final Map<String, Block> BLOCKS = new LinkedHashMap<>();

    public static final Block METEORIC_IRON_ORE = block("meteoric_iron_ore", Block::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.ANCIENT_DEBRIS).strength(ORE_HARDNESS, BLAST_PROOF)
                    .lightLevel(state -> ORE_LIGHT), rare("", false));
    public static final Block JIANMU_LOG = block("jianmu_log", JianmuTrunkBlock::new, wood(), plain());
    /** 树身的老皮：看着就是建木原木，砍不下料、去不了皮，也不进创造标签页。料只在枝头、蠹口和树心。 */
    public static final Block JIANMU_OLD_BARK = block("jianmu_old_bark", JianmuTrunkBlock::new,
            wood().strength(OLD_BARK_HARDNESS, WOOD_RESISTANCE), plain());
    public static final Block JIANMU_WOOD = block("jianmu_wood", JianmuTrunkBlock::new, wood(), plain());
    public static final Block STRIPPED_JIANMU_LOG = block("stripped_jianmu_log", JianmuTrunkBlock::new, wood(), plain());
    public static final Block STRIPPED_JIANMU_WOOD = block("stripped_jianmu_wood", JianmuTrunkBlock::new, wood(), plain());
    public static final Block JIANMU_PLANKS = block("jianmu_planks", Block::new, wood(), plain());
    public static final Block JIANMU_SLAB = block("jianmu_slab", SlabBlock::new, wood(), plain());
    public static final Block JIANMU_STAIRS = block("jianmu_stairs",
            properties -> new StairBlock(JIANMU_PLANKS.defaultBlockState(), properties), wood(), plain());
    public static final Block JIANMU_LEAVES = block("jianmu_leaves", JianmuLeavesBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WARPED_WART_BLOCK).strength(LEAVES_HARDNESS)
                    .sound(SoundType.AZALEA_LEAVES).noOcclusion().pushReaction(PushReaction.DESTROY)
                    .isValidSpawn((state, level, pos, type) -> false).isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false).isRedstoneConductor((state, level, pos) -> false), plain());
    public static final Block JIANMU_HEART = block("jianmu_heart", Block::new,
            wood().strength(HEART_HARDNESS, BLAST_PROOF).lightLevel(state -> HEART_LIGHT), rare("jianmu_heart", true));
    public static final Item METEORIC_IRON = item("meteoric_iron", rare("meteoric_iron", true));

    private ForgeMaterials() { }

    static void initialize() {
        StrippableBlockRegistry.registerCopyState(JIANMU_LOG, STRIPPED_JIANMU_LOG);
        StrippableBlockRegistry.registerCopyState(JIANMU_WOOD, STRIPPED_JIANMU_WOOD);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS)
                .register(output -> List.of(METEORIC_IRON_ORE, JIANMU_LOG, JIANMU_LEAVES, JIANMU_HEART).forEach(output::accept));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS)
                .register(output -> List.of(JIANMU_LOG, JIANMU_WOOD, STRIPPED_JIANMU_LOG, STRIPPED_JIANMU_WOOD,
                        JIANMU_PLANKS, JIANMU_STAIRS, JIANMU_SLAB).forEach(output::accept));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS)
                .register(output -> output.accept(METEORIC_IRON));
    }

    /** 本仓登记过的方块，按登记顺序。 */
    static Map<String, Block> blocks() {
        return Map.copyOf(BLOCKS);
    }

    private static BlockBehaviour.Properties wood() {
        // 不照抄原版木头：原版的都会被岩浆点着。
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_YELLOW).instrument(NoteBlockInstrument.BASS)
                .sound(SoundType.WOOD).strength(WOOD_HARDNESS, WOOD_RESISTANCE);
    }

    private static Item.Properties plain() {
        return new Item.Properties();
    }

    /** 稀罕的料：名字换颜色、不怕岩浆；told 的带一句说明。 */
    static Item.Properties rare(String name, boolean told) {
        var properties = new Item.Properties().rarity(Rarity.RARE).fireResistant();
        if (told) {
            properties.component(DataComponents.LORE, new ItemLore(List.of(
                    Component.translatable("item." + ForgeMod.MOD_ID + "." + name + ".lore"))));
        }
        return properties;
    }

    private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory,
                               BlockBehaviour.Properties properties, Item.Properties item) {
        var block = register(name, factory, properties, item);
        BLOCKS.put(name, block);
        return block;
    }

    static Block register(String name, Function<BlockBehaviour.Properties, Block> factory,
                          BlockBehaviour.Properties properties, Item.Properties item) {
        var id = Identifier.fromNamespaceAndPath(ForgeMod.MOD_ID, name);
        var key = ResourceKey.create(Registries.BLOCK, id);
        // 照抄远古残骸的属性里带着它的掉落表，一律换回各自的。
        var block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)
                .overrideLootTable(Optional.of(ResourceKey.create(Registries.LOOT_TABLE,
                        id.withPrefix("blocks/"))))));
        var itemKey = ResourceKey.create(Registries.ITEM, id);
        Registry.register(BuiltInRegistries.ITEM, itemKey,
                new BlockItem(block, item.setId(itemKey).useBlockDescriptionPrefix()));
        return block;
    }

    static Item item(String name, Item.Properties properties) {
        var key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(ForgeMod.MOD_ID, name));
        return Registry.register(BuiltInRegistries.ITEM, key, new Item(properties.setId(key)));
    }
}
