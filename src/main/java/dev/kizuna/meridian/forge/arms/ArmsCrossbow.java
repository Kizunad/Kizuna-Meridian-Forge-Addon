package dev.kizuna.meridian.forge.arms;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.level.Level;

/**
 * 登记表里的弩：按住上弦、再按一下射出，同原版。上弦快慢、矢飞多快、一匣几矢看登记数据；
 * 匣弩上一次弦装满一匣，之后一下一矢，射空了再装。
 */
public final class ArmsCrossbow extends CrossbowItem {
    /** 原版玩家用弩的矢速，格每刻；调用方给的力道都以它为准。 */
    private static final float VANILLA_ARROW_SPEED = 3.15F;
    private static final float VANILLA_CHARGE_TICKS = 25;
    private final ArmsSpec.Crossbow spec;

    ArmsCrossbow(Properties properties, ArmsSpec.Crossbow spec) {
        super(properties);
        this.spec = spec;
    }

    /** 原版算出来的上弦刻数（含快速装填）换成这把弩的。 */
    public int chargeTicks(int vanillaTicks) {
        return Math.max(1, Math.round(vanillaTicks * spec.chargeTicks() / VANILLA_CHARGE_TICKS));
    }

    @Override
    public Predicate<ItemStack> getSupportedHeldProjectiles() {
        // 矢匣里放不进烟花。
        return spec.magazine() > 1 ? ARROW_ONLY : super.getSupportedHeldProjectiles();
    }

    @Override
    public void onUseTick(Level level, LivingEntity shooter, ItemStack stack, int remaining) {
        boolean wasCharged = isCharged(stack);
        super.onUseTick(level, shooter, stack, remaining);
        if (spec.magazine() > 1 && !level.isClientSide() && !wasCharged && isCharged(stack)) {
            fill(shooter, stack);
        }
    }

    /** 原版刚装上头一矢，接着把匣装满；矢不够就有几矢装几矢。 */
    private void fill(LivingEntity shooter, ItemStack stack) {
        var loaded = new ArrayList<ItemStack>();
        loaded.add(charged(stack).getFirst());
        while (loaded.size() < spec.magazine()) {
            var ammunition = shooter.getProjectile(stack);
            var drawn = ammunition.isEmpty() ? List.<ItemStack>of() : draw(stack, ammunition, shooter);
            if (drawn.isEmpty()) {
                break;
            }
            // 多重射击会多给几支虚的，匣里只收真的那支。
            loaded.add(drawn.getFirst());
        }
        stack.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(loaded));
    }

    @Override
    public void performShooting(Level level, LivingEntity shooter, InteractionHand hand, ItemStack stack, float power,
                                float inaccuracy, LivingEntity target) {
        if (level.isClientSide()) {
            return;
        }
        float ownPower = power * (float) (spec.arrowSpeed() / VANILLA_ARROW_SPEED);
        var loaded = charged(stack);
        if (spec.magazine() == 1 || loaded.isEmpty()) {
            super.performShooting(level, shooter, hand, stack, ownPower, inaccuracy, target);
            return;
        }
        stack.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(loaded.subList(0, 1)));
        if (shooter instanceof Player player) {
            player.getCooldowns().addCooldown(stack, spec.shotTicks());
        }
        super.performShooting(level, shooter, hand, stack, ownPower, inaccuracy, target);
        // 射这一下弩可能正好用坏了。
        if (loaded.size() > 1 && !stack.isEmpty()) {
            stack.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(loaded.subList(1, loaded.size())));
        }
    }

    private static List<ItemStack> charged(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY).itemCopies();
    }
}
