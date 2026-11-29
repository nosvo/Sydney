package me.aidan.sydney.modules.impl.movement;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.PlayerMoveEvent;
import me.aidan.sydney.events.impl.TickEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.settings.impl.ModeSetting;
import me.aidan.sydney.settings.impl.NumberSetting;
import me.aidan.sydney.utils.minecraft.HoleFinder;
import me.aidan.sydney.utils.minecraft.HoleUtils;
import me.aidan.sydney.utils.minecraft.MovementUtils;
import me.aidan.sydney.utils.minecraft.PositionUtils;
import me.aidan.sydney.utils.rotations.RotationUtils;
import me.aidan.sydney.utils.system.Timer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.List;

@RegisterModule(name = "Anchor", description = "Pulls you into nearby holes and keeps you centered inside of them.", category = Module.Category.MOVEMENT)
public class AnchorModule extends Module {
    public ModeSetting priority = new ModeSetting("Priority", "How the holes are prioritized.", "Distance", new String[]{"Distance", "Crosshair"});
    public NumberSetting range = new NumberSetting("Range", "The maximum distance a hole can be at.", 3.0f, 0.5f, 8.0f);
    public NumberSetting height = new NumberSetting("Height", "The maximum height difference a hole can have.", 2.0f, 1.0f, 6.0f);
    public NumberSetting timeout = new NumberSetting("Timeout", "The amount of time to wait before snapping again after leaving a hole.", 0.5f, 0.0f, 2.0f);
    public NumberSetting speed = new NumberSetting("Speed", "The speed multiplier that will be applied while snapping.", 1.0f, 0.5f, 3.0f);
    public NumberSetting pitch = new NumberSetting("Pitch", "The minimum pitch required for the module to work.", 0.0f, 0.0f, 90.0f);
    public BooleanSetting autoDisable = new BooleanSetting("AutoDisable", "Automatically disables the module once you are in a hole.", true);
    public BooleanSetting directional = new BooleanSetting("Directional", "Only snaps to holes that you are moving toward.", false);
    public BooleanSetting align = new BooleanSetting("Align", "Centers you inside of the hole you are in.", false);
    public BooleanSetting onlyWide = new BooleanSetting("OnlyWide", "Only centers you inside of holes that are wider than a single block.", new BooleanSetting.Visibility(align, true), false);
    public NumberSetting alignPitch = new NumberSetting("AlignPitch", "The minimum pitch required for centering.", new BooleanSetting.Visibility(align, true), 0.0f, 0.0f, 90.0f);

    private final Timer timeoutTimer = new Timer();
    private List<HoleUtils.Hole> holes = new ArrayList<>();

    @Override
    public void onEnable() {
        timeoutTimer.reset();
        holes = new ArrayList<>();
    }

    @Override
    public void onDisable() {
        holes = new ArrayList<>();
    }

    @SubscribeEvent
    public void onTick(TickEvent event) {
        holes = getNull() || isBlockedByOtherModules() ? new ArrayList<>() : HoleFinder.getHoles(range.getValue().doubleValue());
    }

    @SubscribeEvent
    public void onPlayerMove(PlayerMoveEvent event) {
        if (getNull() || isBlockedByOtherModules() || shouldPause()) return;

        if (HoleUtils.isPlayerInHole(mc.player)) {
            timeoutTimer.reset();

            if (autoDisable.getValue()) {
                setToggled(false);
                return;
            }
        }

        Target target = findAlignTarget();
        if (target == null && timeoutTimer.hasTimeElapsed(timeout.getValue().doubleValue() * 1000)) target = findHoleTarget();
        if (target == null) return;

        double distance = Math.hypot(target.position().getX() - mc.player.getX(), target.position().getZ() - mc.player.getZ());
        double movementSpeed = Math.min(MovementUtils.getPotionSpeed(MovementUtils.DEFAULT_SPEED) * speed.getValue().doubleValue(), distance);

        MovementUtils.moveTowards(event, target.position(), movementSpeed);
    }

    private boolean isBlockedByOtherModules() {
        SpeedModule speedModule = Sydney.MODULE_MANAGER.getModule(SpeedModule.class);
        StepModule stepModule = Sydney.MODULE_MANAGER.getModule(StepModule.class);

        return (speedModule != null && speedModule.isToggled()) || (stepModule != null && stepModule.isToggled());
    }

    private boolean shouldPause() {
        if (pitch.getValue().floatValue() > 0.0f && mc.player.getPitch() < pitch.getValue().floatValue()) return true;
        return mc.player.isSpectator() || mc.player.isGliding();
    }

    private Target findAlignTarget() {
        if (!align.getValue() || !HoleUtils.isPlayerInHole(mc.player)) return null;
        if (!mc.player.isOnGround() || MovementUtils.isMoving()) return null;
        if (mc.player.getPitch() < alignPitch.getValue().floatValue()) return null;

        HoleUtils.Hole hole = HoleFinder.getHole(PositionUtils.getFlooredPosition(mc.player));
        if (hole == null) return null;
        if (onlyWide.getValue() && !isWide(hole.box())) return null;

        Vec3d center = getCenter(hole.box());
        return mc.player.getPos().distanceTo(center) < 0.05 ? null : new Target(center);
    }

    private Target findHoleTarget() {
        HoleUtils.Hole best = null;
        Target bestTarget = null;

        for (HoleUtils.Hole hole : holes) {
            Target target = validate(hole);
            if (target == null) continue;

            if (best == null || getPriority(hole) < getPriority(best)) {
                best = hole;
                bestTarget = target;
            }
        }

        return bestTarget;
    }

    private Target validate(HoleUtils.Hole hole) {
        Box box = hole.box();
        Vec3d center = getCenter(box);
        double distance = Math.hypot(center.getX() - mc.player.getX(), center.getZ() - mc.player.getZ());

        if (distance > range.getValue().doubleValue()) return null;
        if (center.getY() >= mc.player.getY()) return null;
        if (Math.abs(mc.player.getY() - center.getY()) > height.getValue().doubleValue()) return null;
        if (directional.getValue() && !isMovingToward(center, distance)) return null;
        if (!mc.world.isSpaceEmpty(mc.player, box.withMaxY(mc.player.getBoundingBox().maxY))) return null;

        Vec3d feet = mc.player.getPos();
        Vec3d head = feet.add(0.0, mc.player.getEyeHeight(mc.player.getPose()), 0.0);

        if (isBlocked(feet, center.withAxis(Direction.Axis.Y, feet.getY()))) return null;
        if (isBlocked(head, center.withAxis(Direction.Axis.Y, head.getY()))) return null;
        if (isBlocked(center.withAxis(Direction.Axis.Y, feet.getY()), center.withAxis(Direction.Axis.Y, head.getY()))) return null;

        return new Target(center);
    }

    private double getPriority(HoleUtils.Hole hole) {
        Vec3d center = getCenter(hole.box());

        if (priority.getValue().equalsIgnoreCase("Crosshair")) {
            float yaw = RotationUtils.getRotations(center)[0];
            return Math.abs(MathHelper.wrapDegrees(yaw - mc.gameRenderer.getCamera().getYaw()));
        }

        return Math.hypot(center.getX() - mc.player.getX(), center.getZ() - mc.player.getZ());
    }

    private boolean isMovingToward(Vec3d position, double distance) {
        if (distance < 0.05) return true;

        Vec3d velocity = mc.player.getVelocity();
        double velocityX = velocity.getX();
        double velocityZ = velocity.getZ();

        if (velocityX * velocityX + velocityZ * velocityZ < 1.0E-6) return false;
        return velocityX * (position.getX() - mc.player.getX()) + velocityZ * (position.getZ() - mc.player.getZ()) > 0;
    }

    private boolean isBlocked(Vec3d start, Vec3d end) {
        BlockHitResult result = mc.world.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        return result.getType() != HitResult.Type.MISS;
    }

    private boolean isWide(Box box) {
        return box.maxX - box.minX > 1.0 || box.maxZ - box.minZ > 1.0;
    }

    private Vec3d getCenter(Box box) {
        return new Vec3d((box.minX + box.maxX) / 2.0, box.minY, (box.minZ + box.maxZ) / 2.0);
    }

    private record Target(Vec3d position) {}
}
