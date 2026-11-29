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
import me.aidan.sydney.utils.minecraft.HoleUtils;
import me.aidan.sydney.utils.minecraft.PositionUtils;
import me.aidan.sydney.utils.minecraft.WorldUtils;
import me.aidan.sydney.utils.rotations.RotationUtils;
import me.aidan.sydney.utils.system.ThreadExecutor;
import net.minecraft.block.Blocks;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.*;

import java.util.List;

@RegisterModule(name = "AutoWeb", description = "Automatically places webs on other people's feet.", category = Module.Category.COMBAT)
public class AutoWebModule extends Module {
    private final Settings settings = Settings.create();

    public NumberSetting enemyRange = settings.enemyRange();
    public NumberSetting range = settings.range();
    public NumberSetting delay = settings.delay();
    public ModeSetting autoSwitch = settings.autoSwitch();
    public BooleanSetting rotate = settings.rotate();
    public BooleanSetting strictDirection = settings.strictDirection();
    public BooleanSetting asynchronous = settings.asynchronous();
    public BooleanSetting whileEating = settings.whileEating();

    public NumberSetting extrapolation = new NumberSetting("Extrapolation", "Extrapolates the target's position to calculate positions ahead of time.", 0, 0, 20);
    public BooleanSetting airPlace = new BooleanSetting("AirPlace", "Lets you place webs on air.", false);
    public BooleanSetting holeCheck = new BooleanSetting("HoleCheck", "Checks if the target is in a hole or not before placing.", true);

    public BooleanSetting selfDisable = settings.selfDisable();
    public BooleanSetting itemDisable = settings.itemDisable();
    public BooleanSetting jumpDisable = settings.jumpDisable();
    public BooleanSetting speedDisable = settings.speedDisable();
    public BooleanSetting stepDisable = settings.stepDisable();
    public BooleanSetting teleportDisable = settings.teleportDisable();
    public BooleanSetting render = settings.render();

    private PlayerEntity target = null;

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

            if (!settings.isHolding(Items.COBWEB)) {
                if (itemDisable.getValue()) {
                    Sydney.CHAT_MANAGER.tagged("You are currently not holding any cobwebs.", getName());
                    setToggled(false);
                }

                target = null;
                return;
            }

            int slot = settings.findSlot(Items.COBWEB);
            if (slot == -1) {
                if (itemDisable.getValue()) {
                    Sydney.CHAT_MANAGER.tagged("No cobwebs could be found in your hotbar.", getName());
                    setToggled(false);
                }

                target = null;
                return;
            }

            target = getTarget(players);
            if (target == null) {
                if (selfDisable.getValue()) setToggled(false);
                return;
            }

            Vec3d vec3d = PositionUtils.extrapolate(target, extrapolation.getValue().intValue()).getCenter();
            BlockPos position = new BlockPos((int) Math.floor(vec3d.x), (int) vec3d.y, (int) Math.floor(vec3d.z));

            if(target.getEquippedStack(EquipmentSlot.CHEST).getItem().equals(Items.ELYTRA) && mc.world.getBlockState(position).getBlock().equals(Blocks.COBWEB)) {
                position = position.up();
            }

            if (!mc.world.getBlockState(position).isReplaceable()) return;
            if (mc.player.squaredDistanceTo(Vec3d.ofCenter(position)) > MathHelper.square(range.getValue().doubleValue())) return;
            if(PositionUtils.getFlooredPosition(mc.player).equals(position) && HoleUtils.isPlayerInHole(mc.player)) return;

            Direction direction = WorldUtils.getDirection(position, strictDirection.getValue());
            if (direction == null && !airPlace.getValue()) return;

            if(rotate.getValue() && airPlace.getValue()) Sydney.ROTATION_MANAGER.rotate(RotationUtils.getRotations(position.toCenterPos()), this);

            engine.placeAt(position, settings.options()
                    .slot(slot)
                    .attack(false)
                    .airPlace(airPlace.getValue()));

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
    public String getMetaData() {
        if (target == null) return "None";
        return target.getName().getString();
    }

    private PlayerEntity getTarget(List<AbstractClientPlayerEntity> players) {
        PlayerEntity optimalPlayer = null;
        for (PlayerEntity player : players) {
            if (player == mc.player) continue;
            if (!player.isAlive() || player.getHealth() <= 0.0f) continue;
            if (mc.player.squaredDistanceTo(player) > MathHelper.square(enemyRange.getValue().doubleValue())) continue;
            if (Sydney.FRIEND_MANAGER.contains(player.getName().getString())) continue;
            if (holeCheck.getValue() && !HoleUtils.isPlayerInHole(player)) continue;

            if (optimalPlayer == null) {
                optimalPlayer = player;
                continue;
            }

            if (mc.player.squaredDistanceTo(player) < mc.player.squaredDistanceTo(optimalPlayer)) {
                optimalPlayer = player;
            }
        }

        return optimalPlayer;
    }
}
