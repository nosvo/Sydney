package me.aidan.sydney.modules.impl.combat;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.PlayerUpdateEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.modules.impl.player.SpeedMineModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.utils.minecraft.AutoMineSelector;
import me.aidan.sydney.utils.minecraft.HoleUtils;
import me.aidan.sydney.utils.minecraft.InventoryUtils;
import me.aidan.sydney.utils.minecraft.WorldUtils;
import me.aidan.sydney.utils.system.Timer;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;

@RegisterModule(name = "AutoMine", description = "Automatically mines blocks deemed optimal for defeating your opponents.", category = Module.Category.COMBAT)
public class AutoMineModule extends Module {
    public BooleanSetting cityOnly = new BooleanSetting("CityOnly", "Only mines the target's city positions.", false);
    public BooleanSetting holeCheck = new BooleanSetting("HoleCheck", "Only mine the player in hole.", false);
    public BooleanSetting support = new BooleanSetting("Support", "Places obsidian below the surround block being mined so a crystal can be placed on it once the block breaks.", false);

    private static final double SUPPORT_RANGE = 4.5;
    private final Timer supportTimer = new Timer();

    @SubscribeEvent(priority = -1)
    public void onPlayerUpdate(PlayerUpdateEvent event) {
        if (mc.player == null || mc.world == null) return;

        SpeedMineModule speedMine = Sydney.MODULE_MANAGER.getModule(SpeedMineModule.class);
        if (!speedMine.isToggled()) return;

        mine(speedMine);
        if (support.getValue()) placeSupport(speedMine);
    }

    private void mine(SpeedMineModule speedMine) {
        if ((speedMine.getPrimary() != null && speedMine.getPrimary().getPriority() > 0 && !WorldUtils.isReplaceable(speedMine.getPrimary().getPosition())) || (speedMine.getSecondary() != null && speedMine.getSecondary().getPriority() > 0 && !WorldUtils.isReplaceable(speedMine.getSecondary().getPosition())))
            return;

        Target target = getTarget(speedMine);

        if (speedMine.doubleMine.getValue()) {
            if (!speedMine.getMineTimer().hasTimeElapsed(350L)) return;

            if (mc.player.isCrawling()) {
                BlockPos position;
                BlockPos playerPosition = mc.player.getBlockPos();

                if (WorldUtils.canBreak(playerPosition.down()) && !WorldUtils.isReplaceable(playerPosition.down()) && (!WorldUtils.isReplaceable(playerPosition.down(2)) || HoleUtils.getSingleHole(playerPosition.down(2), 1, false) != null)) {
                    position = playerPosition.down();
                } else {
                    position = playerPosition.up();
                }

                if (speedMine.isValid(position) && !speedMine.isOutOfRange(position)) {
                    if (!speedMine.isInvalid(position)) speedMine.handle(position, 0);
                    return;
                }
            }

            if ((speedMine.getPrimary() != null && speedMine.getPrimary().isInstantMine() && !speedMine.getInstantTimer().hasTimeElapsed(speedMine.instantTimeout.getValue().longValue() * 50L) && speedMine.getPrimary().getAttempts() != 0) || speedMine.getSecondary() != null) return;

            if (target != null) {
                Runnable inside = () -> {
                    List<BlockPos> insidePositions = HoleUtils.getInsidePositions(target.player()).stream().filter(insidePosition -> !mc.world.getBlockState(insidePosition).isReplaceable()).toList();
                    for (BlockPos position : insidePositions) {
                        if (speedMine.getPrimary() != null && speedMine.getSecondary() != null) break;
                        if (speedMine.isInvalid(position) || speedMine.isOutOfRange(position)) continue;
                        speedMine.handle(position, 0);
                    }
                };
                Runnable outside = () -> {
                    if (!HoleUtils.isPlayerInHole(target.player()) && holeCheck.getValue()) return;

                    for (AutoMineSelector.Candidate candidate : AutoMineSelector.getCandidates(target.player(), speedMine, cityOnly.getValue(), null)) {
                        BlockPos position = candidate.position();
                        if (speedMine.getPrimary() != null && speedMine.getSecondary() != null) break;
                        if (speedMine.isMining(position)) continue;
                        if (speedMine.isInvalid(position) || speedMine.isOutOfRange(position)) continue;
                        speedMine.handle(position, 0);
                    }
                };
                if (speedMine.sequence.getValue().equals("Surround")) {
                    outside.run();
                    inside.run();
                } else if (speedMine.sequence.getValue().equals("Phase")) {
                    inside.run();
                    outside.run();
                }
            }
        } else {
            BlockPos position = null;

            if (target == null) {
                return;
            } else {
                if (!WorldUtils.isReplaceable(target.player.getBlockPos()) && !WorldUtils.getBlock(target.player().getBlockPos()).equals(Blocks.COBWEB)) {
                    position = target.player().getBlockPos();
                } else if (HoleUtils.isPlayerInHole(target.player()) || !holeCheck.getValue()) {
                    position = target.position();
                }
            }
            if (position == null) return;
            if (speedMine.getPrimary() != null && position.equals(speedMine.getPrimary().getPosition()))
                return;

            speedMine.handle(position, 0);
        }
    }

    private void placeSupport(SpeedMineModule speedMine) {
        if (!supportTimer.hasTimeElapsed(Sydney.SERVER_MANAGER.getPing() * 2L + 100L)) return;

        boolean mainHand = mc.player.getMainHandStack().getItem() == Items.OBSIDIAN;
        boolean offHand = mc.player.getOffHandStack().getItem() == Items.OBSIDIAN;

        int slot = InventoryUtils.findHotbar(Items.OBSIDIAN);
        if (!mainHand && !offHand && slot == -1) return;

        for (SpeedMineModule.Action action : new SpeedMineModule.Action[]{speedMine.getPrimary(), speedMine.getSecondary()}) {
            if (action == null || action.getPriority() != 0) continue;

            BlockPos mined = action.getPosition();
            if (WorldUtils.isReplaceable(mined)) continue;
            if (!isSurroundBlock(mined, speedMine)) continue;

            BlockPos supportPosition = mined.down();
            if (!WorldUtils.isPlaceable(supportPosition)) continue;
            if (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(supportPosition)) > MathHelper.square(SUPPORT_RANGE)) continue;

            Direction direction = WorldUtils.getDirection(supportPosition, false);
            if (direction == null) continue;

            int previousSlot = mc.player.getInventory().selectedSlot;
            boolean switched = false;

            if (!mainHand && !offHand) {
                InventoryUtils.switchSlot("Silent", slot, previousSlot);
                switched = true;
            }

            WorldUtils.placeBlock(supportPosition, direction, !mainHand && offHand ? Hand.OFF_HAND : Hand.MAIN_HAND, true, true);

            if (switched) InventoryUtils.switchBack("Silent", slot, previousSlot);

            supportTimer.reset();
            return;
        }
    }

    private boolean isSurroundBlock(BlockPos position, SpeedMineModule speedMine) {
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (!isValidTarget(player, speedMine)) continue;
            if (HoleUtils.getFeetPositions(player, true, false, true).contains(position)) return true;
        }

        return false;
    }

    private boolean isValidTarget(PlayerEntity player, SpeedMineModule speedMine) {
        if (player == mc.player) return false;
        if (!player.isAlive() || player.getHealth() <= 0.0f) return false;
        if (mc.player.squaredDistanceTo(player) > MathHelper.square(speedMine.range.getValue().doubleValue() + 2.0)) return false;
        return !Sydney.FRIEND_MANAGER.contains(player.getName().getString());
    }

    private Target getTarget(SpeedMineModule speedMine) {
        Target optimalTarget = null;
        BlockPos current = speedMine.getPrimary() == null ? null : speedMine.getPrimary().getPosition();

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (!isValidTarget(player, speedMine)) continue;

            BlockPos position = null;

            if (!speedMine.doubleMine.getValue()) {
                position = AutoMineSelector.getBest(player, speedMine, cityOnly.getValue(), current);
                if (position == null) continue;
            }

            if (optimalTarget == null || mc.player.squaredDistanceTo(player) < mc.player.squaredDistanceTo(optimalTarget.player())) {
                optimalTarget = new Target(player, position);
            }
        }

        return optimalTarget;
    }

    private record Target(PlayerEntity player, BlockPos position) { }
}