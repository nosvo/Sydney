package me.aidan.sydney.modules.impl.combat;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.PlayerMineEvent;
import me.aidan.sydney.events.impl.PlayerJumpEvent;
import me.aidan.sydney.events.impl.PlayerUpdateEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.modules.impl.player.SpeedMineModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.settings.impl.NumberSetting;
import me.aidan.sydney.settings.impl.ModeSetting;
import me.aidan.sydney.utils.minecraft.BlockPlacementEngine;
import me.aidan.sydney.utils.minecraft.BlockPlacementEngine.Settings;
import me.aidan.sydney.utils.minecraft.HoleUtils;
import me.aidan.sydney.utils.minecraft.WorldUtils;
import me.aidan.sydney.utils.system.ThreadExecutor;
import me.aidan.sydney.utils.system.Timer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@RegisterModule(name = "Blocker", description = "Places blocks to stop enemies from placing crystals.", category = Module.Category.COMBAT)
public class BlockerModule extends Module {
    private final Settings settings = Settings.create();

    public NumberSetting limit = settings.limit(4);
    public NumberSetting delay = settings.delay();
    public NumberSetting range = settings.range();
    public ModeSetting autoSwitch = settings.autoSwitch();
    public BooleanSetting rotate = settings.rotate();
    public BooleanSetting strictDirection = settings.strictDirection();
    public BooleanSetting asynchronous = settings.asynchronous();
    public BooleanSetting attack = settings.attack();
    public BooleanSetting whileEating = settings.whileEating();

    public BooleanSetting feet = new BooleanSetting("Feet", "Places on feet level blocks.", true);
    public BooleanSetting head = new BooleanSetting("Head", "Places on head level blocks.", true);

    public BooleanSetting jumpDisable = settings.jumpDisable();
    public BooleanSetting speedDisable = settings.speedDisable();
    public BooleanSetting stepDisable = settings.stepDisable();
    public BooleanSetting teleportDisable = settings.teleportDisable();
    public BooleanSetting render = settings.render();

    private final CopyOnWriteArrayList<Position> targetPositions = new CopyOnWriteArrayList<>();
    private Mine mine = null;

    private int ticks = 0;

    @SubscribeEvent
    public void onPlayerJump(PlayerJumpEvent event) {
        if (settings.jumpDisabled()) setToggled(false);
    }

    @SubscribeEvent
    public void onPlayerUpdate(PlayerUpdateEvent event) {
        if (settings.disableRequested()) {
            setToggled(false);
            return;
        }

        if (!whileEating.getValue() && mc.player.isUsingItem()) return;

        Runnable runnable = () -> {
            if (mc.player == null || mc.world == null) return;

            SpeedMineModule module = Sydney.MODULE_MANAGER.getModule(SpeedMineModule.class);
            if (mine != null && (module.getPrimary() != null && mine.position().equals(module.getPrimary().getPosition())) || (module.getSecondary() != null && mine.position().equals(module.getSecondary().getPosition()))) {
                mine = null;
                return;
            }

            if (ticks < delay.getValue().intValue()) {
                ticks++;
                return;
            }

            HashSet<BlockPos> feetPositions = HoleUtils.getFeetPositions(mc.player, true, false, false);
            List<BlockPos> insidePositions = HoleUtils.getInsidePositions(mc.player);

            if (mine != null && mine.timer().hasTimeElapsed(Math.max(mine.breakTime() - 200L, 0L))) {
                BlockPos position = mine.position();
                if (mine.type() == MineType.FEET && feet.getValue()) {
                    if (feetPositions.contains(mine.position())) {
                        targetPositions.add(new Position(position, position.up()));

                        for (Direction direction : Direction.values()) {
                            if (!direction.getAxis().isHorizontal()) continue;
                            targetPositions.add(new Position(position, position.offset(direction)));
                        }
                    }

                    mine = null;
                } else if ((mine.type() == MineType.HEAD || mine.type() == MineType.SIDE) && head.getValue()) {
                    if ((mine.type() == MineType.HEAD && insidePositions.contains(mine.position().down().down())) || (mine.type() == MineType.SIDE && feetPositions.contains(mine.position().down()))) {
                        targetPositions.add(new Position(position, position.up()));
                    }

                    mine = null;
                }
            }

            targetPositions.removeIf(position -> !WorldUtils.isPlaceable(position.position()));
            targetPositions.removeIf(position -> mc.player.squaredDistanceTo(Vec3d.ofCenter(position.position())) > MathHelper.square(range.getValue().doubleValue()));

            targetPositions.removeIf(position -> !feetPositions.contains(position.original()) && !feetPositions.contains(position.original().down()) && !insidePositions.contains(position.original().down().down()));

            if (targetPositions.isEmpty()) return;

            int slot = settings.findSlot();
            if (slot == -1) {
                targetPositions.clear();
                return;
            }

            List<BlockPos> positions = new ArrayList<>();
            for (Position position : targetPositions) positions.add(position.position());

            BlockPlacementEngine.INSTANCE.place(positions, settings.options()
                    .slot(slot)
                    .trackPlaced(false)
                    .onPlaced(position -> targetPositions.removeIf(target -> target.position().equals(position))));

            ticks = 0;
        };

        if (asynchronous.getValue()) ThreadExecutor.execute(runnable);
        else runnable.run();
    }

    @SubscribeEvent
    public void onPlayerMine(PlayerMineEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (mine != null && mine.position().equals(event.getPosition())) return;

        SpeedMineModule module = Sydney.MODULE_MANAGER.getModule(SpeedMineModule.class);
        if ((module.getPrimary() != null && event.getPosition().equals(module.getPrimary().getPosition())) || (module.getSecondary() != null && event.getPosition().equals(module.getSecondary().getPosition())))
            return;

        Entity entity = mc.world.getEntityById(event.getActorID());

        if (entity == mc.player) return;
        if (!(entity instanceof PlayerEntity player)) return;
        if (Sydney.FRIEND_MANAGER.contains(player.getName().getString())) return;

        HashSet<BlockPos> feetPositions = HoleUtils.getFeetPositions(mc.player, true, false, false);
        List<BlockPos> insidePositions = HoleUtils.getInsidePositions(mc.player);

        if (feet.getValue() && feetPositions.contains(event.getPosition())) {
            mine = new Mine(event.getPosition(), new Timer(), WorldUtils.getBreakTime(player, mc.world.getBlockState(event.getPosition())), MineType.FEET);
            return;
        }

        if (head.getValue()) {
            if (feetPositions.contains(event.getPosition().down())) {
                mine = new Mine(event.getPosition(), new Timer(), WorldUtils.getBreakTime(player, mc.world.getBlockState(event.getPosition())), MineType.SIDE);
            }

            if (insidePositions.contains(event.getPosition().down().down())) {
                mine = new Mine(event.getPosition(), new Timer(), WorldUtils.getBreakTime(player, mc.world.getBlockState(event.getPosition())), MineType.HEAD);
            }
        }
    }

    @Override
    public void onDisable() {
        targetPositions.clear();
    }

    @Override
    public String getMetaData() {
        if (targetPositions == null) return "0";
        return String.valueOf(targetPositions.size());
    }

    private record Mine(BlockPos position, Timer timer, float breakTime, MineType type) { }
    private record Position(BlockPos original, BlockPos position) { }
    private enum MineType {
        FEET, HEAD, SIDE
    }
}
