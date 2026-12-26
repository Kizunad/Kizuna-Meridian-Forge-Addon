package dev.kizuna.meridian.forge.clienttest.mixin;

import dev.kizuna.meridian.forge.clienttest.DivineRecording;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 录像时镜头放在剧本给的位置，镜头实体仍是本地玩家，人照样画得出来。 */
@Mixin(Camera.class)
public abstract class PortraitCameraMixin {
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void meridianForge$place(float partialTick, CallbackInfo info) {
        var view = DivineRecording.view();
        if (view != null) {
            setRotation(view.yaw(), view.pitch());
            setPosition(view.eye().x, view.eye().y, view.eye().z);
        }
    }
}
