package me.aidan.sydney.gui.impl;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.gui.ClickGuiScreen;
import me.aidan.sydney.gui.api.Button;
import me.aidan.sydney.gui.api.Frame;
import me.aidan.sydney.settings.impl.CategorySetting;
import me.aidan.sydney.utils.graphics.Renderer2D;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Formatting;

import java.awt.*;

public class CategoryButton extends Button {
    private final CategorySetting setting;

    public CategoryButton(CategorySetting setting, Frame parent, int height) {
        super(setting, parent, height, setting.getDescription());
        this.setting = setting;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        boolean enabled = setting.getValue();
        if (setting.isToggleable() && enabled) {
            Renderer2D.renderQuad(context.getMatrices(), getX() + getPadding() + 1, getY(), getX() + getWidth() - getPadding() - 1, getY() + getHeight() - 1, ClickGuiScreen.getButtonColor(getY(), 100));
        }

        String label = setting.isToggleable() && !enabled ? Formatting.GRAY + setting.getTag() : setting.getTag();
        Sydney.FONT_MANAGER.drawTextWithShadow(context, label, getX() + getTextPadding() + 1, getY() + 2, Color.WHITE);
        Sydney.FONT_MANAGER.drawTextWithShadow(context, setting.isOpen() ? "-" : "+", getX() + getWidth() - getTextPadding() - 1 - Sydney.FONT_MANAGER.getWidth(setting.isOpen() ? "-" : "+"), getY() + 2, Color.WHITE);
    }

    @Override
    public void mouseClicked(double mouseX, double mouseY, int button) {
        if (!isHovering(mouseX, mouseY)) return;

        if (button == 0 && setting.isToggleable()) {
            setting.setValue(!setting.getValue());
            playClickSound();
        } else if (button == 1) {
            setting.setOpen(!setting.isOpen());
            playClickSound();
        }
    }
}
