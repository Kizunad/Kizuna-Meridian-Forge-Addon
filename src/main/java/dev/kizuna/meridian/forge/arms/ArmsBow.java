package dev.kizuna.meridian.forge.arms;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 登记表里的弓：拉弓、放箭同原版，只把箭的基础伤害乘上这把弓的倍数；附魔照旧在命中时另算。 */
final class ArmsBow extends BowItem {
    /** 原版箭的基础伤害；箭上没有公开的读法，刚造出来的箭都是这个数。 */
    private static final double ARROW_BASE_DAMAGE = 2;
    private final double arrowPower;

    ArmsBow(Properties properties, double arrowPower) {
        super(properties);
        this.arrowPower = arrowPower;
    }

    @Override
    protected Projectile createProjectile(Level level, LivingEntity shooter, ItemStack weapon, ItemStack ammunition,
                                          boolean critical) {
        var projectile = super.createProjectile(level, shooter, weapon, ammunition, critical);
        if (arrowPower != 1 && projectile instanceof AbstractArrow arrow) {
            arrow.setBaseDamage(ARROW_BASE_DAMAGE * arrowPower);
        }
        return projectile;
    }
}
