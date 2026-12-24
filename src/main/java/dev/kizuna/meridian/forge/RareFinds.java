package dev.kizuna.meridian.forge;

import java.util.List;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** 另几样天材：雷击木、龙骨、灵泉、灵芝。都长在各自的产地，采了不再生，只有灵泉会慢慢回满。 */
public final class RareFinds {
    private static final float WOOD_HARDNESS = 3;
    private static final float WOOD_RESISTANCE = 5;
    private static final float BONE_HARDNESS = 12;
    private static final float BONE_RESISTANCE = 20;
    /** 泉眼挖不走，也炸不掉。 */
    private static final float UNBREAKABLE = -1;
    private static final float UNBLASTABLE = 3_600_000;
    private static final int SPRING_LIGHT = 3;
    private static final int WATER_STACK = 16;

    /** 已经烧焦了，岩浆点不着。 */
    public static final Block LIGHTNING_LOG = ForgeMaterials.register("lightning_log", RotatedPillarBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASS)
                    .sound(SoundType.WOOD).strength(WOOD_HARDNESS, WOOD_RESISTANCE), ForgeMaterials.rare("lightning_log", true));
    public static final Block DRAGON_BONE_BLOCK = ForgeMaterials.register("dragon_bone_block", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).instrument(NoteBlockInstrument.XYLOPHONE)
                    .requiresCorrectToolForDrops().sound(SoundType.BONE_BLOCK).strength(BONE_HARDNESS, BONE_RESISTANCE),
            ForgeMaterials.rare("", false));
    public static final Block SPIRIT_SPRING = ForgeMaterials.register("spirit_spring", SpiritSpringBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WATER).sound(SoundType.STONE).noLootTable()
                    .strength(UNBREAKABLE, UNBLASTABLE).pushReaction(PushReaction.BLOCK).lightLevel(state -> SPRING_LIGHT)
                    .isValidSpawn((state, level, pos, type) -> false), ForgeMaterials.rare("", false));
    public static final Block LINGZHI_PLANT = ForgeMaterials.register("lingzhi_plant", LingzhiBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).noCollision().instabreak()
                    .sound(SoundType.FUNGUS).pushReaction(PushReaction.DESTROY), ForgeMaterials.rare("", false));
    public static final Item DRAGON_BONE = ForgeMaterials.item("dragon_bone", ForgeMaterials.rare("dragon_bone", true));
    public static final Item LINGZHI = ForgeMaterials.item("lingzhi", ForgeMaterials.rare("lingzhi", true));
    public static final Item SPIRIT_SPRING_WATER = ForgeMaterials.item("spirit_spring_water",
            ForgeMaterials.rare("spirit_spring_water", true).stacksTo(WATER_STACK).craftRemainder(Items.GLASS_BOTTLE));

    private RareFinds() { }

    static void initialize() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS)
                .register(output -> List.of(LIGHTNING_LOG, DRAGON_BONE_BLOCK, SPIRIT_SPRING, LINGZHI_PLANT).forEach(output::accept));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS)
                .register(output -> List.of(DRAGON_BONE, LINGZHI, SPIRIT_SPRING_WATER).forEach(output::accept));
    }
}
