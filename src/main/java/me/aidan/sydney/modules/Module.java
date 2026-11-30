package me.aidan.sydney.modules;

import lombok.Getter;
import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.impl.ToggleModuleEvent;
import me.aidan.sydney.modules.impl.miscellaneous.NotificationsModule;
import me.aidan.sydney.settings.Setting;
import me.aidan.sydney.settings.impl.*;
import me.aidan.sydney.utils.IMinecraft;
import me.aidan.sydney.utils.animations.Animation;
import me.aidan.sydney.utils.animations.Easing;
import me.aidan.sydney.utils.chat.ChatUtils;
import net.minecraft.util.Formatting;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

@Getter
public abstract class Module implements IMinecraft {
    private final String name, description;
    private final Category category;

    private final boolean persistent;
    private boolean toggled;
    private final List<Setting> settings;

    public BooleanSetting drawn;
    public ModeSetting activation;
    public BindSetting bind;

    private final Animation animationOffset;

    public Module() {
        RegisterModule annotation = getClass().getAnnotation(RegisterModule.class);

        name = annotation.name();
        description = annotation.description();
        category = annotation.category();
        persistent = annotation.persistent();
        toggled = annotation.toggled();
        settings = new ArrayList<>();
        animationOffset = new Animation(300, Easing.Method.EASE_OUT_CUBIC);

        drawn = new BooleanSetting("Drawn", "Renders the module's name on the HUD's module list.", annotation.drawn());
        activation = new ModeSetting("Activation", "How the bind activates the module: toggles it, holds it enabled or holds it disabled.", "Toggle", new String[]{"Toggle", "Hold", "Reverse"});
        bind = new BindSetting("Bind", "The keybind that activates the module.", annotation.bind());

        if (persistent) toggled = true;
        if (toggled) {
            Sydney.EVENT_HANDLER.subscribe(this);
        }
    }

    public boolean getNull() {
        return (mc.player == null || mc.world == null);
    }

    public void onEnable() {}
    public void onDisable() {}

    public boolean onCommand(String[] args) {
        return false;
    }

    public List<String> getSubCommands() {
        return List.of();
    }

    public String getMetaData() {
        return "";
    }

    public void setToggled(boolean toggled) {
        setToggled(toggled, true);
    }

    public void setToggled(boolean toggled, boolean notify) {
        if (persistent) return;
        if (toggled == this.toggled) return;

        this.toggled = toggled;
        Sydney.EVENT_HANDLER.post(new ToggleModuleEvent(this, this.toggled));

        if (this.toggled) {
            animationOffset.setEasing(Easing.Method.EASE_OUT_CUBIC);

            if (notify && shouldNotify()) sendToggleMessage(true);

            onEnable();
            if (this.toggled) Sydney.EVENT_HANDLER.subscribe(this);
        } else {
            animationOffset.setEasing(Easing.Method.EASE_IN_CUBIC);

            Sydney.EVENT_HANDLER.unsubscribe(this);
            onDisable();

            if (notify && shouldNotify()) sendToggleMessage(false);
        }
    }

    private void sendToggleMessage(boolean enabled) {
        Sydney.CHAT_MANAGER.message(
                String.valueOf(ChatUtils.getPrimary()) + Formatting.BOLD + name + Formatting.RESET
                        + " " + ChatUtils.getSecondary()
                        + (enabled ? Formatting.GREEN + "enabled" : Formatting.RED + "disabled"),
                "toggle-" + getName().toLowerCase()
        );
    }

    private boolean shouldNotify() {
        return Sydney.MODULE_MANAGER.getModule(NotificationsModule.class).modules.getValue();
    }

    public int getBind() {
        return bind.getValue();
    }

    public void setBind(int bind) {
        this.bind.setValue(bind);
    }

    public void resetValues() {
        for (Setting uncastedSetting : settings) {
            if (uncastedSetting instanceof CategorySetting setting) setting.resetValue();
            if (uncastedSetting instanceof BooleanSetting setting) setting.resetValue();
            if (uncastedSetting instanceof NumberSetting setting) setting.resetValue();
            if (uncastedSetting instanceof ModeSetting setting) setting.resetValue();
            if (uncastedSetting instanceof StringSetting setting) setting.resetValue();
            if (uncastedSetting instanceof BindSetting setting) setting.resetValue();
            if (uncastedSetting instanceof WhitelistSetting setting) setting.clear();
            if (uncastedSetting instanceof ColorSetting setting) setting.resetValue();
        }
    }

    public Setting getSetting(String name) {
        return settings.stream()
                .filter(s -> s.getName().equalsIgnoreCase(name))
                .filter(s -> !(s instanceof CategorySetting category) || category.isToggleable())
                .findFirst()
                .orElse(null);
    }

    @Getter
    public enum Category {
        COMBAT("Combat"),
        MISCELLANEOUS("Miscellaneous"),
        VISUALS("Visuals"),
        MOVEMENT("Movement"),
        PLAYER("Player"),
        CLIENT("Client");

        private final String name;

        Category(String name) {
            this.name = name;
        }
    }
}
