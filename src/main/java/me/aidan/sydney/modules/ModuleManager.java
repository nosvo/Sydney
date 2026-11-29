package me.aidan.sydney.modules;

import it.unimi.dsi.fastutil.objects.Reference2ReferenceOpenHashMap;
import lombok.Getter;
import me.aidan.sydney.Sydney;
import me.aidan.sydney.events.SubscribeEvent;
import me.aidan.sydney.events.impl.BindStateEvent;
import me.aidan.sydney.settings.Setting;
import me.aidan.sydney.settings.SettingGroup;
import me.aidan.sydney.utils.IMinecraft;
import org.reflections.Reflections;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Getter
public class ModuleManager implements IMinecraft {
    private final List<Module> modules = new ArrayList<>();
    private final Map<Class<? extends Module>, Module> moduleClasses = new Reference2ReferenceOpenHashMap<>();

    public ModuleManager() {
        Sydney.EVENT_HANDLER.subscribe(this);

        try {
            for (Class<?> clazz : new Reflections("me.aidan.sydney.modules.impl").getSubTypesOf(Module.class)) {
                if (clazz.getAnnotation(RegisterModule.class) == null) continue;
                Module module = (Module) clazz.getDeclaredConstructor().newInstance();

                for (Field field : module.getClass().getDeclaredFields()) {
                    if (!Setting.class.isAssignableFrom(field.getType()) && !SettingGroup.class.isAssignableFrom(field.getType())) continue;
                    if (!field.canAccess(module)) field.setAccessible(true);

                    if (Setting.class.isAssignableFrom(field.getType())) {
                        module.getSettings().add((Setting) field.get(module));
                        continue;
                    }

                    SettingGroup group = (SettingGroup) field.get(module);
                    if (group != null) module.getSettings().addAll(group.getSettings());
                }

                module.getSettings().add(0, module.drawn);
                module.getSettings().add(1, module.activation);
                module.getSettings().add(module.bind);

                modules.add(module);
                moduleClasses.put(module.getClass(), module);
            }
        } catch (NoSuchMethodException | InstantiationException | IllegalAccessException | InvocationTargetException exception) {
            Sydney.LOGGER.error("Failed to register the client's modules!", exception);
        }

        modules.sort(Comparator.comparing(Module::getName));
    }

    @SubscribeEvent
    public void onBindState(BindStateEvent event) {
        modules.stream()
                .filter(m -> m.getBind() != 0 && m.getBind() == event.getKey())
                .forEach(m -> {
                    switch (m.getActivation().getValue()) {
                        case "Hold" -> m.setToggled(event.isPressed());
                        case "Reverse" -> m.setToggled(!event.isPressed());
                        default -> {
                            if (event.isPressed()) m.setToggled(!m.isToggled());
                        }
                    }
                });
    }

    public List<Module> getModules(Module.Category category) {
        return modules.stream().filter(m -> m.getCategory() == category).toList();
    }

    public Module getModule(String name) {
        return modules.stream().filter(m -> m.getName().equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    @SuppressWarnings("unchecked")
    public <T extends Module> T getModule(Class<T> clazz) {
        return (T) moduleClasses.get(clazz);
    }
}
