package me.aidan.sydney.modules.impl.client;

import lombok.Getter;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.RenderOverlayEvent;
import me.aidan.sydney.events.impl.TickEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.modules.impl.hud.*;
import me.aidan.sydney.utils.animations.Animation;
import me.aidan.sydney.utils.animations.Easing;
import me.aidan.sydney.utils.graphics.Renderer2D;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;

import java.awt.*;
import java.util.List;

@Getter
@RegisterModule(name = "HUD", description = "Renders information about the game and the client on the screen.", category = Module.Category.CLIENT, toggled = true, drawn = false)
public class HUDModule extends Module {
    private final WatermarkHudModule watermark = new WatermarkHudModule(this);
    private final WelcomerHudModule welcomer = new WelcomerHudModule(this);
    private final ModuleListHudModule moduleList = new ModuleListHudModule(this);
    private final PlayerRadarHudModule playerRadar = new PlayerRadarHudModule(this);
    private final ItemsHudModule items = new ItemsHudModule(this);
    private final ArmorWarnerHudModule armorWarner = new ArmorWarnerHudModule(this);
    private final InformationHudModule information = new InformationHudModule(this);
    private final PotionsHudModule potions = new PotionsHudModule(this);
    private final PositionHudModule position = new PositionHudModule(this);
    private final ColorHudModule color = new ColorHudModule(this);

    private final Animation chatAnimation = new Animation(300, Easing.Method.EASE_OUT_CUBIC);
    private float chatOffset;

    public HUDModule() {
        for (HudElement element : getElements()) {
            getSettings().addAll(element.getSettings());
        }
    }

    private List<HudElement> getElements() {
        return List.of(watermark, welcomer, moduleList, playerRadar, items, armorWarner, information, potions, position, color);
    }

    @SubscribeEvent
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;

        for (HudElement element : getElements()) {
            element.onTick();
        }
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderOverlayEvent event) {
        if (mc.player == null) return;

        chatOffset = chatAnimation.get(mc.currentScreen instanceof ChatScreen ? 14 : 0);

        Renderer2D.renderQuad(event.getMatrices(), 2, mc.getWindow().getScaledHeight() - chatOffset, mc.getWindow().getScaledWidth() - 2, mc.getWindow().getScaledHeight() + 12 - chatOffset, new Color(0, 0, 0, (int) (mc.options.getTextBackgroundOpacity().getValue() * 255)));

        watermark.render(event);
        welcomer.render(event);
        armorWarner.render(event);
        moduleList.render(event);
        playerRadar.render(event);
        items.render(event);
        potions.render(event);
        information.render(event);
        position.render(event);
    }

    public void drawText(DrawContext context, String text, float x, float y) {
        drawText(context, text, x, y, null);
    }

    public void drawText(DrawContext context, String text, float x, float y, Color color) {
        this.color.drawText(context, text, x, y, color);
    }

    public void drawText(DrawContext context, String text, float x, float y, boolean rainbow, Color color) {
        this.color.drawText(context, text, x, y, rainbow, color);
    }

    public Color getHudColor(float offset) {
        return color.getHudColor(offset);
    }
}
