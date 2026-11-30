package me.aidan.sydney.modules.impl.movement;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.PlayerMoveEvent;
import me.aidan.sydney.events.impl.PlayerUpdateEvent;
import me.aidan.sydney.events.impl.TickEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.settings.impl.ModeSetting;
import me.aidan.sydney.settings.impl.NumberSetting;
import me.aidan.sydney.utils.minecraft.HoleUtils;
import me.aidan.sydney.utils.minecraft.MovementUtils;
import me.aidan.sydney.utils.system.Timer;
import net.minecraft.block.BedBlock;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.shape.VoxelShape;

@RegisterModule(name = "ReverseStep", description = "Accelerates your descent to enter holes faster.", category = Module.Category.MOVEMENT)
public class ReverseStepModule extends Module {
    public ModeSetting mode = new ModeSetting("Mode", "The falling method to use.", "Plain", new String[]{"Plain", "Strict", "Instant"});
    public NumberSetting height = new NumberSetting("Height", "The maximum distance to scan below you.", 2.0, 1.0, 15.0);
    public NumberSetting speed = new NumberSetting("Speed", "The downward velocity used in Plain mode.", new ModeSetting.Visibility(mode, "Plain"), 1.0, 0.0, 5.0);
    public BooleanSetting stopInLiquids = new BooleanSetting("StopInLiquids", "Disables the module while touching liquid.", true);
    public BooleanSetting onlyHole = new BooleanSetting("OnlyHole", "Only accelerates when a hole is below you.", false);
    public BooleanSetting safeDisable = new BooleanSetting("SafeDisable", "Disables after reaching a hole.", false);

    private final Timer strictPulseTimer = new Timer();
    private boolean strictTimerArmed;
    private boolean strictTimerPulse = true;
    private boolean holeBelow;
    private boolean acceleratingFall;
    private boolean hasFastFallen;
    private boolean steppedThisTick;
    private int groundedTicks;
    private double groundDistance;
    private double collisionBlockYOffset;
    private double previousY;

    @Override
    public void onEnable() {
        strictTimerArmed = false;
        strictTimerPulse = true;
        holeBelow = false;
        acceleratingFall = false;
        hasFastFallen = false;
        steppedThisTick = false;
        groundedTicks = 0;
        groundDistance = 0.0;
        collisionBlockYOffset = 0.0;
        strictPulseTimer.reset();
        if (mc.player != null) previousY = mc.player.getY();
    }

    @Override
    public void onDisable() {
        Sydney.WORLD_MANAGER.releaseTimerMultiplier(this);
        acceleratingFall = false;
        hasFastFallen = false;
        strictTimerArmed = false;
    }

    @SubscribeEvent
    public void onPlayerUpdate(PlayerUpdateEvent event) {
        if (getNull()) return;

        double currentY = mc.player.getY();
        if (mc.player.isOnGround() && currentY - previousY > 0.6) steppedThisTick = true;
        previousY = currentY;

        double landingY = findLandingY(height.getValue().doubleValue());
        groundDistance = Double.isFinite(landingY) ? Math.max(0.0, currentY - landingY) : height.getValue().doubleValue() + 1.0;
        collisionBlockYOffset = Double.isFinite(landingY) ? landingY - currentY : 0.0;
        holeBelow = isHoleAtLanding(landingY);

        if (safeDisable.getValue() && hasFastFallen && HoleUtils.isPlayerInHole(mc.player)) {
            setToggled(false);
            return;
        }
        if (onlyHole.getValue() && !holeBelow) return;
        if (!MovementUtils.isMoving()) return;
        if (steppedThisTick) {
            steppedThisTick = false;
            return;
        }

        acceleratingFall = false;
        if (!mc.player.isOnGround() || mc.player.getVelocity().y > 0.0 || !canFastFall() || isStrictMode()) return;
        if (!Double.isFinite(landingY) || landingY >= currentY) return;

        double dropDistance = currentY - landingY;
        BlockPos destination = BlockPos.ofFloored(mc.player.getX(), landingY, mc.player.getZ());
        Vec3d velocity = mc.player.getVelocity();
        BlockPos ahead = destination.add(MathHelper.sign(velocity.x), -1, MathHelper.sign(velocity.z));
        boolean hasObstacleAhead = !mc.world.getBlockState(ahead).isAir();
        boolean limitDescent = !hasObstacleAhead || mode.getValue().equalsIgnoreCase("Plain")
                || !Sydney.SERVER_MANAGER.getSetbackTimer().hasTimeElapsed(25L);

        double destinationY = landingY;
        if (dropDistance > 2.0 || limitDescent) {
            destinationY = currentY - 2.0;
            acceleratingFall = true;
            double downwardSpeed = mode.getValue().equalsIgnoreCase("Plain") ? speed.getValue().doubleValue() : 1.0;
            if (downwardSpeed != 0.0) {
                mc.player.setVelocity(velocity.x, -downwardSpeed, velocity.z);
            }
        }

        if (!limitDescent) mc.player.setPosition(mc.player.getX(), destinationY, mc.player.getZ());
        hasFastFallen = true;
    }

    @SubscribeEvent
    public void onPlayerMove(PlayerMoveEvent event) {
        if (getNull() || !canFastFall()) return;
        if (onlyHole.getValue() && !holeBelow) return;

        boolean strictGroundedFall = isStrictMode() && isUnsupportedAtEdge() && mc.player.isOnGround();
        if (!strictGroundedFall && (!acceleratingFall || !hasCollidableBlockAhead())) return;

        event.setX(event.getX() * 0.3);
        event.setZ(event.getZ() * 0.3);
    }

    @SubscribeEvent
    public void onTick(TickEvent event) {
        if (getNull() || !isStrictMode() || !canFastFall() || (onlyHole.getValue() && !holeBelow)) {
            Sydney.WORLD_MANAGER.releaseTimerMultiplier(this);
            strictTimerArmed = false;
            return;
        }
        if (mc.player.isOnGround()) {
            groundedTicks++;
            strictTimerArmed = true;
            Sydney.WORLD_MANAGER.releaseTimerMultiplier(this);
            if (groundedTicks > 3) {
                strictPulseTimer.reset();
                strictTimerPulse = true;
            }
            return;
        }

        if (collisionBlockYOffset == 0.0 || groundDistance <= 0.0 || groundDistance > height.getValue().doubleValue()) {
            Sydney.WORLD_MANAGER.releaseTimerMultiplier(this);
            return;
        }

        groundedTicks = 0;
        if (strictPulseTimer.hasTimeElapsed(500L)) {
            strictTimerPulse = !strictTimerPulse;
            strictPulseTimer.reset();
        }
        if (mc.player.getVelocity().y < 0.0 && strictTimerArmed && strictTimerPulse) {
            Sydney.WORLD_MANAGER.requestTimerMultiplier(this, 2.0f);
            hasFastFallen = true;
        } else {
            Sydney.WORLD_MANAGER.releaseTimerMultiplier(this);
        }
    }

    @Override
    public String getMetaData() {
        return mode.getValue();
    }

    private boolean canFastFall() {
        SpeedModule speedModule = Sydney.MODULE_MANAGER.getModule(SpeedModule.class);
        if (speedModule.isToggled() && !speedModule.mode.getValue().equalsIgnoreCase("Vanilla")) return false;
        if (mc.player.isSneaking() || mc.player.isGliding() || mc.player.isInsideWall() || mc.player.hasVehicle() || mc.player.getAbilities().flying) return false;
        if (stopInLiquids.getValue() && mc.player.isInFluid()) return false;
        if (!Sydney.SERVER_MANAGER.getSetbackTimer().hasTimeElapsed(500L)) return false;
        return !(mc.world.getBlockState(mc.player.getBlockPos()).getBlock() instanceof BedBlock);
    }

    private boolean isStrictMode() {
        return mode.getValue().equalsIgnoreCase("Strict");
    }

    private double findLandingY(double scanHeight) {
        Box playerBox = mc.player.getBoundingBox();
        double playerY = mc.player.getY();
        Box scan = new Box(playerBox.minX, playerY - scanHeight, playerBox.minZ,
                playerBox.maxX, playerY + 1.0e-6, playerBox.maxZ);
        double highestY = Double.NEGATIVE_INFINITY;
        for (VoxelShape shape : mc.world.getBlockCollisions(mc.player, scan)) {
            double shapeTop = shape.getBoundingBox().maxY;
            if (shapeTop <= playerY + 1.0e-6) highestY = Math.max(highestY, shapeTop);
        }
        return highestY;
    }

    private boolean isHoleAtLanding(double landingY) {
        if (!Double.isFinite(landingY)) return false;
        BlockPos landing = BlockPos.ofFloored(mc.player.getX(), landingY, mc.player.getZ());
        return HoleUtils.getSingleHole(landing, 0.0, false) != null
                || HoleUtils.getDoubleHole(landing, 0.0) != null
                || HoleUtils.getQuadHole(landing, 0.0) != null;
    }

    private boolean isUnsupportedAtEdge() {
        Box bounds = mc.player.getBoundingBox();
        Vec3d center = bounds.getCenter();
        Vec3d[] starts = {
                center,
                new Vec3d(bounds.minX, center.y, bounds.minZ),
                new Vec3d(bounds.maxX, center.y, bounds.minZ),
                new Vec3d(bounds.minX, center.y, bounds.maxZ),
                new Vec3d(bounds.maxX, center.y, bounds.maxZ)
        };
        for (Vec3d start : starts) {
            BlockHitResult hit = mc.world.raycast(new RaycastContext(start, start.add(0.0, -1.0, 0.0),
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
            if (hit.getType() == HitResult.Type.BLOCK) return false;
        }
        return hasCollidableBlockAhead() && mc.world.getBlockState(mc.player.getBlockPos().down()).isAir();
    }

    private boolean hasCollidableBlockAhead() {
        Vec3d velocity = mc.player.getVelocity();
        int offsetX = 0;
        int offsetZ = 0;
        if (Math.abs(velocity.x) > Math.abs(velocity.z)) offsetX = MathHelper.sign(velocity.x);
        else if (velocity.z != 0.0) offsetZ = MathHelper.sign(velocity.z);
        if (offsetX == 0 && offsetZ == 0) return false;

        double y = mc.player.getY();
        int scanY = MathHelper.floor(y) + (y - Math.floor(y) > 0.0 ? 1 : 0) - 1;
        BlockPos ahead = BlockPos.ofFloored(mc.player.getX() + offsetX, scanY, mc.player.getZ() + offsetZ);
        return !mc.world.getBlockState(ahead).getCollisionShape(mc.world, ahead).isEmpty();
    }
}
