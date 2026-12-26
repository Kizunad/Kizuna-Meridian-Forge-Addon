package dev.kizuna.meridian.forge.worn;

import dev.kizuna.backpack3d.api.NpcEquipment;
import dev.kizuna.bs3dgear.server.armor.GearCombat;
import dev.kizuna.bs3dgear.server.armor.WornGear;
import dev.kizuna.meridian.human.fabric.HumanWornArms;
import dev.kizuna.meridian.human.fabric.HumanWornArms.Piece;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * 穿在手脚上的兵器（指虎、拳套、指套、爪、护腿靴）：物品登记在 {@code bs3d/forge/worn_arms.txtpb}，
 * 加多少伤写在 {@code data/meridian_forge/worn_arms/}，这里只告诉人体附属谁身上穿着哪几件。
 */
public final class WornArms {
    private WornArms() { }

    public static void initialize() {
        HumanWornArms.registerReader(WornArms::worn);
    }

    static List<Piece> worn(LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            return WornGear.read(player).stream()
                    .map(worn -> new Piece(worn.stack(), cost -> GearCombat.wearDown(player, worn.id(), cost)))
                    .toList();
        }
        try {
            // 生物身上的不磨，和生物手里的兵器一样。
            return NpcEquipment.worn(entity).stream().map(piece -> new Piece(piece.stack(), cost -> { })).toList();
        } catch (IllegalArgumentException unreadable) {
            // 卸掉了登记那件装备的附属，存档里的物品认不出来：BS3D 载入时已经报过，这里当它没穿，别让出拳崩服。
            return List.of();
        }
    }
}
