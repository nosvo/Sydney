package me.aidan.sydney.modules.impl.combat;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.PacketReceiveEvent;
import me.aidan.sydney.events.impl.PlayerJumpEvent;
import me.aidan.sydney.events.impl.PlayerUpdateEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.modules.impl.movement.HitboxDesyncModule;
import me.aidan.sydney.modules.impl.movement.SpeedModule;
import me.aidan.sydney.modules.impl.movement.StepModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.settings.impl.NumberSetting;
import me.aidan.sydney.settings.impl.ModeSetting;
import me.aidan.sydney.utils.minecraft.BlockPlacementEngine;
import me.aidan.sydney.utils.minecraft.BlockPlacementEngine.Settings;
import me.aidan.sydney.utils.minecraft.HoleUtils;
import me.aidan.sydney.utils.minecraft.PositionUtils;
import me.aidan.sydney.utils.minecraft.WorldUtils;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@RegisterModule(name = "Surround", description = "Automatically places blocks at your feet to prevent crystal damage.", category = Module.Category.COMBAT)
public class SurroundModule extends Module {
    private final Settings settings = Settings.create();

    public ModeSetting timing = new ModeSetting("Timing", "The timing that will be used in replacing broken surround blocks.", "Sequential", new String[]{"Vanilla", "Sequential"});

    public NumberSetting limit = settings.limit(4);
    public NumberSetting delay = settings.delay();
    public NumberSetting range = settings.range();
    public ModeSetting autoSwitch = settings.autoSwitch();
    public BooleanSetting rotate = settings.rotate();
    public BooleanSetting strictDirection = settings.strictDirection();
    public BooleanSetting await = settings.await();
    public BooleanSetting attack = settings.attack();
    public BooleanSetting whileEating = settings.whileEating();

    public BooleanSetting center = new BooleanSetting("Center", "Puts you in the center of the block when you surround.", false);
    public BooleanSetting floor = new BooleanSetting("Floor", "Places blocks under your feet as well.", true);
    public BooleanSetting extension = new BooleanSetting("Extension", "Extends the surround if there are entities obstructing block placement.", true);

    public BooleanSetting selfDisable = settings.selfDisable();
    public BooleanSetting itemDisable = settings.itemDisable();
    public BooleanSetting jumpDisable = settings.jumpDisable();
    public BooleanSetting speedDisable = settings.speedDisable();
    public BooleanSetting stepDisable = settings.stepDisable();
    public BooleanSetting teleportDisable = settings.teleportDisable();
    public BooleanSetting render = settings.render();

    private Set<BlockPos> targetPositions = new HashSet<>();
    private BlockPos lastPosition = null;

    private int ticks = 0;
    private int blocksPlaced = 0;

    @Override
    public void onEnable() {
        if (mc.player == null || mc.world == null) return;
        lastPosition = PositionUtils.getFlooredPosition(mc.player);

        if(center.getValue()) mc.player.setPosition(lastPosition.getX() + 0.5, lastPosition.getY(), lastPosition.getZ() + 0.5);
    }


    @SubscribeEvent
    public void onPlayerJump(PlayerJumpEvent event) {
        if (settings.jumpDisabled()) {
            setToggled(false);
        }
    }

    @SubscribeEvent
    public void onPlayerUpdate(PlayerUpdateEvent event) {
        if (mc.player == null || mc.world == null) return;

        

        if (settings.disableRequested()) {
            setToggled(false);
            return;
        }

        if (jumpDisable.getValue() && (mc.player.fallDistance > 2.0f || ((Sydney.MODULE_MANAGER.getModule(StepModule.class).isToggled() || Sydney.MODULE_MANAGER.getModule(SpeedModule.class).isToggled()) && (lastPosition == null || lastPosition.getY() != PositionUtils.getFlooredPosition(mc.player).getY())))) {
            setToggled(false);
            return;
        }

        if (!whileEating.getValue() && mc.player.isUsingItem()) return;
        blocksPlaced = 0;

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

            targetPositions.clear();
            return;
        }

        int slot = settings.findSlot();
        if (slot == -1) {
            if (itemDisable.getValue()) {
                Sydney.CHAT_MANAGER.tagged("No blocks could be found in your hotbar.", getName());
                setToggled(false);
            }

            targetPositions.clear();
            return;
        }

        targetPositions = HoleUtils.getFeetPositions(mc.player, extension.getValue(), floor.getValue(), false);

        HitboxDesyncModule module = Sydney.MODULE_MANAGER.getModule(HitboxDesyncModule.class);
        List<BlockPos> positions = targetPositions.stream().filter(position -> mc.player.squaredDistanceTo(Vec3d.ofCenter(position)) <= MathHelper.square(range.getValue().doubleValue()))
                .filter(position -> WorldUtils.isPlaceable(position, module.isToggled() && !module.close.getValue()))
                .toList();

        if (positions.isEmpty()) {
            if (selfDisable.getValue()) setToggled(false);
            return;
        }

        engine.place(positions, settings.options()
                .slot(slot)
                .supportOffset(position -> -1));

        ticks = 0;
    }

    @SubscribeEvent
    public void onPacketReceive(PacketReceiveEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (!timing.getValue().equalsIgnoreCase("Sequential"))
            return;

        if (event.getPacket() instanceof EntitySpawnS2CPacket packet && packet.getEntityType().equals(EntityType.END_CRYSTAL)) {
            EndCrystalEntity crystal = new EndCrystalEntity(mc.world, packet.getX(), packet.getY(), packet.getZ());

            for (BlockPos position : targetPositions) {
                if (new Box(position).intersects(crystal.getBoundingBox()) && targetPositions.contains(position)) {

                    if (blocksPlaced > limit.getValue().intValue()) return;
                    if (!whileEating.getValue() && mc.player.isUsingItem()) return;

                    int slot = settings.findSlot();
                    if (slot == -1) return;

                    boolean placed = BlockPlacementEngine.INSTANCE.placeAt(position, settings.options()
                            .slot(slot)
                            .attack(false)
                            .action(() -> {
                                mc.player.networkHandler.sendPacket(PlayerInteractEntityC2SPacket.attack(crystal, mc.player.isSneaking()));
                                mc.player.networkHandler.sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));
                            }));
                    if (placed) blocksPlaced++;

                    break;
                }
            }
        }
    }

    @SubscribeEvent
    public void onDisable() {
        lastPosition = null;
        targetPositions.clear();

        ticks = 0;
        blocksPlaced = 0;
    }

    @Override
    public String getMetaData() {
        return String.valueOf(targetPositions.size());
    }
}
