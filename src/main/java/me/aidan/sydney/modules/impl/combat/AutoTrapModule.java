package me.aidan.sydney.modules.impl.combat;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.PlayerJumpEvent;
import me.aidan.sydney.events.impl.PlayerUpdateEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.modules.impl.player.SpeedMineModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.settings.impl.ModeSetting;
import me.aidan.sydney.settings.impl.NumberSetting;
import me.aidan.sydney.utils.minecraft.BlockPlacementEngine;
import me.aidan.sydney.utils.minecraft.BlockPlacementEngine.Settings;
import me.aidan.sydney.utils.minecraft.BlockPlacementEngine.Target;
import me.aidan.sydney.utils.minecraft.HoleUtils;
import me.aidan.sydney.utils.minecraft.WorldUtils;
import me.aidan.sydney.utils.system.ThreadExecutor;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.math.*;

import java.util.ArrayList;
import java.util.List;

@RegisterModule(name = "AutoTrap", description = "Automatically places blocks around you to prevent other people from getting inside your hole.", category = Module.Category.COMBAT)
public class AutoTrapModule extends Module {
    private final Settings settings = Settings.create();

    public ModeSetting mode = new ModeSetting("Mode", "The offsets that will be used when trapping.", "Full", new String[]{"Partial", "Full"});
    public BooleanSetting head = new BooleanSetting("Head", "Whether or not to cover the block on the players head.", new ModeSetting.Visibility(mode, "Full"), true);

    public NumberSetting limit = settings.limit(4);
    public NumberSetting delay = settings.delay();
    public NumberSetting range = settings.range();
    public NumberSetting enemyRange = settings.enemyRange();
    public ModeSetting autoSwitch = settings.autoSwitch();
    public BooleanSetting rotate = settings.rotate();
    public BooleanSetting strictDirection = settings.strictDirection();
    public BooleanSetting await = settings.await();
    public BooleanSetting asynchronous = settings.asynchronous();
    public BooleanSetting attack = settings.attack();
    public BooleanSetting whileEating = settings.whileEating();

    public BooleanSetting holeCheck = new BooleanSetting("HoleCheck", "Checks if the target is in a hole or not before placing.", true);
    public BooleanSetting antiStep = new BooleanSetting("AntiStep", "Adds additional blocks that prevent the player from stepping out of the hole.", false);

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

            if (!settings.isHolding()) {
                if (itemDisable.getValue()) {
                    Sydney.CHAT_MANAGER.tagged("You are currently not holding any blocks.", getName());
                    setToggled(false);
                }

                positions = new ArrayList<>();
                return;
            }

            int slot = settings.findSlot();
            if (slot == -1) {
                if (itemDisable.getValue()) {
                    Sydney.CHAT_MANAGER.tagged("No blocks could be found in your hotbar.", getName());
                    setToggled(false);
                }

                positions = new ArrayList<>();
                return;
            }

            Target target = getTarget(players);
            if (target == null) {
                if (selfDisable.getValue()) setToggled(false);

                positions = new ArrayList<>();
                return;
            }

            positions = target.positions();

            SpeedMineModule speedMine = Sydney.MODULE_MANAGER.getModule(SpeedMineModule.class);

            engine.place(positions, settings.options()
                    .slot(slot)
                    .filter(position -> !speedMine.isBreakProtected(position))
                    .supportOffset(position -> position.getY() - target.player().getBlockY() == 1 ? 1 : -1));

            ticks = 0;
        };

        if (asynchronous.getValue()) ThreadExecutor.execute(runnable);
        else runnable.run();
    }

    @Override
    public void onEnable() {
        if (mc.player == null || mc.world == null) setToggled(false);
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
                player -> !holeCheck.getValue() || HoleUtils.isPlayerInHole(player),
                player -> HoleUtils.getTrapPositions(player, mode.getValue().equalsIgnoreCase("Partial"), head.getValue(), antiStep.getValue(), false, strictDirection.getValue()).stream()
                        .filter(position -> mc.player.squaredDistanceTo(Vec3d.ofCenter(position)) <= MathHelper.square(range.getValue().doubleValue()))
                        .filter(WorldUtils::isPlaceable)
                        .toList());
    }
}
