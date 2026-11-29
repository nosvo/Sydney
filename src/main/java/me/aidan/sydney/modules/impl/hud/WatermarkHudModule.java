package me.aidan.sydney.modules.impl.hud;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.modules.impl.client.HUDModule;
import me.aidan.sydney.events.impl.RenderOverlayEvent;
import me.aidan.sydney.settings.impl.*;
import net.minecraft.util.Formatting;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;

public class WatermarkHudModule extends HudElement {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public CategorySetting watermarkCategory = new CategorySetting("Watermark", "The settings for the client's watermark.");
    public BooleanSetting watermark = new BooleanSetting("Watermark", "Enabled", "Renders the client's name and version at the top left.", new CategorySetting.Visibility(watermarkCategory), true);
    public StringSetting watermarkText = new StringSetting("WatermarkText", "Text", "The client name that will be rendered.", new CategorySetting.Visibility(watermarkCategory), Sydney.MOD_NAME);
    public BooleanSetting watermarkVersion = new BooleanSetting("WatermarkVersion", "Version", "Renders the client's version after the name.", new CategorySetting.Visibility(watermarkCategory), true);
    public BooleanSetting watermarkMinecraftVersion = new BooleanSetting("WatermarkMinecraftVersion", "MinecraftVersion", "Renders the client's minecraft version after the version.", new CategorySetting.Visibility(watermarkCategory), false);
    public BooleanSetting watermarkRevision = new BooleanSetting("WatermarkRevision", "Revision", "Renders the client's git revision next to the version.", new BooleanSetting.Visibility(watermarkVersion, true), true);
    public BooleanSetting watermarkDate = new BooleanSetting("WatermarkDate", "Date", "Renders the current date in gray after the watermark.", new CategorySetting.Visibility(watermarkCategory), false);
    public BooleanSetting watermarkSync = new BooleanSetting("WatermarkSync", "ColorSync", "Uses the client's color for the version.", new CategorySetting.Visibility(watermarkCategory), false);

    public WatermarkHudModule(HUDModule hud) {
        super(hud);
    }

    @Override
    public void render(RenderOverlayEvent event) {
        if (mc.player == null) return;

        if (animator.visible("watermark", "text", watermark.getValue())) {
            String text = watermarkText.getValue() + (watermarkVersion.getValue() ? (watermarkSync.getValue() ? "" : hud.getColor().inversion.getValue() ? Formatting.GRAY : Formatting.WHITE) + " " + Sydney.MOD_VERSION + (watermarkMinecraftVersion.getValue() ? "-mc" + Sydney.MINECRAFT_VERSION : "") + (watermarkRevision.getValue() ? "+" + Sydney.GIT_REVISION + "." + Sydney.GIT_HASH : "") : "");

            if (watermarkDate.getValue()) {
                text += " " + Formatting.GRAY + LocalDate.now().format(DATE_FORMAT);
            }

            float p = animator.presence("watermark", "text", watermark.getValue());
            hud.drawText(event.getContext(), text, 2 - (1.0f - p) * (2 + Sydney.FONT_MANAGER.getWidth(text)), 2);
        } else {
            animator.prune("watermark", Set.of());
        }
    }
}
