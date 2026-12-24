package dev.kizuna.meridian.forge.divine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.kizuna.meridian.forge.ForgeMod;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * 神兵身上的记号，随物品存档、同步给客户端。特效和模型只认 model，不查账。
 *
 * @param serial 神兵账上的编号，世上只有一把
 * @param model 模型 id，例如 falling_star
 */
public record DivineArm(String serial, String model) {
    private static final Codec<DivineArm> CODEC = RecordCodecBuilder.create(b -> b.group(
            Codec.STRING.fieldOf("serial").forGetter(DivineArm::serial),
            Codec.STRING.fieldOf("model").forGetter(DivineArm::model)).apply(b, DivineArm::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, DivineArm> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, DivineArm::serial, ByteBufCodecs.STRING_UTF8, DivineArm::model, DivineArm::new);
    public static final DataComponentType<DivineArm> TYPE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(ForgeMod.MOD_ID, "divine_arm"),
            DataComponentType.<DivineArm>builder().persistent(CODEC).networkSynchronized(STREAM_CODEC).build());

    public static void initialize() {
        // 载入本类就登记了组件。
    }

    /** 这件该用哪个模型 id：有记号认记号，没有的（创造模式拿的）按物品 id。 */
    public static String model(ItemStack stack) {
        var arm = stack.get(TYPE);
        return arm != null ? arm.model() : BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }
}
