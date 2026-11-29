package me.aidan.sydney.modules.impl.combat;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.PlayerJumpEvent;
import me.aidan.sydney.events.impl.PlayerUpdateEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.settings.impl.ModeSetting;
import me.aidan.sydney.settings.impl.NumberSetting;
import me.aidan.sydney.utils.minecraft.BlockPlacementEngine;
import me.aidan.sydney.utils.minecraft.BlockPlacementEngine.Settings;
import me.aidan.sydney.utils.minecraft.BlockPlacementEngine.Target;
import me.aidan.sydney.utils.minecraft.HoleUtils;
import me.aidan.sydney.utils.minecraft.PositionUtils;
import me.aidan.sydney.utils.minecraft.WorldUtils;
import me.aidan.sydney.utils.system.ThreadExecutor;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.math.*;

import java.util.ArrayList;
import java.util.List;

@RegisterModule(name = "HoleFill", description = "Automatically places blocks inside of holes to prevent others from getting inside of them.", category = Module.Category.COMBAT)
public class HoleFillModule extends Module {
    private final Settings settings = Settings.create();

    public ModeSetting mode = new ModeSetting("Mode", "The offsets that will be used when trapping.", "Normal", new String[]{"Normal", "Smart"});

    public NumberSetting limit = settings.limit(1);
    public NumberSetting delay = settings.delay();
    public NumberSetting range = settings.range();
    public NumberSetting enemyRange = settings.enemyRange();
    public ModeSetting autoSwitch = settings.autoSwitch();
    public BooleanSetting rotate = settings.rotate();
    public BooleanSetting strictDirection = settings.strictDirection();
    public BooleanSetting asynchronous = settings.asynchronous();
    public BooleanSetting attack = settings.attack();
    public BooleanSetting whileEating = settings.whileEating();

    public BooleanSetting webs = new BooleanSetting("Webs", "Use webs to holefill instead of blocks.", false);
    public BooleanSetting selfWeb = new BooleanSetting("SelfWeb", "Includes your own hole when holefilling with webs.", false);
    public NumberSetting smartRange = new NumberSetting("SmartRange", "The distance at which the holes will have to be away from the target.", new ModeSetting.Visibility(mode, "Smart"), 3.0f, 0.0f, 6.0f);
    public BooleanSetting safety = new BooleanSetting("Safety", "Prevents holes close to you from getting filled.", true);
    public NumberSetting safetyRange = new NumberSetting("SafetyRange", "The maximum distance the holes can be at to be prevented from getting filled.", new BooleanSetting.Visibility(safety, true), 2.0f, 0.0f, 6.0f);
    public BooleanSetting doubleHoles = new BooleanSetting("DoubleHoles", "Whether or not to fill double holes.", false);
    public BooleanSetting holeCheck = new BooleanSetting("HoleCheck", "Checks if the target isn't in a hole before placing.", true);

    public BooleanSetting selfDisable = settings.selfDisable();
    public BooleanSetting itemDisable = settings.itemDisable();
    public BooleanSetting jumpDisable = settings.jumpDisable();
    public BooleanSetting speedDisable = settings.speedDisable();
    public BooleanSetting stepDisable = settings.stepDisable();
    public BooleanSetting teleportDisable = settings.teleportDisable();
    public BooleanSetting render = settings.render();

    private List<BlockPos> positions = new ArrayList<>();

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

        List<AbstractClientPlayerEntity> players = mc.world.getPlayers();

        Runnable runnable = () -> {
            if (ticks < delay.getValue().intValue()) {
                ticks++;
                return;
            }

            BlockPlacementEngine engine = BlockPlacementEngine.INSTANCE;
            Item item = webs.getValue() ? Items.COBWEB : null;

            if (!settings.isHolding(item)) {
                if (itemDisable.getValue()) {
                    Sydney.CHAT_MANAGER.tagged("You are currently not holding any " + (webs.getValue() ? "cobwebs." : "blocks."), getName());
                    setToggled(false);
                }

                positions = new ArrayList<>();
                return;
            }

            int slot = settings.findSlot(item);
            if (slot == -1) {
                if (itemDisable.getValue()) {
                    Sydney.CHAT_MANAGER.tagged("No " + (webs.getValue() ? "cobwebs" : "blocks") + " could be found in your hotbar.", getName());
                    setToggled(false);
                }

                positions = new ArrayList<>();
                return;
            }

            if (mode.getValue().equalsIgnoreCase("Smart")) {
                Target target = getTarget(players);

                if (target == null) positions = new ArrayList<>();
                else positions = target.positions();
            } else {
                positions = getPositions(null);
            }

            if (positions.isEmpty()) {
                if (selfDisable.getValue()) setToggled(false);
                return;
            }

            engine.place(positions, settings.options()
                    .slot(slot)
                    .item(item)
                    .trackPlaced(false));

            ticks = 0;
        };

        if (asynchronous.getValue()) ThreadExecutor.execute(runnable);
        else runnable.run();
    }

    @Override
    public void onDisable() {
        positions = new ArrayList<>();
    }

    @Override
    public String getMetaData() {
        return String.valueOf(positions.size());
    }

    private Target getTarget(List<AbstractClientPlayerEntity> players) {
        return BlockPlacementEngine.INSTANCE.findTarget(players, enemyRange.getValue().doubleValue(),
                player -> !holeCheck.getValue() || !HoleUtils.isPlayerInHole(player),
                this::getPositions);
    }

    private List<BlockPos> getPositions(PlayerEntity player) {
        List<BlockPos> positions = new ArrayList<>();
        for (int i = 0; i < Sydney.WORLD_MANAGER.getRadius(range.getValue().doubleValue()); i++) {
            BlockPos position = mc.player.getBlockPos().add(Sydney.WORLD_MANAGER.getOffset(i));
            Vec3d vec3d = Vec3d.ofCenter(position);

            if (!mc.world.getBlockState(position).isReplaceable()) continue;
            if (mc.player.squaredDistanceTo(vec3d) > MathHelper.square(range.getValue().doubleValue())) continue;
            if (mode.getValue().equalsIgnoreCase("Smart") && player != null && player.squaredDistanceTo(vec3d) > MathHelper.square(smartRange.getValue().doubleValue())) continue;
            if (safety.getValue() && !HoleUtils.isPlayerInHole(mc.player) && mc.player.squaredDistanceTo(vec3d) <= MathHelper.square(safetyRange.getValue().doubleValue())) continue;

            HoleUtils.Hole hole = HoleUtils.getSingleHole(position, 1.0);
            if (hole == null && (!doubleHoles.getValue() || HoleUtils.getDoubleHole(position, 1.0) == null)) continue;

            if (webs.getValue() && selfWeb.getValue() && PositionUtils.getFlooredPosition(mc.player).equals(position) && HoleUtils.isPlayerInHole(mc.player)
                    && player != null && player.getY() > mc.player.getY() && mc.player.distanceTo(player) <= 2 && mc.player.isOnGround()) {
                positions.add(position);
                continue;
            }

            BlockPos fillPosition = position;
            if (hole != null) {
                BlockPos top = HoleUtils.getTubeTop(position);

                if (!top.equals(position)) {
                    if (!mc.world.getBlockState(top.up()).isAir()) continue;

                    Vec3d topVec = Vec3d.ofCenter(top);
                    if (mc.player.squaredDistanceTo(topVec) > MathHelper.square(range.getValue().doubleValue())) continue;
                    if (mode.getValue().equalsIgnoreCase("Smart") && player != null && player.squaredDistanceTo(topVec) > MathHelper.square(smartRange.getValue().doubleValue())) continue;
                    if (safety.getValue() && !HoleUtils.isPlayerInHole(mc.player) && mc.player.squaredDistanceTo(topVec) <= MathHelper.square(safetyRange.getValue().doubleValue())) continue;

                    fillPosition = top;
                }
            }

            if (!WorldUtils.isPlaceable(fillPosition)) continue;

            positions.add(fillPosition);
        }

        return positions;
    }
}
