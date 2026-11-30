package me.aidan.sydney.modules.impl.visuals;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.RenderWorldEvent;
import me.aidan.sydney.events.impl.TickEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.settings.impl.*;
import me.aidan.sydney.utils.color.ColorUtils;
import me.aidan.sydney.utils.graphics.Renderer3D;
import me.aidan.sydney.utils.minecraft.PositionUtils;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;

import java.awt.*;
import java.util.ArrayList;

@RegisterModule(name = "PhaseESP", description = "Renders ESP on blocks which have a safe base.", category = Module.Category.VISUALS)
public class PhaseESPModule extends Module {
    public ModeSetting fill = new ModeSetting("Fill", "The mode for the fill rendering on the phase blocks.", "Normal", new String[]{"None", "Normal"});
    public NumberSetting fillHeight = new NumberSetting("FillHeight", "The height of the fill rendering on the phase blocks.", new ModeSetting.Visibility(fill, "Normal"), 1.0, -2.0, 2.0);
    public ModeSetting outline = new ModeSetting("Outline", "The mode for the outline rendering on the phase blocks.", "Normal", new String[]{"None", "Normal"});
    public NumberSetting outlineHeight = new NumberSetting("OutlineHeight", "The height of the outline rendering on the phase blocks.", new ModeSetting.Visibility(outline, "Normal"), 1.0, -2.0, 2.0);

    public CategorySetting bedrock = new CategorySetting("Bedrock", "Renders blocks with a bedrock base.", true);
    public ColorSetting bedrockFillColor = new ColorSetting("BedrockFillColor", "Fill", "The color for the fill rendering of bedrock base blocks.", new CategorySetting.Visibility(bedrock), new ColorSetting.Color(new Color(0, 255, 0, ColorUtils.getDefaultFillColor().getColor().getAlpha()), false, false));
    public ColorSetting bedrockOutlineColor = new ColorSetting("BedrockOutlineColor", "Outline", "The color for the outline rendering of bedrock base blocks.", new CategorySetting.Visibility(bedrock), new ColorSetting.Color(new Color(0, 255, 0, ColorUtils.getDefaultOutlineColor().getColor().getAlpha()), false, false));

    public CategorySetting obsidian = new CategorySetting("Obsidian", "Renders blocks with an obsidian base.", true);
    public ColorSetting obsidianFillColor = new ColorSetting("ObsidianFillColor", "Fill", "The color for the fill rendering of obsidian base blocks.", new CategorySetting.Visibility(obsidian), new ColorSetting.Color(new Color(255, 255, 0, ColorUtils.getDefaultFillColor().getColor().getAlpha()), false, false));
    public ColorSetting obsidianOutlineColor = new ColorSetting("ObsidianOutlineColor", "Outline", "The color for the outline rendering of obsidian base blocks.", new CategorySetting.Visibility(obsidian), new ColorSetting.Color(new Color(255, 255, 0, ColorUtils.getDefaultOutlineColor().getColor().getAlpha()), false, false));

    public CategorySetting air = new CategorySetting("Air", "Renders blocks with an air base.", true);
    public ColorSetting airFillColor = new ColorSetting("AirFillColor", "Fill", "The color for the fill rendering of air base blocks.", new CategorySetting.Visibility(air), new ColorSetting.Color(new Color(255, 0, 0, ColorUtils.getDefaultFillColor().getColor().getAlpha()), false, false));
    public ColorSetting airOutlineColor = new ColorSetting("AirOutlineColor", "Outline", "The color for the outline rendering of air base blocks.", new CategorySetting.Visibility(air), new ColorSetting.Color(new Color(255, 0, 0, ColorUtils.getDefaultOutlineColor().getColor().getAlpha()), false, false));

    private enum PhaseType {
        BEDROCK, OBSIDIAN, AIR
    }

    private ArrayList<PhaseBlock> phaseBlocks = new ArrayList<>();

    @SubscribeEvent
    public void onTick(TickEvent event) {
        if(getNull()) return;

        ArrayList<PhaseBlock> phaseBlocks = new ArrayList<>();
        BlockPos playerPos = PositionUtils.getFlooredPosition(mc.player);

        for(Direction direction : Direction.values()) {
            if(!direction.getAxis().isHorizontal()) continue;

            BlockPos offsetPos = playerPos.offset(direction);
            if(mc.world.getBlockState(offsetPos).getBlock() != Blocks.BEDROCK && mc.world.getBlockState(offsetPos).getBlock() != Blocks.OBSIDIAN) continue;

            PhaseType type = getPhaseType(offsetPos);
            if(type != null) {
                phaseBlocks.add(new PhaseBlock(new Box(offsetPos), type));
            }
        }

        this.phaseBlocks.clear();
        this.phaseBlocks.addAll(phaseBlocks);
    }

    @SubscribeEvent
    public void onRenderWorld(RenderWorldEvent event) {
        if(getNull() || phaseBlocks.isEmpty()) return;

        for(PhaseBlock phaseBlock : phaseBlocks) {
            Box filledBox = new Box(phaseBlock.box().minX, phaseBlock.box().minY, phaseBlock.box().minZ, phaseBlock.box().maxX, phaseBlock.box().minY + fillHeight.getValue().doubleValue(), phaseBlock.box().maxZ);
            Box outlinedBox = new Box(phaseBlock.box().minX, phaseBlock.box().minY, phaseBlock.box().minZ, phaseBlock.box().maxX, phaseBlock.box().minY + outlineHeight.getValue().doubleValue(), phaseBlock.box().maxZ);

            if (fill.getValue().equalsIgnoreCase("Normal")) Renderer3D.renderBox(event.getMatrices(), filledBox, getFillColor(phaseBlock.type()));

            if (outline.getValue().equalsIgnoreCase("Normal")) Renderer3D.renderBoxOutline(event.getMatrices(), outlinedBox, getOutlineColor(phaseBlock.type()));
        }
    }

    private Color getFillColor(PhaseType type) {
        return switch (type) {
            case BEDROCK -> bedrockFillColor.getColor();
            case OBSIDIAN -> obsidianFillColor.getColor();
            default -> airFillColor.getColor();
        };
    }

    private Color getOutlineColor(PhaseType type) {
        return switch (type) {
            case BEDROCK -> bedrockOutlineColor.getColor();
            case OBSIDIAN -> obsidianOutlineColor.getColor();
            default -> airOutlineColor.getColor();
        };
    }

    private PhaseType getPhaseType(BlockPos pos) {
        if(mc.world.getBlockState(pos.down()).getBlock() == Blocks.BEDROCK && bedrock.getValue()) return PhaseType.BEDROCK;
        if(mc.world.getBlockState(pos.down()).getBlock() == Blocks.OBSIDIAN && obsidian.getValue()) return PhaseType.OBSIDIAN;
        if(mc.world.getBlockState(pos.down()).getBlock() == Blocks.AIR && air.getValue()) return PhaseType.AIR;
        return null;
    }

    public record PhaseBlock(Box box, PhaseType type) { }
}
