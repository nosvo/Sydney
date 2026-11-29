package me.aidan.sydney.utils.minecraft;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.utils.IMinecraft;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

public class HoleFinder implements IMinecraft {
    public static List<HoleUtils.Hole> getHoles(double range) {
        List<HoleUtils.Hole> holes = new ArrayList<>();
        BlockPos origin = mc.player.getBlockPos();

        for (int i = 0; i < Sydney.WORLD_MANAGER.getRadius(range); i++) {
            BlockPos position = origin.add(Sydney.WORLD_MANAGER.getOffset(i));
            if (position.getY() > origin.getY()) continue;

            HoleUtils.Hole hole = getHole(position);
            if (hole != null) holes.add(hole);
        }

        return holes;
    }

    public static HoleUtils.Hole getHole(BlockPos position) {
        HoleUtils.Hole singleHole = HoleUtils.getSingleHole(position, 1);
        if (singleHole != null) return singleHole;

        HoleUtils.Hole doubleHole = HoleUtils.getDoubleHole(position, 1);
        if (doubleHole != null) return doubleHole;

        return HoleUtils.getQuadHole(position, 1);
    }
}
