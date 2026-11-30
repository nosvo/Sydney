package me.aidan.sydney.utils.graphics;

import me.aidan.sydney.utils.IMinecraft;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;

public class ScalingUtils implements IMinecraft {
    private static final float BASE_SCALE = 0.0245f;
    private static final float MAX_SCALE = BASE_SCALE * 2.0f;
    private static final float DYNAMIC_OFFSET = 0.0018f;
    private static final float DYNAMIC_FACTOR = 0.003f;
    private static final float REFERENCE_FOV = 70.0f;
    private static final float FAR_GROWTH = 0.4f;

    private static volatile float fov = REFERENCE_FOV;

    public static void setFov(float value) {
        if (value > 1.0f && value < 179.0f) fov = value;
    }

    public static float getFov() {
        return fov;
    }

    public static float getScaling(Vec3d position, boolean dynamic) {
        if (!dynamic) return BASE_SCALE;

        Camera camera = mc.getEntityRenderDispatcher().camera;
        Vec3d offset = position.subtract(camera.getPos());

        double yaw = Math.toRadians(camera.getYaw());
        double pitch = Math.toRadians(camera.getPitch());
        Vec3d forward = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));

        double depth = offset.dotProduct(forward);
        if (depth < 0.001) depth = offset.length();

        return getScaling(depth, true);
    }

    public static float getScaling(double distance, boolean dynamic) {
        if (!dynamic) return BASE_SCALE;

        float fovFactor = getFovFactor();
        float scaling = (DYNAMIC_OFFSET + DYNAMIC_FACTOR * (float) distance) * fovFactor;
        if (scaling <= MAX_SCALE) return Math.max(BASE_SCALE, scaling);

        float capDistance = Math.max(0.1f, (MAX_SCALE / fovFactor - DYNAMIC_OFFSET) / DYNAMIC_FACTOR);
        return MAX_SCALE * (float) Math.pow(distance / capDistance, FAR_GROWTH);
    }

    private static float getFovFactor() {
        return (float) (Math.tan(Math.toRadians(fov) / 2.0) / Math.tan(Math.toRadians(REFERENCE_FOV) / 2.0));
    }
}