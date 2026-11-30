package me.aidan.sydney.settings.impl;

import lombok.Getter;
import lombok.Setter;
import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.impl.SettingChangeEvent;
import me.aidan.sydney.settings.Setting;

@Getter @Setter
public class CategorySetting extends Setting {
    private boolean open = false;
    private final boolean toggleable;
    private final boolean defaultValue;
    private boolean value;

    public CategorySetting(String name, String description) {
        super(name, name, description, new Setting.Visibility());
        this.toggleable = false;
        this.value = true;
        this.defaultValue = true;
    }

    public CategorySetting(String name, String tag, String description) {
        super(name, tag, description, new Setting.Visibility());
        this.toggleable = false;
        this.value = true;
        this.defaultValue = true;
    }

    public CategorySetting(String name, String description, boolean value) {
        super(name, name, description, new Setting.Visibility());
        this.toggleable = true;
        this.value = value;
        this.defaultValue = value;
    }

    public CategorySetting(String name, String tag, String description, boolean value) {
        super(name, tag, description, new Setting.Visibility());
        this.toggleable = true;
        this.value = value;
        this.defaultValue = value;
    }

    public CategorySetting(String name, String description, Setting.Visibility visibility) {
        super(name, name, description, visibility);
        this.toggleable = false;
        this.value = true;
        this.defaultValue = true;
    }

    public CategorySetting(String name, String tag, String description, Setting.Visibility visibility) {
        super(name, tag, description, visibility);
        this.toggleable = false;
        this.value = true;
        this.defaultValue = true;
    }

    public boolean getValue() {
        return value;
    }

    public void setValue(boolean value) {
        if (this.value == value) return;
        this.value = value;
        Sydney.EVENT_HANDLER.post(new SettingChangeEvent(this));
    }

    public void resetValue() {
        this.value = defaultValue;
    }

    public static class Visibility extends Setting.Visibility {
        private final CategorySetting value;

        public Visibility(CategorySetting value) {
            super(value);
            this.value = value;
        }

        @Override
        public void update() {
            if (value.getVisibility() != null) {
                value.getVisibility().update();
                if (!value.getVisibility().isVisible()) {
                    setVisible(false);
                    return;
                }
            }

            setVisible(value.isOpen());
        }
    }
}
