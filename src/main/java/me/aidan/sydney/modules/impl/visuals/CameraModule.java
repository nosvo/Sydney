package me.aidan.sydney.modules.impl.visuals;

import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.TickEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.settings.impl.NumberSetting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

@RegisterModule(name = "Camera", description = "Smooths first person camera movement, makes your camera clip through walls and allows you to change the camera's distance from yourself.", category = Module.Category.VISUALS)
public class CameraModule extends Module {
    public BooleanSetting smooth = new BooleanSetting("Smooth", "Smooths first person camera movement.", true);
    public BooleanSetting clip = new BooleanSetting("Clip", "Makes your camera clip through walls.", true);
    public NumberSetting distance = new NumberSetting("Distance", "The distance of the third person camera from your character.", new BooleanSetting.Visibility(clip, true), 4.0f, -50.0f, 50.0f);

    private Vec3d position;
    private Vec3d previousPosition;
    private boolean horizontalCatchUp;
    private boolean verticalCatchUp;

    @SubscribeEvent
    public void onTick(TickEvent event) {
        if (mc.player == null) {
            resetCamera();
            return;
        }

        Vec3d current = mc.player.getPos();
        if (!smooth.getValue() || position == null || previousPosition == null) {
            previousPosition = position = current;
            return;
        }

        previousPosition = position;
        double horizontal = Math.hypot(current.x - position.x, current.z - position.z);
        double vertical = Math.abs(current.y - position.y);

        horizontalCatchUp = updateCatchUp(horizontalCatchUp, horizontal, 3.0);
        verticalCatchUp = updateCatchUp(verticalCatchUp, vertical, 3.5);

        double horizontalFraction = fraction(horizontal, horizontalCatchUp ? 5.0 : 1.0);
        double verticalFraction = verticalCatchUp ? 1.0 : fraction(vertical, 0.7);

        position = new Vec3d(
                MathHelper.lerp(horizontalFraction, position.x, current.x),
                MathHelper.lerp(verticalFraction, position.y, current.y),
                MathHelper.lerp(horizontalFraction, position.z, current.z));
    }

    @Override
    public void onDisable() {
        resetCamera();
    }

    public boolean active() {
        return isToggled() && smooth.getValue() && position != null && previousPosition != null;
    }

    public Vec3d getPosition(float partialTick) {
        return previousPosition.lerp(position, partialTick);
    }

    private boolean updateCatchUp(boolean previous, double distance, double threshold) {
        if (distance > threshold || mc.player.isGliding()) return true;

        return distance >= 0.1 && previous;
    }

    private static double fraction(double distance, double max) {
        if (distance > 64.0) return 1.0;
        if (distance < 0.001) return 0.0;

        return Math.min(max, distance) / distance;
    }

    private void resetCamera() {
        position = null;
        previousPosition = null;
        horizontalCatchUp = false;
        verticalCatchUp = false;
    }

    @Override
    public String getMetaData() {
        return clip.getValue() ? String.valueOf(distance.getValue().floatValue()) : "Vanilla";
    }
}
