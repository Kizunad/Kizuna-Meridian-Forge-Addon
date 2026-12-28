package dev.kizuna.meridian.forge.mixin.client;

import dev.kizuna.meridian.forge.client.PairedArms;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 原版填完双手以后，把一手一把的兵器另一把补进空着的那只手；动画仓在这之后才取手持物。 */
@Mixin(ArmedEntityRenderState.class)
abstract class PairedHandMixin {
    @Inject(method = "extractArmedEntityRenderState", at = @At("TAIL"))
    private static void meridianForge$pair(LivingEntity entity, ArmedEntityRenderState state,
                                           ItemModelResolver resolver, float partialTick, CallbackInfo info) {
        PairedArms.fill(entity, state, resolver);
    }
}
