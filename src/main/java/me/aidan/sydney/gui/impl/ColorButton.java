package me.aidan.sydney.gui.impl;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.gui.ClickGuiScreen;
import me.aidan.sydney.modules.impl.client.ColorModule;
import me.aidan.sydney.gui.api.Button;
import me.aidan.sydney.gui.api.Frame;
import me.aidan.sydney.settings.impl.ColorSetting;
import me.aidan.sydney.utils.color.ColorUtils;
import me.aidan.sydney.utils.graphics.Renderer2D;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;

import java.awt.*;

public class ColorButton extends Button {
    private final ColorSetting setting;
    private boolean open = false;
    private boolean hoveringHue = false, hoveringColor = false, hoveringAlpha = false, hoveringCopy = false, hoveringPaste = false, hoveringSync = false, hoveringRainbow = false;
    private boolean draggingHue = false, draggingColor = false, draggingAlpha = false;

    private final int pickerHeight = 84;
    private final int sliderHeight = 6;
    private static final int COLOR_GRID = 12;
    private static final int HUE_GRID = 16;
    private static final int ALPHA_GRID = 16;
    private static final float TILE_GAP = 1.0f;
    private static final Color HOVER_COLOR = new Color(255, 255, 255, 110);

    private float[] hsb;

    public ColorButton(ColorSetting setting, Frame parent, int height) {
        super(setting, parent, height, setting.getDescription());
        this.setting = setting;
        hsb = Color.RGBtoHSB(setting.getColor().getRed(), setting.getColor().getGreen(), setting.getColor().getBlue(), null);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        Color outlineColor = Color.BLACK;

        Sydney.FONT_MANAGER.drawTextWithShadow(context, setting.getTag(), getX() + getTextPadding() + 1, getY() + 2, Color.WHITE);

        Renderer2D.renderQuad(context.getMatrices(), getX() + getWidth() - getPadding() - 9, getY() + 2, getX() + getWidth() - getPadding() - 1, getY() + getParent().getHeight() - 3, ColorUtils.getColor(setting.getColor(), 255));
        Renderer2D.renderOutline(context.getMatrices(), getX() + getWidth() - getPadding() - 9, getY() + 2, getX() + getWidth() - getPadding() - 1, getY() + getParent().getHeight() - 3, outlineColor);

        if(open) {
            int offset = getParent().getHeight();

            float pickerWidth = getWidth() - getPadding() * 2 - 2;
            float left = getX() + getPadding() + 1;
            float right = left + pickerWidth;

            float top = getY() + offset;
            float bottom = top + pickerHeight;
            float cellW = (pickerWidth - (COLOR_GRID - 1) * TILE_GAP) / COLOR_GRID;
            float cellH = (pickerHeight - (COLOR_GRID - 1) * TILE_GAP) / COLOR_GRID;

            for(int row = 0; row < COLOR_GRID; row++) {
                for(int col = 0; col < COLOR_GRID; col++) {
                    float x = left + col * (cellW + TILE_GAP);
                    float y = top + row * (cellH + TILE_GAP);
                    Renderer2D.renderQuad(context.getMatrices(), x, y, x + cellW, y + cellH, Color.getHSBColor(hsb[0], col / (COLOR_GRID - 1f), 1.0f - row / (COLOR_GRID - 1f)));
                }
            }
            hoveringColor = isHoveringComponent(mouseX, mouseY, left, top, right, bottom);

            int selCol = MathHelper.clamp(Math.round(hsb[1] * (COLOR_GRID - 1)), 0, COLOR_GRID - 1);
            int selRow = MathHelper.clamp(Math.round((1.0f - hsb[2]) * (COLOR_GRID - 1)), 0, COLOR_GRID - 1);

            if(hoveringColor) {
                int hovCol = MathHelper.clamp((int) ((mouseX - left) / (cellW + TILE_GAP)), 0, COLOR_GRID - 1);
                int hovRow = MathHelper.clamp((int) ((mouseY - top) / (cellH + TILE_GAP)), 0, COLOR_GRID - 1);
                if(hovCol != selCol || hovRow != selRow) renderHover(context.getMatrices(), left + hovCol * (cellW + TILE_GAP), top + hovRow * (cellH + TILE_GAP), cellW, cellH);
            }
            renderSelection(context.getMatrices(), left + selCol * (cellW + TILE_GAP), top + selRow * (cellH + TILE_GAP), cellW, cellH);

            if(draggingColor) {
                int col = MathHelper.clamp((int) ((mouseX - left) / (cellW + TILE_GAP)), 0, COLOR_GRID - 1);
                int row = MathHelper.clamp((int) ((mouseY - top) / (cellH + TILE_GAP)), 0, COLOR_GRID - 1);
                hsb[1] = col / (COLOR_GRID - 1f);
                hsb[2] = 1.0f - row / (COLOR_GRID - 1f);
                setColor(hsb);
            }

            offset += pickerHeight + 2;

            top = getY() + offset;
            bottom = top + sliderHeight;
            float hueCellW = (pickerWidth - (HUE_GRID - 1) * TILE_GAP) / HUE_GRID;

            for(int i = 0; i < HUE_GRID; i++) {
                float x = left + i * (hueCellW + TILE_GAP);
                Renderer2D.renderQuad(context.getMatrices(), x, top, x + hueCellW, bottom, Color.getHSBColor(i / (float) HUE_GRID, 1.0f, 1.0f));
            }
            hoveringHue = isHoveringComponent(mouseX, mouseY, left, top, right, bottom);

            int selHue = MathHelper.clamp((int) (hsb[0] * HUE_GRID), 0, HUE_GRID - 1);

            if(hoveringHue) {
                int hov = MathHelper.clamp((int) ((mouseX - left) / (hueCellW + TILE_GAP)), 0, HUE_GRID - 1);
                if(hov != selHue) renderHover(context.getMatrices(), left + hov * (hueCellW + TILE_GAP), top, hueCellW, sliderHeight);
            }
            renderSelection(context.getMatrices(), left + selHue * (hueCellW + TILE_GAP), top, hueCellW, sliderHeight);

            if(draggingHue) {
                int i = MathHelper.clamp((int) ((mouseX - left) / (hueCellW + TILE_GAP)), 0, HUE_GRID - 1);
                hsb[0] = i / (float) HUE_GRID;
                setColor(hsb);
            }

            offset += sliderHeight + 2;

            top = getY() + offset;
            bottom = top + sliderHeight;
            float alphaCellW = (pickerWidth - (ALPHA_GRID - 1) * TILE_GAP) / ALPHA_GRID;

            for(int i = 0; i < ALPHA_GRID; i++) {
                float x = left + i * (alphaCellW + TILE_GAP);
                int alpha = Math.round(255 * i / (ALPHA_GRID - 1f));
                Renderer2D.renderQuad(context.getMatrices(), x, top, x + alphaCellW, bottom, Color.BLACK);
                Renderer2D.renderQuad(context.getMatrices(), x, top, x + alphaCellW, bottom, ColorUtils.getColor(setting.getColor(), alpha));
            }
            hoveringAlpha = isHoveringComponent(mouseX, mouseY, left, top, right, bottom);

            int selAlpha = MathHelper.clamp(Math.round(setting.getAlpha() / 255.0f * (ALPHA_GRID - 1)), 0, ALPHA_GRID - 1);

            if(hoveringAlpha) {
                int hov = MathHelper.clamp((int) ((mouseX - left) / (alphaCellW + TILE_GAP)), 0, ALPHA_GRID - 1);
                if(hov != selAlpha) renderHover(context.getMatrices(), left + hov * (alphaCellW + TILE_GAP), top, alphaCellW, sliderHeight);
            }
            renderSelection(context.getMatrices(), left + selAlpha * (alphaCellW + TILE_GAP), top, alphaCellW, sliderHeight);

            if(draggingAlpha) {
                int i = MathHelper.clamp((int) ((mouseX - left) / (alphaCellW + TILE_GAP)), 0, ALPHA_GRID - 1);
                setColor(hsb, Math.round(255 * i / (ALPHA_GRID - 1f)));
            }

            offset += sliderHeight + 2;

            Renderer2D.renderQuad(context.getMatrices(), getX() + getPadding() + 1, getY() + offset, getX() + (getWidth()/2f) - 0.5f, getY() + offset + getParent().getHeight(), ClickGuiScreen.getButtonColor(getY(), 100));
            Sydney.FONT_MANAGER.drawTextWithShadow(context, "Copy", getX() + getPadding() + (getWidth()/4) - 1 - Sydney.FONT_MANAGER.getWidth("Copy")/2, getY() + offset + 2, Color.WHITE);
            hoveringCopy = isHoveringComponent(mouseX, mouseY, getX() + getPadding() + 1, getY() + offset, getX() + (getWidth()/2f) - 0.5f, getY() + offset + getParent().getHeight());

            Renderer2D.renderQuad(context.getMatrices(), getX() + (getWidth()/2f) + 0.5f, getY() + offset, getX() + getWidth() - getPadding() - 1, getY() + offset + getParent().getHeight(), ClickGuiScreen.getButtonColor(getY(), 100));
            Sydney.FONT_MANAGER.drawTextWithShadow(context, "Paste", getX() + (getWidth()/2) + (getWidth()/4) - 1 - Sydney.FONT_MANAGER.getWidth("Paste")/2, getY() + offset + 2, Color.WHITE);
            hoveringPaste = isHoveringComponent(mouseX, mouseY, getX() + (getWidth()/2f) + 0.5f, getY() + offset, getX() + getWidth() - getPadding() - 1, getY() + offset + getParent().getHeight());

            offset += this.getParent().getHeight() + 1;

            if(setting.isSync()) Renderer2D.renderQuad(context.getMatrices(), getX() + getPadding() + 1, getY() + offset, getX() + getWidth() - getPadding() - 1, getY() + offset + getParent().getHeight(), ClickGuiScreen.getButtonColor(getY(), 100));
            Sydney.FONT_MANAGER.drawTextWithShadow(context, "Sync", getX() + (getWidth()/2) - Sydney.FONT_MANAGER.getWidth("Sync")/2, getY() + offset + 2, Color.WHITE);
            hoveringSync = isHoveringComponent(mouseX, mouseY, getX() + getPadding() + 1, getY() + offset, getX() + getWidth() - getPadding() - 1, getY() + offset + getParent().getHeight());

            offset += this.getParent().getHeight() + 1;

            if(setting.isRainbow()) Renderer2D.renderQuad(context.getMatrices(), getX() + getPadding() + 1, getY() + offset, getX() + getWidth() - getPadding() - 1, getY() + offset + getParent().getHeight(), ClickGuiScreen.getButtonColor(getY(), 100));
            Sydney.FONT_MANAGER.drawTextWithShadow(context, "Rainbow", getX() + (getWidth()/2) - Sydney.FONT_MANAGER.getWidth("Rainbow")/2, getY() + offset + 2, Color.WHITE);
            hoveringRainbow = isHoveringComponent(mouseX, mouseY, getX() + getPadding() + 1, getY() + offset, getX() + getWidth() - getPadding() - 1, getY() + offset + getParent().getHeight());

            offset += this.getParent().getHeight() + 1;
        }
    }

    @Override
    public void mouseClicked(double mouseX, double mouseY, int button) {
        if(isHovering(mouseX, mouseY) && button == 1) {
            open = !open;
            playClickSound();
        }

        if(button == 0) {
            if(hoveringHue) draggingHue = true;
            if(hoveringColor) draggingColor = true;
            if(hoveringAlpha) draggingAlpha = true;

            if(hoveringCopy) {
                Sydney.CLICK_GUI.setColorClipboard(setting.getValue().getColor());
                playClickSound();
            }
            if(hoveringPaste && Sydney.CLICK_GUI.getColorClipboard() != null) {
                setting.setColor(Sydney.CLICK_GUI.getColorClipboard());
                hsb = Color.RGBtoHSB(setting.getColor().getRed(), setting.getColor().getGreen(), setting.getColor().getBlue(), null);
                playClickSound();
            }
            if(setting != Sydney.MODULE_MANAGER.getModule(ColorModule.class).color && hoveringSync) {
                setting.setSync(!setting.isSync());
                playClickSound();
            }
            if(hoveringRainbow) {
                setting.setRainbow(!setting.isRainbow());
                playClickSound();
            }
        }
    }

    @Override
    public void mouseReleased(double mouseX, double mouseY, int button) {
        draggingHue = false;
        draggingColor = false;
        draggingAlpha = false;
    }

    @Override
    public int getHeight() {
        return open ? getParent().getHeight() + pickerHeight + 2 + (sliderHeight + 2) * 2 + (getParent().getHeight() + 1) * 3 : getParent().getHeight();
    }

    @Override
    public boolean isHovering(double mouseX, double mouseY) {
        return getX() + getPadding() <= mouseX && getY() <= mouseY && getX() + getWidth() - getPadding() > mouseX && getY() + getParent().getHeight() > mouseY;
    }

    private boolean isHoveringComponent(double mouseX, double mouseY, double left, double top, double right, double bottom) {
        return left <= mouseX && top <= mouseY && right > mouseX && bottom > mouseY;
    }

    private void renderSelection(MatrixStack matrices, float x, float y, float w, float h) {
        Renderer2D.renderOutline(matrices, x - 1, y - 1, x + w + 1, y + h + 1, Color.BLACK);
        Renderer2D.renderOutline(matrices, x, y, x + w, y + h, Color.WHITE);
    }

    private void renderHover(MatrixStack matrices, float x, float y, float w, float h) {
        Renderer2D.renderOutline(matrices, x, y, x + w, y + h, HOVER_COLOR);
    }

    private void setColor(float[] hsb) {
        setColor(hsb, setting.getAlpha());
    }

    private void setColor(float[] hsb, int alpha) {
        Color color = new Color(Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]));
        setting.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha));
    }
}