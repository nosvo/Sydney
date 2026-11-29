package me.aidan.sydney.modules.impl.hud;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.impl.RenderOverlayEvent;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.modules.impl.client.HUDModule;
import me.aidan.sydney.settings.impl.*;
import me.aidan.sydney.utils.color.ColorUtils;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Formatting;

import java.awt.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ModuleListHudModule extends HudElement {
    public CategorySetting moduleListCategory = new CategorySetting("ModuleList", "The settings for the client's list of enabled modules.");
    public BooleanSetting moduleList = new BooleanSetting("ModuleList", "Enabled", "Renders every enabled module in an organized list.", new CategorySetting.Visibility(moduleListCategory), true);
    public BooleanSetting metaData = new BooleanSetting("MetaData", "Whether or not to show module metadata in the module list.", new CategorySetting.Visibility(moduleListCategory), true);
    public ModeSetting moduleColorMode = new ModeSetting("ModuleColor", "Color", "The color mode for the modules on the list.", new CategorySetting.Visibility(moduleListCategory), "Default", new String[]{"Default", "Rainbow", "Random"});
    public ModeSetting moduleListSorting = new ModeSetting("ModuleListSorting", "Sorting", "The sorting for the modules on the list.", new CategorySetting.Visibility(moduleListCategory), "Width", new String[]{"Width", "Alphabetical"});

    private List<ModuleEntry> moduleEntries = new ArrayList<>();

    public ModuleListHudModule(HUDModule hud) {
        super(hud);
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null) return;

        if (moduleList.getValue()) {
            Comparator<Module> widthComparator = Comparator.comparingInt(m -> -Sydney.FONT_MANAGER.getWidth(getModuleText(m)));
            Comparator<Module> alphabeticalComparator = Comparator.comparing(Module::getName);

            Set<String> alive = new HashSet<>();
            List<Module> modules = new ArrayList<>();

            for (Module module : Sydney.MODULE_MANAGER.getModules()) {
                if (!module.drawn.getValue()) continue;

                if (module.isToggled() || animator.peek("module", module.getName(), "w") > 0.5f) {
                    alive.add(module.getName());
                    modules.add(module);
                }
            }

            modules.sort(moduleListSorting.getValue().equalsIgnoreCase("Width") ? widthComparator : alphabeticalComparator);

            List<ModuleEntry> entries = new ArrayList<>();
            for (Module module : modules) {
                entries.add(new ModuleEntry(module, getModuleText(module)));
            }

            animator.prune("module", alive);
            moduleEntries = entries;
        } else {
            animator.prune("module", new HashSet<>());
            moduleEntries = new ArrayList<>();
        }
    }

    @Override
    public void render(RenderOverlayEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (!moduleList.getValue()) return;

        float potionOffset = hud.getPotions().getModuleListOffset();

        int enabledIndex = 0;
        for (ModuleEntry entry : moduleEntries) {
            String name = entry.module().getName();
            boolean toggled = entry.module().isToggled();

            float width = animator.smooth("module", name, "w", toggled ? Sydney.FONT_MANAGER.getWidth(entry.text()) + 2 : 0, 0);

            float row;
            if (toggled) {
                row = animator.smooth("module", name, "row", enabledIndex);
                enabledIndex++;
            } else {
                row = animator.peek("module", name, "row");
            }

            float x = mc.getWindow().getScaledWidth() - width;
            float y = 2 + potionOffset + (row * Sydney.FONT_MANAGER.getHeight());

            drawModuleText(entry.module(), event.getContext(), entry.text(), x, y);
        }
    }

    private void drawModuleText(Module module, DrawContext context, String text, float x, float y) {
        Color color = hud.getHudColor(y);
        if (moduleColorMode.getValue().equalsIgnoreCase("Rainbow")) {
            long index = ((long) y / Sydney.FONT_MANAGER.getHeight()) * (hud.getColor().rainbowOffset.getValue().longValue() * 10L);
            color = ColorUtils.getOffsetRainbow(index);
        } else if (moduleColorMode.getValue().equals("Random")) {
            color = ColorUtils.getHashColor(module.getName());
        }

        hud.drawText(context, text, x, y, (moduleColorMode.getValue().equals("Rainbow") || (moduleColorMode.getValue().equals("Default") && hud.getColor().colorMode.getValue().equals("Rainbow"))) && hud.getColor().rainbowMode.getValue().equals("Horizontal"), color);
    }

    private String getModuleText(Module module) {
        return module.getName() + (module.getMetaData().isEmpty() || !metaData.getValue() ? "" : Formatting.GRAY + " [" + Formatting.WHITE + module.getMetaData() + Formatting.GRAY + "]");
    }

    public record ModuleEntry(Module module, String text) {}
}
