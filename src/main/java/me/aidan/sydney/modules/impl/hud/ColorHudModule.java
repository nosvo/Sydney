package me.aidan.sydney.modules.impl.hud;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.modules.impl.client.HUDModule;
import me.aidan.sydney.settings.impl.*;
import me.aidan.sydney.utils.color.ColorUtils;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Formatting;

import java.awt.*;

public class ColorHudModule extends HudElement {
    public CategorySetting colorCategory = new CategorySetting("Color", "The settings for the coloring of the text.");
    public ModeSetting colorMode = new ModeSetting("Color", "The color that will be applied to the text.", new CategorySetting.Visibility(colorCategory), "Default", new String[]{"Default", "Rainbow", "Wave", "Custom"});
    public ColorSetting customColor = new ColorSetting("CustomColor", "The color that will be used for the Custom mode.", new ModeSetting.Visibility(colorMode, "Custom"), ColorUtils.getDefaultColor());
    public ModeSetting rainbowMode = new ModeSetting("Rainbow", "The mode for the HUD Rainbow.", new ModeSetting.Visibility(colorMode, "Rainbow"), "Vertical", new String[]{"Vertical", "Horizontal"});
    public NumberSetting rainbowOffset = new NumberSetting("RainbowOffset", "Offset", "The offset that will be applied to the rainbow.", new ModeSetting.Visibility(colorMode, "Rainbow", "Wave"), 10L, 1L, 50L);
    public BooleanSetting inversion = new BooleanSetting("Inversion", "Inverts primary and secondary colors.", new CategorySetting.Visibility(colorCategory), false);

    public ColorHudModule(HUDModule hud) {
        super(hud);
    }

    public boolean isHorizontalRainbow() {
        return colorMode.getValue().equals("Rainbow") && rainbowMode.getValue().equals("Horizontal");
    }

    public Formatting getPrimary() {
        return inversion.getValue() ? Formatting.GRAY : Formatting.RESET;
    }

    public Formatting getSecondary() {
        return inversion.getValue() ? Formatting.RESET : Formatting.WHITE;
    }

    public Color getHudColor(float offset) {
        if (colorMode.getValue().equalsIgnoreCase("Rainbow")) {
            long index = ((long) offset / Sydney.FONT_MANAGER.getHeight()) * (rainbowOffset.getValue().longValue() * 10L);
            return ColorUtils.getOffsetRainbow(index);
        } else if (colorMode.getValue().equalsIgnoreCase("Wave")) {
            long index = ((long) offset / Sydney.FONT_MANAGER.getHeight()) * (rainbowOffset.getValue().longValue() * 20L);
            return ColorUtils.getOffsetWave(ColorUtils.getGlobalColor(), index);
        } else if (colorMode.getValue().equalsIgnoreCase("Custom")) {
            return ColorUtils.getColor(customColor.getColor(), 255);
        }
        return ColorUtils.getGlobalColor();
    }

    public void drawText(DrawContext context, String text, float x, float y, Color color) {
        drawText(context, text, x, y, isHorizontalRainbow(), color);
    }

    public void drawText(DrawContext context, String text, float x, float y, boolean rainbow, Color color) {
        if (color == null) color = getHudColor(y);

        MatrixStack matrices = context.getMatrices();

        matrices.push();
        matrices.translate(x, y, 0);

        if (rainbow) {
            Sydney.FONT_MANAGER.drawRainbowString(context, text, 0, 0, rainbowOffset.getValue().longValue() * 5L);
        } else {
            Sydney.FONT_MANAGER.drawTextWithShadow(context, text, 0, 0, color);
        }

        matrices.pop();
    }
}
