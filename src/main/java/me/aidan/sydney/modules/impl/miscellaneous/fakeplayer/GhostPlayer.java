    package me.aidan.sydney.modules.impl.miscellaneous.fakeplayer;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;

public class GhostPlayer extends OtherClientPlayerEntity {
    private float movement = 0.0f;

    public GhostPlayer(ClientWorld world, GameProfile profile) {
        super(world, profile);
    }

    public void setMovement(float movement) {
        this.movement = movement;
    }

    @Override
    public void tick() {
        super.tick();

        if (movement <= 0.0f) return;

        limbAnimator.updateLimbs(Math.min(movement * 4.0f, 1.0f), 0.4f, isBaby() ? 3.0f : 1.0f);
        movement = 0.0f;
    }
}
