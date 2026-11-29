package me.aidan.sydney.modules.impl.hud;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.impl.RenderOverlayEvent;
import me.aidan.sydney.modules.impl.client.HUDModule;
import me.aidan.sydney.settings.impl.*;
import me.aidan.sydney.utils.color.ColorUtils;
import me.aidan.sydney.utils.minecraft.EntityUtils;
import me.aidan.sydney.utils.text.FormattingUtils;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Formatting;

import java.awt.*;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class InformationHudModule extends HudElement {
    public CategorySetting informationCategory = new CategorySetting("Information", "The settings for information about the game and the client.");
    public BooleanSetting health = new BooleanSetting("Health", "Renders your current health in the middle of the screen.", new CategorySetting.Visibility(informationCategory), false);
    public BooleanSetting ping = new BooleanSetting("Ping", "Renders your current latency to the server in milliseconds.", new CategorySetting.Visibility(informationCategory), true);
    public BooleanSetting tps = new BooleanSetting("TPS", "Renders the server's current tick-rate.", new CategorySetting.Visibility(informationCategory), true);
    public BooleanSetting fps = new BooleanSetting("FPS", "Renders the game's frames per second counter.", new CategorySetting.Visibility(informationCategory), true);
    public BooleanSetting durability = new BooleanSetting("Durability", "Renders your held item durability.", new CategorySetting.Visibility(informationCategory), true);
    public ModeSetting speed = new ModeSetting("Speed", "Renders the speed that you are currently moving at.", new CategorySetting.Visibility(informationCategory), "Kilometers", new String[]{"None", "Meters", "Kilometers"});
    public BooleanSetting uptime = new BooleanSetting("Uptime", "Renders the uptime of the client.", new CategorySetting.Visibility(informationCategory), false);
    public BooleanSetting serverBrand = new BooleanSetting("ServerBrand", "Renders the brand of the server that you are currently on.", new CategorySetting.Visibility(informationCategory), false);
    public BooleanSetting informationSync = new BooleanSetting("InformationSync", "ColorSync", "Uses the client's color for the information elements.", new CategorySetting.Visibility(informationCategory), true);
    public BooleanSetting informationChatOffset = new BooleanSetting("InformationChatOffset", "ChatOffset", "Offsets the rendering when the chat is open.", new CategorySetting.Visibility(informationCategory), true);

    private final Map<String, InformationEntry> lastInformation = new HashMap<>();

    public InformationHudModule(HUDModule hud) {
        super(hud);
    }

    @Override
    public void render(RenderOverlayEvent event) {
        if (mc.player == null) return;

        renderUptime(event);

        MatrixStack matrices = event.getMatrices();
        DrawContext context = event.getContext();

        int offset = hud.getPotions().getRowCount();

        float chatOffset = informationChatOffset.getValue() ? hud.getChatOffset() : 0;
        float height = Sydney.FONT_MANAGER.getHeight();
        float screenWidth = mc.getWindow().getScaledWidth();
        float screenHeight = mc.getWindow().getScaledHeight();

        Set<String> alive = new HashSet<>();

        if (animator.visible("information", "health", health.getValue())) {
            float total = mc.player.getHealth() + mc.player.getAbsorptionAmount();
            String text = ColorUtils.getHealthColor(total) + new DecimalFormat("0").format(total);

            float p = animator.presence("information", "health", health.getValue());
            float width = animator.smooth("information", "health", "w", Sydney.FONT_MANAGER.getWidth(text));
            float baseY = screenHeight / 2 + 16;

            alive.add("health");

            Sydney.FONT_MANAGER.drawTextWithOutline(context, text, (int) (screenWidth / 2.0f - width / 2.0f), (int) (baseY + (1.0f - p) * (screenHeight - baseY)), Color.WHITE, Color.BLACK);
        }

        List<InformationEntry> informationEntries = new ArrayList<>();
        ItemStack held = mc.player.getMainHandStack();

        if (ping.getValue()) informationEntries.add(new InformationEntry("ping", getPrimary() + "Ping " + getSecondary() + Sydney.SERVER_MANAGER.getPing() + "ms"));
        if (fps.getValue()) informationEntries.add(new InformationEntry("fps", getPrimary() + "FPS " + getSecondary() + Sydney.RENDER_MANAGER.getFps()));

        if (durability.getValue() && held.isDamageable()) {
            int maxDamage = held.getMaxDamage();
            int remaining = maxDamage - held.getDamage();
            float ratio = Math.max(0.0f, Math.min(1.0f, remaining / (float) maxDamage));

            informationEntries.add(new InformationEntry("durability", "Durability " + remaining, new Color(1.0f - ratio, ratio, 0)));
        }

        if (!speed.getValue().equalsIgnoreCase("None")) informationEntries.add(new InformationEntry("speed", getPrimary() + "Speed " + getSecondary() + new DecimalFormat("0.00").format(EntityUtils.getSpeed(mc.player, speed.getValue().equalsIgnoreCase("Meters") ? EntityUtils.SpeedUnit.METERS : EntityUtils.SpeedUnit.KILOMETERS)) + (speed.getValue().equalsIgnoreCase("Meters") ? "m/s" : "km/h")));
        if (serverBrand.getValue()) informationEntries.add(new InformationEntry("brand", getPrimary() + "Brand " + getSecondary() + Sydney.SERVER_MANAGER.getServerBrand()));

        float tickRate = Sydney.SERVER_MANAGER.getTickRate();
        if (tps.getValue()) informationEntries.add(new InformationEntry("tps", getPrimary() + "TPS " + getSecondary() + (tickRate > 19.79 ? "20.00" : new DecimalFormat("00.00").format(tickRate))));

        informationEntries.sort(Comparator.comparingInt((InformationEntry e) -> Sydney.FONT_MANAGER.getWidth(e.text())).reversed());

        Set<String> presentKeys = new HashSet<>();
        for (InformationEntry entry : informationEntries) {
            presentKeys.add(entry.key());
            lastInformation.put(entry.key(), entry);
        }

        lastInformation.keySet().removeIf(key -> !presentKeys.contains(key) && animator.peek("information", key, "w") <= 0.5f);

        for (InformationEntry entry : informationEntries) {
            float row = animator.smooth("information", entry.key(), "row", offset);
            offset++;

            alive.add(entry.key());
            drawInformationEntry(context, entry, true, row, chatOffset);
        }

        for (InformationEntry entry : lastInformation.values()) {
            if (presentKeys.contains(entry.key())) continue;

            alive.add(entry.key());
            drawInformationEntry(context, entry, false, animator.peek("information", entry.key(), "row"), chatOffset);
        }

        animator.prune("information", alive);
    }

    private void renderUptime(RenderOverlayEvent event) {
        if (animator.visible("uptime", "text", uptime.getValue())) {
            String[] hms = FormattingUtils.formatSeconds((System.currentTimeMillis() - Sydney.UPTIME) / 1000);
            String text = "Uptime " + Formatting.WHITE + hms[0] + ":" + hms[1] + ":" + hms[2];

            float p = animator.presence("uptime", "text", uptime.getValue());
            float row = animator.smooth("uptime", "text", "row", hud.getWatermark().watermark.getValue() ? 1 : 0);

            hud.drawText(event.getContext(), text, 2 - (1.0f - p) * (2 + Sydney.FONT_MANAGER.getWidth(text)), 2 + (row * Sydney.FONT_MANAGER.getHeight()), informationSync.getValue() ? null : new Color(170, 170, 170));
        } else {
            animator.prune("uptime", Set.of());
        }
    }

    private void drawInformationEntry(DrawContext context, InformationEntry entry, boolean present, float row, float chatOffset) {
        float height = Sydney.FONT_MANAGER.getHeight();
        float y = mc.getWindow().getScaledHeight() - chatOffset - 2 - height - (height * row);
        Color base = informationSync.getValue() ? null : new Color(170, 170, 170);

        if (entry.valueColor() != null) {
            String label = "Durability ";
            String value = entry.text().substring(label.length());
            float labelWidth = Sydney.FONT_MANAGER.getWidth(label);

            float width = animator.smooth("information", entry.key(), "w", present ? labelWidth + Sydney.FONT_MANAGER.getWidth(value) + 2 : 0, 0);
            float x = mc.getWindow().getScaledWidth() - width;

            hud.drawText(context, getPrimary() + label, x, y, base);
            hud.drawText(context, value, x + labelWidth, y, false, entry.valueColor());
        } else {
            float width = animator.smooth("information", entry.key(), "w", present ? Sydney.FONT_MANAGER.getWidth(entry.text()) + 2 : 0, 0);

            hud.drawText(context, entry.text(), mc.getWindow().getScaledWidth() - width, y, base);
        }
    }

    private Formatting getPrimary() {
        return hud.getColor().getPrimary();
    }

    private Formatting getSecondary() {
        return hud.getColor().getSecondary();
    }

    public record InformationEntry(String key, String text, Color valueColor) {
        public InformationEntry(String key, String text) {
            this(key, text, null);
        }
    }
}
