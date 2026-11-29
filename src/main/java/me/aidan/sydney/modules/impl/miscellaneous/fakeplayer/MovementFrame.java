package me.aidan.sydney.modules.impl.miscellaneous.fakeplayer;

import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

public record MovementFrame(double x, double y, double z, float yaw, float pitch, float head, float body, Vec3d velocity, EntityPose pose) {
    public MovementFrame(PlayerEntity player) {
        this(player.getX(), player.getY(), player.getZ(),
                player.getYaw(), player.getPitch(), player.getHeadYaw(), player.getBodyYaw(),
                player.getVelocity(), player.getPose());
    }
}
