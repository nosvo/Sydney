package me.aidan.sydney.gui.api;

import lombok.Getter;
import lombok.Setter;
import me.aidan.sydney.Sydney;
import me.aidan.sydney.gui.ClickGuiScreen;
import me.aidan.sydney.modules.impl.client.ClickGuiModule;
import me.aidan.sydney.utils.color.ColorUtils;
import me.aidan.sydney.utils.graphics.Renderer2D;
import me.aidan.sydney.utils.text.FormattingUtils;
import net.minecraft.client.gui.DrawContext;

import java.awt.*;
import java.util.List;

@Getter @Setter
public class DescriptionFrame {
    private String description = "";
    private int x, y, width, height, dragX = 0, dragY = 0, textPadding = 3;
    private boolean dragging = false;

    public DescriptionFrame(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if(dragging) {
            setX(mouseX - dragX);
            setY(mouseY - dragY);
        }

        Color headerColor = ClickGuiScreen.getButtonColor(y, 100);
        Color bodyColor = ClickGuiScreen.getButtonColor(y, 80);

        Renderer2D.renderQuad(context.getMatrices(), x, y, x + width, y + height, headerColor);
        Sydney.FONT_MANAGER.drawTextWithShadow(context, "Description", x + textPadding, y + 2, Color.WHITE);
        if(!description.isEmpty()) {
            List<String> wrappedText = FormattingUtils.wrapText(description, width - textPadding*2);
            int bodyBottom = y + height + (wrappedText.size()*Sydney.FONT_MANAGER.getHeight()) + 4;

            Renderer2D.renderQuad(context.getMatrices(), x, y + height, x + width, bodyBottom, new Color(0, 0, 0, 80));

            Renderer2D.renderQuad(context.getMatrices(), x, y + height, x + 1, bodyBottom + 1, bodyColor);
            Renderer2D.renderQuad(context.getMatrices(), x + width - 1, y + height, x + width, bodyBottom + 1, bodyColor);
            Renderer2D.renderQuad(context.getMatrices(), x + 1, bodyBottom, x + width - 1, bodyBottom + 1, bodyColor);

            int i = 0;
            for(String s : wrappedText) {
                Sydney.FONT_MANAGER.drawTextWithShadow(context, s, x + textPadding, y + height + 2 + (Sydney.FONT_MANAGER.getHeight()*i), Color.WHITE);
                i++;
            }
        }
    }

    public void mouseClicked(double mouseX, double mouseY, int button) {
        if(isHovering(mouseX, mouseY)) {
            if(button == 0) {
                dragging = true;
                dragX = (int) (mouseX - getX());
                dragY = (int) (mouseY - getY());
            }
        }
    }

    public void mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            dragging = false;
        }
    }

    public boolean isHovering(double mouseX, double mouseY) {
        return x <= mouseX && y <= mouseY && x + width > mouseX && y + height > mouseY;
    }
}