package dev.kizuna.meridian.forge.clienttest;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** 手里的兵器最近一次画出来时，各顶点在世界里的位置；左右手分开记。只在客户端线程用。 */
public final class HeldItemProbe {
    private static final Map<ItemDisplayContext, List<Vec3>> HELD = new EnumMap<>(ItemDisplayContext.class);

    private HeldItemProbe() { }

    public static void measure(ItemStackRenderState item, ItemDisplayContext context, PoseStack pose) {
        if (context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND && context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
            return;
        }
        var camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
        var matrix = pose.last().pose();
        var points = new ArrayList<Vec3>();
        item.visitExtents(point -> {
            var placed = matrix.transformPosition(point, new Vector3f());
            points.add(camera.add(placed.x, placed.y, placed.z));
        });
        HELD.put(context, points);
    }

    static List<Vec3> rightHand() {
        return List.copyOf(HELD.getOrDefault(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, List.of()));
    }

    static List<Vec3> leftHand() {
        return List.copyOf(HELD.getOrDefault(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, List.of()));
    }

    static void clear() {
        HELD.clear();
    }
}
