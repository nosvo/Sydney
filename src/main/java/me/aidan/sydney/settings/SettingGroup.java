package me.aidan.sydney.settings;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

public abstract class SettingGroup {
    public List<Setting> getSettings() {
        List<Setting> settings = new ArrayList<>();

        for (Field field : getClass().getDeclaredFields()) {
            if (!Setting.class.isAssignableFrom(field.getType())) continue;
            if (!field.canAccess(this)) field.setAccessible(true);

            try {
                Setting setting = (Setting) field.get(this);
                if (setting != null) settings.add(setting);
            } catch (IllegalAccessException ignored) {
            }
        }

        return settings;
    }
}
