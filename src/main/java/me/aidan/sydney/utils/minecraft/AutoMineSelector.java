package me.aidan.sydney.utils.minecraft;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.modules.impl.combat.AutoCrystalModule;
import me.aidan.sydney.modules.impl.player.SpeedMineModule;
import me.aidan.sydney.utils.IMinecraft;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class AutoMineSelector implements IMinecraft {
    private static final double CRYSTAL_SPOT = 1.5;
    private static final double QUICK_BREAK = 2.0;
    private static final double OPEN_SIDE = 0.5;
    private static final double CURRENT = 0.5;

    public enum Tier { SURROUND, FACE, TOP }

    public record Candidate(BlockPos position, Tier tier, double score, boolean obstructed) { }

    public static BlockPos getBest(PlayerEntity target, SpeedMineModule speedMine, boolean surroundOnly, BlockPos current) {
        List<Candidate> candidates = getCandidates(target, speedMine, surroundOnly, current);
        return candidates.isEmpty() ? null : candidates.getFirst().position();
    }

    public static List<Candidate> getCandidates(PlayerEntity target, SpeedMineModule speedMine, boolean surroundOnly, BlockPos current) {
        List<Candidate> surround = new ArrayList<>();
        List<Candidate> face = new ArrayList<>();
        List<Candidate> top = new ArrayList<>();
        if (target == null) return surround;

        Set<BlockPos> ownSurround = HoleUtils.isPlayerInHole(mc.player) ? HoleUtils.getFeetPositions(mc.player, true, false, true) : null;

        for (BlockPos position : HoleUtils.getFeetPositions(target, true, false, true)) {
            consider(surround, position, Tier.SURROUND, speedMine, ownSurround, current);
            if (!surroundOnly) consider(face, position.up(), Tier.FACE, speedMine, ownSurround, current);
        }

        if (!surroundOnly) {
            consider(top, PositionUtils.getFlooredPosition(target).up(2), Tier.TOP, speedMine, ownSurround, current);
        }

        if (surroundOnly) {
            sort(surround);
            return surround;
        }

        List<Candidate> ranked = new ArrayList<>();

        for (List<Candidate> tier : List.of(surround, face, top)) {
            List<Candidate> open = new ArrayList<>(tier);
            open.removeIf(Candidate::obstructed);

            sort(open);
            ranked.addAll(open);
        }

        List<Candidate> blocked = new ArrayList<>(surround);
        blocked.removeIf(candidate -> !candidate.obstructed());

        sort(blocked);
        ranked.addAll(blocked);

        return ranked;
    }

    private static void consider(List<Candidate> candidates, BlockPos position, Tier tier, SpeedMineModule speedMine, Set<BlockPos> ownSurround, BlockPos current) {
        if (ownSurround != null && ownSurround.contains(position)) return;
        if (!isMinable(position, speedMine)) return;

        double score = 0.0;

        if (hasCrystalSpot(position)) score += CRYSTAL_SPOT;

        if (tier == Tier.SURROUND) {
            if (WorldUtils.getBlock(position) == Blocks.ENDER_CHEST) score += QUICK_BREAK;
            if (hasOpenSide(position)) score += OPEN_SIDE;
        }

        if (position.equals(current)) score += CURRENT;

        boolean obstructed = tier == Tier.SURROUND ? isCovered(position) : !hasAirAbove(position);
        candidates.add(new Candidate(position.toImmutable(), tier, score, obstructed));
    }

    private static void sort(List<Candidate> candidates) {
        candidates.sort((a, b) -> {
            int byScore = Double.compare(b.score(), a.score());
            if (byScore != 0) return byScore;

            Vec3d eye = mc.player.getEyePos();
            int byDistance = Double.compare(eye.squaredDistanceTo(Vec3d.ofCenter(a.position())), eye.squaredDistanceTo(Vec3d.ofCenter(b.position())));
            return byDistance != 0 ? byDistance : a.position().compareTo(b.position());
        });
    }

    private static boolean isMinable(BlockPos position, SpeedMineModule speedMine) {
        Block block = WorldUtils.getBlock(position);

        if (WorldUtils.isReplaceable(position)) return false;
        if (!speedMine.isValid(position) || speedMine.isOutOfRange(position)) return false;

        return speedMine.whitelist.getWhitelist().isEmpty() || speedMine.whitelist.isWhitelistContains(block);
    }

    private static boolean hasAirAbove(BlockPos position) {
        BlockPos above = position.up();
        if (!mc.world.getBlockState(above).isAir()) return false;

        AutoCrystalModule crystal = Sydney.MODULE_MANAGER.getModule(AutoCrystalModule.class);
        return !crystal.placements.getValue().equalsIgnoreCase("Protocol") || mc.world.getBlockState(above.up()).isAir();
    }

    private static boolean hasCrystalSpot(BlockPos position) {
        return WorldUtils.getBlock(position) == Blocks.OBSIDIAN && hasAirAbove(position) && WorldUtils.isCrystalPlaceable(position.up());
    }

    private static boolean isCovered(BlockPos position) {
        for (Direction direction : Direction.values()) {
            if (direction == Direction.DOWN) continue;
            if (WorldUtils.isCrystalPlaceable(position.offset(direction))) return false;
        }

        return true;
    }

    private static boolean hasOpenSide(BlockPos position) {
        for (Direction direction : Direction.values()) {
            if (!direction.getAxis().isHorizontal()) continue;
            if (WorldUtils.isCrystalPlaceable(position.offset(direction))) return true;
        }

        return false;
    }
}