package me.aidan.sydney.mixins;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.modules.impl.visuals.CameraModule;
import me.aidan.sydney.modules.impl.visuals.FreecamModule;
import me.aidan.sydney.modules.impl.visuals.NoRenderModule;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private boolean thirdPerson;

    @Shadow protected abstract void setPos(double x, double y, double z);

    @ModifyArgs(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;clipToSpace(F)F"))
    private void update(Args args) {
        CameraModule cameraModule = Sydney.MODULE_MANAGER.getModule(CameraModule.class);
        if (cameraModule.isToggled() && cameraModule.clip.getValue()) {
            args.set(0, cameraModule.distance.getValue().floatValue());
        }
    }

    @Inject(method = "clipToSpace", at = @At("HEAD"), cancellable = true)
    private void clipToSpace(float f, CallbackInfoReturnable<Float> info) {
        if (Sydney.MODULE_MANAGER.getModule(CameraModule.class).isToggled() && Sydney.MODULE_MANAGER.getModule(CameraModule.class).clip.getValue()) {
            info.setReturnValue(f);
        }
    }

    @Inject(method = "update", at = @At("TAIL"))
    private void update$smooth(BlockView area, Entity focusedEntity, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo info) {
        CameraModule cameraModule = Sydney.MODULE_MANAGER.getModule(CameraModule.class);
        if (!cameraModule.active()) return;
        if (Sydney.MODULE_MANAGER.getModule(FreecamModule.class).isToggled()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.getCameraEntity() != mc.player) return;
        if (mc.player.getAbilities().flying || !mc.options.getPerspective().isFirstPerson()) return;

        Vec3d position = ((Camera) (Object) this).getPos();
        Vec3d offset = cameraModule.getPosition(tickDelta).subtract(mc.player.getLerpedPos(tickDelta));

        setPos(position.x + offset.x, position.y + offset.y, position.z + offset.z);
    }

    @Inject(method = "getSubmersionType", at = @At("HEAD"), cancellable = true)
    private void getSubmersionType(CallbackInfoReturnable<CameraSubmersionType> info) {
        if (Sydney.MODULE_MANAGER.getModule(NoRenderModule.class).isToggled() && Sydney.MODULE_MANAGER.getModule(NoRenderModule.class).liquidOverlay.getValue()) {
            info.setReturnValue(CameraSubmersionType.NONE);
        }
    }

    @Inject(method = "update", at = @At("TAIL"))
    private void update$TAIL(BlockView area, Entity focusedEntity, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo info) {
        if (Sydney.MODULE_MANAGER.getModule(FreecamModule.class).isToggled()) {
            this.thirdPerson = true;
        }
    }

    @ModifyArgs(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V"))
    private void update$setRotation(Args args) {
        if (Sydney.MODULE_MANAGER.getModule(FreecamModule.class).isToggled()) {
            args.setAll(Sydney.MODULE_MANAGER.getModule(FreecamModule.class).getFreeYaw(), Sydney.MODULE_MANAGER.getModule(FreecamModule.class).getFreePitch());
        }
    }

    @ModifyArgs(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;setPos(DDD)V"))
    private void update$setPos(Args args) {
        if (Sydney.MODULE_MANAGER.getModule(FreecamModule.class).isToggled()) {
            args.setAll(Sydney.MODULE_MANAGER.getModule(FreecamModule.class).getFreeX(), Sydney.MODULE_MANAGER.getModule(FreecamModule.class).getFreeY(), Sydney.MODULE_MANAGER.getModule(FreecamModule.class).getFreeZ());
        }
    }
}
