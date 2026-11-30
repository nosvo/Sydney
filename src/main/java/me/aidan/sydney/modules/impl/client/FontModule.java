package me.aidan.sydney.modules.impl.client;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.SettingChangeEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.settings.impl.*;
import me.aidan.sydney.utils.font.FontRenderer;

import java.awt.*;

@RegisterModule(name = "Font", description = "Manages the client and the game's font rendering.", category = Module.Category.CLIENT, drawn = false)
public class FontModule extends Module {
    public BooleanSetting customFont = new BooleanSetting("CustomFont", "Enabled", "Enables custom font rendering.", true);
    public NumberSetting size = new NumberSetting("Size", "The size of the custom font that will be rendered.", 16, 8, 48);
    public NumberSetting softness = new NumberSetting("Softness", "Smooths glyph edges.", 0.0f, 0.0f, 1.5f);
    public NumberSetting contrast = new NumberSetting("Contrast", "Adjusts glyph edge contrast.", 0.0f, 0.0f, 2.0f);
    public ModeSetting style = new ModeSetting("Style", "The style that will be used in the font's rendering.", "Plain", new String[]{"Plain", "Bold", "Italic", "BoldItalic"});
    public BooleanSetting global = new BooleanSetting("Global", "Applies the custom font rendering on every part of the game.", true);
    public ModeSetting shadowMode = new ModeSetting("ShadowMode", "Mode", "The way that the shadow will be rendered.", "Default", new String[]{"None", "Default", "Custom"});
    public NumberSetting shadowOffset = new NumberSetting("ShadowOffset", "Offset", "The shadow offset is rounded to whole pixels to keep it crisp.", new ModeSetting.Visibility(shadowMode, "Custom"), 1.0f, -2.0f, 2.0f);

    public CategorySetting offsetsCategory = new CategorySetting("Offsets", "Allows you to offset the custom font rendering to make it render perfectly.");
    public NumberSetting xOffset = new NumberSetting("XOffset", "The offset that will be applied to the font on the X axis.", new CategorySetting.Visibility(offsetsCategory), 0, -10, 10);
    public NumberSetting yOffset = new NumberSetting("YOffset", "The offset that will be applied to the font on the Y axis.", new CategorySetting.Visibility(offsetsCategory), 0, -10, 10);
    public NumberSetting widthOffset = new NumberSetting("WidthOffset", "The offset that will be applied to the font on the X axis.", new CategorySetting.Visibility(offsetsCategory), 0, -10, 10);
    public NumberSetting heightOffset = new NumberSetting("HeightOffset", "The font's offset on the Y axis.", new CategorySetting.Visibility(offsetsCategory), 0, -10, 10);

    @SubscribeEvent
    public void onSettingChange(SettingChangeEvent event) {
        if (event.getSetting() == size || event.getSetting() == softness || event.getSetting() == contrast || event.getSetting() == style) {
            updateFontRenderer();
        }
    }

    @Override
    public void onEnable() {
        updateFontRenderer();
    }

    private void updateFontRenderer() {
        FontRenderer previous = Sydney.FONT_MANAGER.getFontRenderer();
        FontRenderer updated = new FontRenderer(new Font[]{new Font("Arial", style.getValue().equalsIgnoreCase("BoldItalic") ? Font.BOLD | Font.ITALIC : style.getValue().equalsIgnoreCase("Bold") ? Font.BOLD : style.getValue().equalsIgnoreCase("Italic") ? Font.ITALIC : Font.PLAIN, size.getValue().intValue())}, size.getValue().floatValue() / 2.0f, 256, 5, softness.getValue().floatValue(), contrast.getValue().floatValue());
        Sydney.FONT_MANAGER.setFontRenderer(updated);
        if (previous != null) previous.close();
    }
}
