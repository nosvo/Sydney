package me.aidan.sydney.utils.rotations;

import lombok.Getter;
import lombok.Setter;
import me.aidan.sydney.modules.Module;

@Getter @Setter
public class Rotation {
    private float yaw, pitch;
    private final Module module;
    private final int priority;
    private long time;

    public Rotation(float yaw, float pitch, int priority) {
        float[] fixed = RotationUtils.sanitize(yaw, pitch);
        this.yaw = fixed[0];
        this.pitch = fixed[1];
        this.module = null;
        this.priority = priority;
        this.time = System.currentTimeMillis();
    }

    public Rotation(float yaw, float pitch, Module module, int priority) {
        float[] fixed = RotationUtils.sanitize(yaw, pitch);
        this.yaw = fixed[0];
        this.pitch = fixed[1];
        this.module = module;
        this.priority = priority;
        this.time = System.currentTimeMillis();
    }
}