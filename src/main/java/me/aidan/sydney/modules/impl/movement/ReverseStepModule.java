package me.aidan.sydney.modules.impl.movement;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.PlayerUpdateEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.settings.impl.ModeSetting;
import me.aidan.sydney.settings.impl.NumberSetting;
import me.aidan.sydney.utils.minecraft.HoleFinder;
import me.aidan.sydney.utils.system.Timer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

@RegisterModule(name = "ReverseStep", description = "Makes it so that you fall down instantly at a specified height.", category = Module.Category.MOVEMENT)
public class ReverseStepModule extends Module {
    public ModeSetting mode = new ModeSetting("Mode", "The method that will be used to fall down instantly.", "Vanilla", new String[]{"Vanilla", "Shift"});
    public NumberSetting height = new NumberSetting("Height", "The maximum height at which instant falling will be applied to.", 3.0, 0.0, 12.0);
    public NumberSetting pulse = new NumberSetting("Pulse", "How long each timer pulse lasts.", new ModeSetting.Visibility(mode, "Shift"), 500, 100, 2000);
    public NumberSetting multiplier = new NumberSetting("Multiplier", "The timer multiplier that will be applied while pulsing.", new ModeSetting.Visibility(mode, "Shift"), 2.0f, 1.0f, 5.0f);
    public BooleanSetting holeCheck = new BooleanSetting("HoleCheck", "Only works while falling into a hole.", false);

    private final Timer pulseTimer = new Timer();
    private boolean shiftArmed;
    private boolean pulseActive = true;
    private boolean timerActive;
    private int groundedTicks;

    @Override
    public void onEnable() {
        resetShift();
    }

    @Override
    public void onDisable() {
        resetShift();
    }

    @SubscribeEvent
    public void onPlayerUpdate(PlayerUpdateEvent event) {
        if (getNull()) {
            resetShift();
            return;
        }

        if (!Sydney.SERVER_MANAGER.getSetbackTimer().hasTimeElapsed(300L) || isBlocked()) {
            resetShift();
            return;
        }

        if (holeCheck.getValue() && !isHoleBelow(height.getValue().doubleValue())) {
            resetShift();
            return;
        }

        if (isShift()) {
            if (isSpeedJumping()) {
                resetShift();
                return;
            }

            updateShift();
            return;
        }

        releaseShift();

        if (mc.player.isOnGround() && nearBlock(height.getValue().doubleValue())) {
            mc.player.setVelocity(mc.player.getVelocity().getX(), -height.getValue().doubleValue(), mc.player.getVelocity().getZ());
        }
    }

    private void updateShift() {
        if (mc.player.isOnGround()) {
            shiftArmed = true;
            groundedTicks++;
            releaseShift();

            if (groundedTicks > 3) {
                pulseTimer.reset();
                pulseActive = true;
            }

            return;
        }

        groundedTicks = 0;

        if (!shiftArmed || mc.player.getVelocity().getY() >= 0.0 || !nearBlock(height.getValue().doubleValue())) {
            releaseShift();
            return;
        }

        if (pulseTimer.hasTimeElapsed(pulse.getValue().longValue())) {
            pulseActive = !pulseActive;
            pulseTimer.reset();
        }

        if (pulseActive) {
            Sydney.WORLD_MANAGER.setTimerMultiplier(multiplier.getValue().floatValue());
            timerActive = true;
        } else {
            releaseShift();
        }
    }

    private void releaseShift() {
        if (!timerActive) return;

        Sydney.WORLD_MANAGER.setTimerMultiplier(1.0f);
        timerActive = false;
    }

    private void resetShift() {
        releaseShift();

        shiftArmed = false;
        pulseActive = true;
        groundedTicks = 0;
        pulseTimer.reset();
    }

    private boolean isShift() {
        return mode.getValue().equalsIgnoreCase("Shift");
    }

    private boolean isSpeedJumping() {
        SpeedModule speedModule = Sydney.MODULE_MANAGER.getModule(SpeedModule.class);
        if (speedModule == null || !speedModule.isToggled()) return false;

        return !speedModule.mode.getValue().equalsIgnoreCase("Vanilla");
    }

    private boolean isBlocked() {
        return mc.player.isRiding() || mc.player.isGliding() || mc.player.isHoldingOntoLadder() || mc.player.isInLava() || mc.player.isTouchingWater() || mc.player.input.playerInput.jump() || mc.player.input.playerInput.sneak();
    }

    @Override
    public String getMetaData() {
        return String.valueOf(height.getValue().floatValue());
    }

    private boolean isHoleBelow(double height) {
        Vec3d start = new Vec3d(mc.player.getX(), mc.player.getY() + 0.1, mc.player.getZ());
        Vec3d end = new Vec3d(mc.player.getX(), mc.player.getY() - height - 0.5, mc.player.getZ());
        BlockHitResult result = mc.world.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));

        if (result.getType() != HitResult.Type.BLOCK) return false;

        BlockPos landingPos = BlockPos.ofFloored(mc.player.getX(), result.getPos().getY(), mc.player.getZ());
        return HoleFinder.getHole(landingPos) != null;
    }

    private boolean nearBlock(double height) {
        for (double i = 0; i < height + 0.5; i += 0.01) {
            if (!mc.world.isSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(0, -i, 0))) return true;
        }

        return false;
    }
}
