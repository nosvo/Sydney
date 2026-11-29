package me.aidan.sydney.utils.minecraft;

import com.mojang.authlib.GameProfile;
import me.aidan.sydney.events.impl.RenderWorldEvent;
import me.aidan.sydney.mixins.accessors.LimbAnimatorAccessor;
import me.aidan.sydney.mixins.accessors.LivingEntityAccessor;
import me.aidan.sydney.utils.IMinecraft;
import me.aidan.sydney.utils.graphics.ModelRenderer;
import me.aidan.sydney.utils.mixins.ILivingEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.awt.*;
import java.util.UUID;

public class StaticPlayerEntity extends OtherClientPlayerEntity implements IMinecraft {
    public StaticPlayerEntity(PlayerEntity player) {
        super(mc.world, new GameProfile(UUID.randomUUID(), player.getName().getString()));

        ((ILivingEntity) this).sydney$setStaticPlayerEntity(true);

        copyPositionAndRotation(player);
        prevYaw = getYaw();
        prevPitch = getPitch();
        headYaw = player.headYaw;
        prevHeadYaw = headYaw;
        bodyYaw = player.bodyYaw;
        prevBodyYaw = bodyYaw;

        setSneaking(player.isSneaking());

        limbAnimator.setSpeed(player.limbAnimator.getSpeed());
        ((LimbAnimatorAccessor) limbAnimator).setPos(player.limbAnimator.getPos());

        setPose(player.getPose());
        setSwimming(player.isSwimming());
        touchingWater = player.isTouchingWater();

        getDataTracker().set(PLAYER_MODEL_PARTS, player.getDataTracker().get(PLAYER_MODEL_PARTS));

        float leaning = player.getLeaningPitch(1.0f);
        ((LivingEntityAccessor) this).setLeaningPitch(leaning);
        ((LivingEntityAccessor) this).setLastLeaningPitch(leaning);
    }

    public void render(RenderWorldEvent event, boolean fill, Color fillColor, boolean outline, Color outlineColor) {
        render(event, fill, fillColor, outline, outlineColor, false, true);
    }

    public void render(RenderWorldEvent event, boolean fill, Color fillColor, boolean outline, Color outlineColor, boolean shine) {
        render(event, fill, fillColor, outline, outlineColor, shine, true);
    }

    public void render(RenderWorldEvent event, boolean fill, Color fillColor, boolean outline, Color outlineColor, boolean shine, boolean extraLayer) {
        ModelRenderer.renderModel(this, true, 1.0f, event.getTickDelta(), new ModelRenderer.Render(fill, fillColor, outline, outlineColor, shine, extraLayer));
    }
}