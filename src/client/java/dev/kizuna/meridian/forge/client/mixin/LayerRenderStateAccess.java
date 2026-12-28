package dev.kizuna.meridian.forge.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ItemStackRenderState.LayerRenderState.class)
public interface LayerRenderStateAccess {
    @Invoker("applyTransform")
    void meridianForge$applyTransform(PoseStack.Pose pose);
}
