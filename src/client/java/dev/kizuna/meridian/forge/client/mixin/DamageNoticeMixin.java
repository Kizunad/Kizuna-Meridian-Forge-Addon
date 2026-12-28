package dev.kizuna.meridian.forge.client.mixin;

import dev.kizuna.meridian.forge.client.fx.WeaponFxClient;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 原版的伤害通知本来就发给附近所有人，命中特效从这里来，不另发包。 */
@Mixin(ClientPacketListener.class)
public abstract class DamageNoticeMixin {
    @Inject(method = "handleDamageEvent", at = @At("TAIL"))
    private void meridianForge$hit(ClientboundDamageEventPacket packet, CallbackInfo callback) {
        // TAIL 已在客户端主线程：先跑过 ensureRunningOnSameThread。
        WeaponFxClient.struck(packet);
    }
}
