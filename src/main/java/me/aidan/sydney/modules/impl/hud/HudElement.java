package me.aidan.sydney.modules.impl.hud;

import me.aidan.sydney.events.impl.RenderOverlayEvent;
import me.aidan.sydney.modules.impl.client.HUDModule;
import me.aidan.sydney.settings.Setting;
import me.aidan.sydney.settings.SettingGroup;
import me.aidan.sydney.utils.IMinecraft;
import me.aidan.sydney.utils.animations.HUDAnimator;
import net.minecraft.client.gui.DrawContext;

import java.awt.*;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

public abstract class HudElement implements IMinecraft {
    protected final HUDModule hud;
    protected final HUDAnimator animator = new HUDAnimator();
    private List<Setting> settings;

    protected HudElement(HUDModule hud) {
        this.hud = hud;
    }

    public List<Setting> getSettings() {
        if (settings == null) settings = collectSettings();
        return settings;
    }

    private List<Setting> collectSettings() {
        List<Setting> collected = new ArrayList<>();

        for (Field field : getClass().getDeclaredFields()) {
            if (!Setting.class.isAssignableFrom(field.getType()) && !SettingGroup.class.isAssignableFrom(field.getType())) continue;
            if (!field.canAccess(this)) field.setAccessible(true);

            try {
                if (Setting.class.isAssignableFrom(field.getType())) {
                    collected.add((Setting) field.get(this));
                    continue;
                }

                SettingGroup group = (SettingGroup) field.get(this);
                if (group != null) collected.addAll(group.getSettings());
            } catch (IllegalAccessException ignored) {
            }
        }

        return collected;
    }

    public void onTick() {}
    public void render(RenderOverlayEvent event) {}

    protected <T> List<T> withGhosts(List<T> previous, List<T> current, Function<T, String> id, UnaryOperator<T> ghost, Predicate<String> visible) {
        Set<String> currentIds = idsOf(current, id);
        List<T> result = new ArrayList<>(current);

        for (T entry : previous) {
            String key = id.apply(entry);

            if (currentIds.contains(key) || !visible.test(key)) continue;

            result.add(ghost.apply(entry));
        }

        return result;
    }

    protected <T> Set<String> idsOf(List<T> entries, Function<T, String> id) {
        Set<String> ids = new HashSet<>();

        for (T entry : entries) {
            ids.add(id.apply(entry));
        }

        return ids;
    }

    protected void drawSmoothText(DrawContext context, String group, String id, String text, float x, float y, Color color) {
        if (hud.getColor().isHorizontalRainbow()) {
            hud.drawText(context, text, x, y, color);
            return;
        }

        for (HUDAnimator.Segment segment : animator.segments(group, id, text)) {
            hud.drawText(context, segment.text(), x + segment.offset(), y, color);
        }
    }
}
