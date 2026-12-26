package dev.kizuna.meridian.forge.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.kizuna.meridian.forge.arms.ArmsCrossbow;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 上弦要几刻是个静态方法，盖不掉；动作、模型、生物都从这里读，改这一处就都对上。 */
@Mixin(CrossbowItem.class)
abstract class CrossbowChargeMixin {
    @ModifyReturnValue(method = "getChargeDuration", at = @At("RETURN"))
    private static int meridian_forge$ownCharge(int ticks, ItemStack stack, LivingEntity shooter) {
        return stack.getItem() instanceof ArmsCrossbow crossbow ? crossbow.chargeTicks(ticks) : ticks;
    }
}
