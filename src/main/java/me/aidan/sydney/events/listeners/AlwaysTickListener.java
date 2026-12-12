package me.aidan.sydney.events.listeners;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.TickEvent;
import me.aidan.sydney.modules.impl.combat.SurroundModule;
import me.aidan.sydney.modules.impl.movement.SpeedModule;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import me.aidan.sydney.modules.impl.movement.StepModule;

public class AlwaysTickListener {

    private final MinecraftClient mc = MinecraftClient.getInstance();

    public static boolean inSurround = false;
    public static boolean inHole = false;

    @SubscribeEvent
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || Sydney.MODULE_MANAGER == null) {
            inSurround = false;
            inHole = false;
            return;
        }

        SurroundModule surround = Sydney.MODULE_MANAGER.getModule(SurroundModule.class);

        inSurround = surround != null && surround.isToggled();
        inHole = !inSurround && AlreadyInHole();

        SpeedModule speed = Sydney.MODULE_MANAGER.getModule(SpeedModule.class);

        StepModule step = Sydney.MODULE_MANAGER.getModule(StepModule.class);

        if (step != null) {
            step.checkSurround();
            step.checkHole();
        }

        if (speed != null) {
            speed.checkSurround();
            speed.checkHole();
        }
    }

    private boolean AlreadyInSurround() {
        BlockPos pos = mc.player.getBlockPos();

        return isSurroundBlock(pos.north())
                && isSurroundBlock(pos.south())
                && isSurroundBlock(pos.east())
                && isSurroundBlock(pos.west());
    }

    private boolean AlreadyInHole() {
        BlockPos pos = mc.player.getBlockPos();

        return isHoleBlock(pos.north())
                && isHoleBlock(pos.south())
                && isHoleBlock(pos.east())
                && isHoleBlock(pos.west());
    }

    private boolean isSurroundBlock(BlockPos pos) {
        return mc.world.getBlockState(pos).isOf(Blocks.OBSIDIAN)
                || mc.world.getBlockState(pos).isOf(Blocks.BEDROCK);
    }

    private boolean isHoleBlock(BlockPos pos) {
        return mc.world.getBlockState(pos).isOf(Blocks.OBSIDIAN)
                || mc.world.getBlockState(pos).isOf(Blocks.BEDROCK);
    }
}