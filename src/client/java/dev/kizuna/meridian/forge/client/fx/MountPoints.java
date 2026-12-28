package dev.kizuna.meridian.forge.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kizuna.meridian.forge.client.mixin.ItemStackRenderStateAccess;
import dev.kizuna.meridian.forge.client.mixin.LayerRenderStateAccess;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/** 物品模型空间到挂点坐标的变换：直接用原版画这件东西时的 display 变换，模型改了自动跟着对。 */
final class MountPoints {
    private record Key(Identifier model, ItemDisplayContext context) { }

    private static final Map<Key, Matrix4f> CACHE = new HashMap<>();

    private MountPoints() {
        // 只有静态入口。
    }

    static void clear() {
        CACHE.clear();
    }

    static Matrix4f display(Identifier model, ItemStack stack, ItemDisplayContext context, LivingEntity holder) {
        return CACHE.computeIfAbsent(new Key(model, context), key -> {
            ItemStackRenderState state = new ItemStackRenderState();
            Minecraft.getInstance().getItemModelResolver().updateForLiving(state, stack, context, holder);
            PoseStack pose = new PoseStack();
            if (!state.isEmpty()) {
                ((LayerRenderStateAccess) ((ItemStackRenderStateAccess) state).meridianForge$layers()[0])
                        .meridianForge$applyTransform(pose.last());
            }
            return new Matrix4f(pose.last().pose());
        });
    }
}
