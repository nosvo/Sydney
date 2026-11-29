package me.aidan.sydney.utils.minecraft;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class CrystalMath {
    private CrystalMath() {}

    public static final long NANOS_PER_MILLI = 1_000_000L;
    public static final long NANOS_PER_TICK = 50_000_000L;

    public static long collisionWindow(int latencyMillis) {
        return Math.max(Math.max(0L, latencyMillis) * 8L, 4000L) * NANOS_PER_MILLI;
    }

    public static double square(double value) {
        return value * value;
    }

    public static float wrap(float degrees) {
        degrees %= 360;
        if (degrees >= 180) degrees -= 360;
        if (degrees < -180) degrees += 360;
        return degrees;
    }

    public static float stepYaw(float current, float target, float threshold) {
        float delta = wrap(target - current);
        return current + Math.max(-threshold, Math.min(threshold, delta));
    }

    public static float[] rotations(Vec3d eye, Vec3d target) {
        Vec3d delta = target.subtract(eye);
        return new float[]{
                (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90,
                (float) -Math.toDegrees(Math.atan2(delta.y, Math.sqrt(delta.x * delta.x + delta.z * delta.z)))
        };
    }

    public static Vec3d viewVector(float pitch, float yaw) {
        float p = pitch * 0.017453292f, y = -yaw * 0.017453292f;
        float cy = MathHelper.cos(y), sy = MathHelper.sin(y), cp = MathHelper.cos(p), sp = MathHelper.sin(p);
        return new Vec3d(sy * cp, -sp, cy * cp);
    }

    public static Box crystalBox(double x, double y, double z) {
        return new Box(x - 1, y, z - 1, x + 1, y + 2, z + 1);
    }

    public static Box entitySearchBox(Vec3d center, float radius) {
        return new Box(Math.floor(center.x - radius), Math.floor(center.y - radius), Math.floor(center.z - radius),
                Math.floor(center.x + radius) + 1, Math.floor(center.y + radius) + 1, Math.floor(center.z + radius) + 1);
    }

    public static double rawExplosionDamage(double distance, double exposure) {
        double normalized = distance / 12.0;
        if (normalized > 1) return 0;
        double impact = (1 - normalized) * exposure;
        return (int) ((impact * impact + impact) * .5 * 7 * 12 + 1);
    }

    public static String damageText(double damage) {
        return Double.toString((double) Math.round(damage * 100) / 100);
    }

    public static boolean safeSelfDamage(double health, double damage, double maximum) {
        return Double.isFinite(damage) && (maximum <= 0 || damage <= maximum) && health - damage > 1;
    }
}
