package dev.kizuna.meridian.forge.client;

import dev.kizuna.meridian.forge.ForgeMod;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;

/** 双钩、双斧这类一手一把的兵器，物品只有一件：副手空着时，另一把画在那只手里。只管画，不动物品栏。 */
public final class PairedArms {
    /** 一手一把的兵器；模型两只手的摆法都要写。 */
    public static final TagKey<Item> PAIRED = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(ForgeMod.MOD_ID, "paired"));

    private PairedArms() { }

    /** 副手拿着东西就只画主手那把：另一只手真有东西时不去盖它。 */
    public static void fill(LivingEntity entity, ArmedEntityRenderState state, ItemModelResolver resolver) {
        var held = entity.getMainHandItem();
        if (!held.is(PAIRED) || !entity.getOffhandItem().isEmpty()) {
            return;
        }
        boolean left = entity.getMainArm() == HumanoidArm.RIGHT;
        var slot = left ? state.leftHandItemState : state.rightHandItemState;
        // 别的附属已经往这只手里填了东西，照它的。
        if (!slot.isEmpty()) {
            return;
        }
        resolver.updateForLiving(slot, held, left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, entity);
        if (left) {
            state.leftHandItemStack = held.copy();
        } else {
            state.rightHandItemStack = held.copy();
        }
    }
}
