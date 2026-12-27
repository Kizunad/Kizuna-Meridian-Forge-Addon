package dev.kizuna.meridian.forge.arms;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/** 从手持模型量兵器有多长：每个方块的八个角按第三人称右手的显示变换摆好，对着拳心量。单位米，十六像素一米。 */
final class HeldModel {
    private static final double PIXELS = 16;
    private static final double CENTER = 8;
    /** 拳心在手持坐标里的位置；杆身顺着 y 轴，朝前是正。 */
    private static final double[] FIST = {0, -2, 1.5};
    private static final int CORNERS = 8;
    private static final String AXES = "xyz";

    /** @param tip 拳心到最远那个尖；@param total 首尾全长 */
    record Size(double tip, double total) { }

    private HeldModel() { }

    static Size measure(JsonObject model) {
        var display = model.getAsJsonObject("display").getAsJsonObject("thirdperson_righthand");
        double tip = 0;
        double front = Double.NEGATIVE_INFINITY;
        double back = Double.POSITIVE_INFINITY;
        for (var element : model.getAsJsonArray("elements")) {
            for (int corner = 0; corner < CORNERS; corner++) {
                double[] point = held(corner(element.getAsJsonObject(), corner), display);
                front = Math.max(front, point[1]);
                back = Math.min(back, point[1]);
                if (point[1] > FIST[1]) {
                    tip = Math.max(tip, Math.hypot(Math.hypot(point[0] - FIST[0], point[1] - FIST[1]), point[2] - FIST[2]));
                }
            }
        }
        return new Size(tip / PIXELS, (front - back) / PIXELS);
    }

    private static double[] corner(JsonObject element, int corner) {
        double[] point = new double[AXES.length()];
        for (int axis = 0; axis < point.length; axis++) {
            point[axis] = element.getAsJsonArray((corner >> axis & 1) == 0 ? "from" : "to").get(axis).getAsDouble();
        }
        if (!element.has("rotation")) {
            return point;
        }
        // 斜着的方块绕自己的轴心转：写一个轴加角度，或者三个轴依次转。
        var rotation = element.getAsJsonObject("rotation");
        double[] origin = vector(rotation.getAsJsonArray("origin"));
        for (int axis = 0; axis < point.length; axis++) {
            point[axis] -= origin[axis];
        }
        for (int axis = 0; axis < point.length; axis++) {
            String name = AXES.substring(axis, axis + 1);
            if (rotation.has(name)) {
                turn(point, axis, rotation.get(name).getAsDouble());
            } else if (rotation.has("axis") && rotation.get("axis").getAsString().equals(name)) {
                turn(point, axis, rotation.get("angle").getAsDouble());
            }
        }
        for (int axis = 0; axis < point.length; axis++) {
            point[axis] += origin[axis];
        }
        return point;
    }

    private static double[] held(double[] point, JsonObject display) {
        // 先缩放，再依次绕 z、y、x 转，最后平移，同原版。
        for (int axis = 0; axis < point.length; axis++) {
            point[axis] = (point[axis] - CENTER) * (display.has("scale") ? display.getAsJsonArray("scale").get(axis).getAsDouble() : 1);
        }
        if (display.has("rotation")) {
            double[] rotation = vector(display.getAsJsonArray("rotation"));
            for (int axis = point.length - 1; axis >= 0; axis--) {
                turn(point, axis, rotation[axis]);
            }
        }
        if (display.has("translation")) {
            double[] translation = vector(display.getAsJsonArray("translation"));
            for (int axis = 0; axis < point.length; axis++) {
                point[axis] += translation[axis];
            }
        }
        return point;
    }

    private static void turn(double[] point, int axis, double degrees) {
        int first = (axis + 1) % point.length;
        int second = (axis + 2) % point.length;
        double cos = Math.cos(Math.toRadians(degrees));
        double sin = Math.sin(Math.toRadians(degrees));
        double kept = point[first] * cos - point[second] * sin;
        point[second] = point[first] * sin + point[second] * cos;
        point[first] = kept;
    }

    private static double[] vector(JsonArray array) {
        return new double[] {array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble()};
    }
}
