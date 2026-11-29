package me.aidan.sydney.modules.impl.visuals;

import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.PlayerPopEvent;
import me.aidan.sydney.events.impl.RenderWorldEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.settings.impl.ColorSetting;
import me.aidan.sydney.settings.impl.ModeSetting;
import me.aidan.sydney.settings.impl.NumberSetting;
import me.aidan.sydney.utils.animations.Easing;
import me.aidan.sydney.utils.color.ColorUtils;
import me.aidan.sydney.utils.graphics.Renderer3D;
import me.aidan.sydney.utils.minecraft.StaticPlayerEntity;

import java.awt.*;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@RegisterModule(name = "PopChams", description = "Renders chams when an entity pops a totem.", category = Module.Category.VISUALS)
public class PopChamsModule extends Module {
    public NumberSetting duration = new NumberSetting("Duration", "The duration for the pop chams fade.", 1500, 0, 5000);
    public BooleanSetting shine = new BooleanSetting("Shine", "Adds a shine effect to the pop chams.", false);
    public BooleanSetting extraLayer = new BooleanSetting("ExtraLayer", "Renders the extra skin layer (hat, jacket, sleeves, pants) on the pop chams.", true);
    public ModeSetting mode = new ModeSetting("Mode", "The rendering that will be applied to the pop chams.", "Both", new String[]{"Fill", "Outline", "Both"});
    public ColorSetting fillColor = new ColorSetting("FillColor", "The color used for the fill rendering.", new ModeSetting.Visibility(mode, "Fill", "Both"), ColorUtils.getDefaultFillColor());
    public ColorSetting outlineColor = new ColorSetting("OutlineColor", "The color used for the outline rendering.", new ModeSetting.Visibility(mode, "Outline", "Both"), ColorUtils.getDefaultOutlineColor());

    private final List<Pop> pops = new CopyOnWriteArrayList<>();

    @SubscribeEvent
    public void onPlayerPop(PlayerPopEvent event) {
        if (event.getPlayer() == mc.player) return;
        pops.add(new Pop(new StaticPlayerEntity(event.getPlayer()), System.currentTimeMillis()));
    }

    @SubscribeEvent
    public void onRenderWorld(RenderWorldEvent event) {
        int length = duration.getValue().intValue();
        long now = System.currentTimeMillis();

        pops.removeIf(pop -> now - pop.startTime() > length);
        if (getNull() || pops.isEmpty()) return;

        boolean fill = mode.getValue().equals("Fill") || mode.getValue().equals("Both");
        boolean outline = mode.getValue().equals("Outline") || mode.getValue().equals("Both");

        for (Pop pop : pops) {
            if (!Renderer3D.isFrustumVisible(pop.model().getBoundingBox())) continue;

            float ease = 1.0f - Easing.toDelta(pop.startTime(), length);
            Color fillFade = ColorUtils.getColor(fillColor.getColor(), (int) (fillColor.getColor().getAlpha() * ease));
            Color outlineFade = ColorUtils.getColor(outlineColor.getColor(), (int) (outlineColor.getColor().getAlpha() * ease));

            pop.model().render(event, fill, fillFade, outline, outlineFade, shine.getValue(), extraLayer.getValue());
        }
    }

    private record Pop(StaticPlayerEntity model, long startTime) {}
}