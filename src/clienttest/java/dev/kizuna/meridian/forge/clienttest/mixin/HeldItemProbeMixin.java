package dev.kizuna.meridian.forge.clienttest.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kizuna.meridian.forge.clienttest.HeldItemProbe;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 记下手里那件兵器这一帧画在世界哪里，机位照它算。 */
@Mixin(ItemStackRenderState.class)
public abstract class HeldItemProbeMixin {
    @Shadow ItemDisplayContext displayContext;

    @Inject(method = "submit", at = @At("HEAD"))
    private void meridianForge$measure(PoseStack pose, SubmitNodeCollector nodes, int light, int overlay, int outline,
            CallbackInfo info) {
        HeldItemProbe.measure((ItemStackRenderState) (Object) this, displayContext, pose);
    }
}
