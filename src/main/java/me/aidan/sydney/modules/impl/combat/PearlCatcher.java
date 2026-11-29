package me.aidan.sydney.modules.impl.combat;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.EntitySpawnEvent;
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
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

@RegisterModule(name = "PearlCatcher", description = "Places obsidian in the air to stop players pearls from reaching their destination.", category = Module.Category.COMBAT)
public class PearlCatcher extends Module {
    private final Settings settings = Settings.create();

    public NumberSetting range = settings.range();
    public NumberSetting enemyRange = settings.enemyRange();
    public ModeSetting autoSwitch = settings.autoSwitch();
    public BooleanSetting rotate = settings.rotate();
    public BooleanSetting whileEating = settings.whileEating();

    public NumberSetting distance = new NumberSetting("Distance", "The distance at which the obisidan block will be placed from the player.", 4.0f, 3.0f, 6.0f);
    public BooleanSetting holeCheck = new BooleanSetting("HoleCheck", "Only self traps whenever you are in a hole.", false);

    public BooleanSetting itemDisable = settings.itemDisable();
    public BooleanSetting jumpDisable = settings.jumpDisable();
    public BooleanSetting speedDisable = settings.speedDisable();
    public BooleanSetting stepDisable = settings.stepDisable();
    public BooleanSetting teleportDisable = settings.teleportDisable();
    public BooleanSetting render = settings.render();

    @SubscribeEvent
    public void onPlayerJump(PlayerJumpEvent event) {
        if (settings.jumpDisabled()) setToggled(false);
    }

    @SubscribeEvent
    public void onPlayerUpdate(PlayerUpdateEvent event) {
        if (settings.disableRequested()) setToggled(false);
    }

    @SubscribeEvent
    public void onEntitySpawn(EntitySpawnEvent event) {
        if (settings.disableRequested()) {
            setToggled(false);
            return;
        }

        if(!(event.getEntity() instanceof EnderPearlEntity pearl) || (!whileEating.getValue() && mc.player.isUsingItem())) return;

        if(!(pearl.getOwner() instanceof PlayerEntity owner) || !validTarget(owner)) return;

        catchPearl(owner);
    }

    private void catchPearl(PlayerEntity player) {
        if (!settings.isHolding()) {
            if (itemDisable.getValue()) {
                Sydney.CHAT_MANAGER.tagged("You are currently not holding any blocks.", getName());
                setToggled(false);
            }
            return;
        }

        int slot = settings.findSlot();
        if (slot == -1) {
            if (itemDisable.getValue()) {
                Sydney.CHAT_MANAGER.tagged("No blocks could be found in your hotbar.", getName());
                setToggled(false);
            }
            return;
        }

        HitResult hitResult = player.raycast(distance.getValue().floatValue(), 0, false);

        if (!(hitResult instanceof BlockHitResult blockHitResult)) return;

        BlockPos pos = blockHitResult.getBlockPos();

        if (mc.player.squaredDistanceTo(Vec3d.ofCenter(pos)) > MathHelper.square(range.getValue().doubleValue())) return;

        if (mc.world.getBlockState(pos).getBlock().equals(Blocks.AIR)) {
            BlockPlacementEngine.INSTANCE.placeAt(pos, settings.options()
                    .slot(slot)
                    .attack(false)
                    .airPlace(true));
        }
    }

    private boolean validTarget(PlayerEntity player) {
        if(player == mc.player) return false;
        if (mc.player.squaredDistanceTo(player) > MathHelper.square(enemyRange.getValue().doubleValue())) return false;
        if (Sydney.FRIEND_MANAGER.contains(player.getName().getString())) return false;
        if (holeCheck.getValue() && !HoleUtils.isPlayerInHole(player)) return false;
        return true;
    }
}
