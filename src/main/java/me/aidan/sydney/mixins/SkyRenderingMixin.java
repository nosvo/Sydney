package me.aidan.sydney.mixins;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.modules.impl.visuals.NoRenderModule;
import net.minecraft.client.render.Fog;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRendering.class)
public class SkyRenderingMixin {
    @Inject(method = "renderSun", at = @At("HEAD"), cancellable = true)
    private void renderSun(float alpha, VertexConsumerProvider vertexConsumers, MatrixStack matrices, CallbackInfo info) {
        if (isEnabled(true)) info.cancel();
    }

    @Inject(method = "renderMoon", at = @At("HEAD"), cancellable = true)
    private void renderMoon(int phase, float alpha, VertexConsumerProvider vertexConsumers, MatrixStack matrices, CallbackInfo info) {
        if (isEnabled(true)) info.cancel();
    }

    @Inject(method = "renderStars", at = @At("HEAD"), cancellable = true)
    private void renderStars(Fog fog, float brightness, MatrixStack matrices, CallbackInfo info) {
        if (isEnabled(false)) info.cancel();
    }

    private boolean isEnabled(boolean celestials) {
        if (Sydney.MODULE_MANAGER == null) return false;

        NoRenderModule module = Sydney.MODULE_MANAGER.getModule(NoRenderModule.class);
        return module.isToggled() && (celestials ? module.celestials.getValue() : module.stars.getValue());
    }
}
