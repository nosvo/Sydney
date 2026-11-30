package me.aidan.sydney.modules.impl.visuals;

import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.RegisterModule;
import me.aidan.sydney.settings.impl.BooleanSetting;
import me.aidan.sydney.settings.impl.CategorySetting;
import me.aidan.sydney.settings.impl.ColorSetting;
import me.aidan.sydney.settings.impl.NumberSetting;

import java.awt.*;

@RegisterModule(name = "EntityModifier", description = "Lets you customize the rendering of entities.", category = Module.Category.VISUALS)
public class EntityModifierModule extends Module {
    public CategorySetting players = new CategorySetting("Players", "Modifies player rendering.", true);
    public ColorSetting playerColor = new ColorSetting("PlayerColor", "Color", "The color that will be applied to the player models.", new CategorySetting.Visibility(players), new ColorSetting.Color(new Color(255, 255, 255, 255), false, false));
    public NumberSetting playerScale = new NumberSetting("PlayerScale", "Scale", "The scale that will be applied to the player models.", new CategorySetting.Visibility(players), 1.0, 0.0, 10.0);

    public CategorySetting crystals = new CategorySetting("Crystals", "Modifies crystal rendering.", true);
    public ColorSetting crystalColor = new ColorSetting("CrystalColor", "Color", "The color that will be applied to the crystal models.", new CategorySetting.Visibility(crystals), new ColorSetting.Color(new Color(255, 255, 255, 255), false, false));
    public NumberSetting crystalScale = new NumberSetting("CrystalScale", "Scale", "The scale that will be applied to the crystal models.", new CategorySetting.Visibility(crystals), 1.0, 0.0, 10.0);
    public NumberSetting crystalSpeed = new NumberSetting("CrystalSpeed", "Speed", "The modifier that will be applied to the speed of crystal rotations.", new CategorySetting.Visibility(crystals), 1.0f, 0.0f, 10.0f);
    public NumberSetting crystalBounce = new NumberSetting("CrystalBounce", "Bounce", "The modifier that will be applied to the bouncing of crystals.", new CategorySetting.Visibility(crystals), 1.0f, 0.0f, 10.0f);

    public CategorySetting items = new CategorySetting("Items", "Modifies item rendering.", true);
    public ColorSetting itemColor = new ColorSetting("ItemColor", "Color", "The color that will be applied to the item models.", new CategorySetting.Visibility(items), new ColorSetting.Color(new Color(255, 255, 255, 255), false, false));
    public BooleanSetting itemGlobal = new BooleanSetting("ItemGlobal", "Global", "Applies the modifications to every single item regardless of where it is.", new CategorySetting.Visibility(items), false);
}
