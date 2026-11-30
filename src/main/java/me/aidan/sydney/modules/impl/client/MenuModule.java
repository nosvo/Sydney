package me.aidan.sydney.modules.impl.client;

import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.settings.impl.CategorySetting;

@RegisterModule(name = "Menu", description = "Replaces the default title screen with the client's custom main menu screen.", category = Module.Category.CLIENT, persistent = true, drawn = false)
public class MenuModule extends Module {
    public CategorySetting mainMenu = new CategorySetting("MainMenu", "Replaces Minecraft's default main menu.", true);
}
