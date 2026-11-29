package me.aidan.sydney.mixins;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.modules.impl.visuals.DeathEffectsModule;
import net.minecraft.client.render.entity.LightningEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import java.awt.*;

@Mixin(LightningEntityRenderer.class)
public class LightningEntityRendererMixin {
    @ModifyArgs(method = "render(Lnet/minecraft/client/render/entity/state/LightningEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/LightningEntityRenderer;drawBranch(Lorg/joml/Matrix4f;Lnet/minecraft/client/render/VertexConsumer;FFIFFFFFFFZZZZ)V"))
    private void render$drawBranch(Args args) {
        DeathEffectsModule module = Sydney.MODULE_MANAGER.getModule(DeathEffectsModule.class);
        if (module.isToggled() && module.mode.getValue().equals("Lightning")) {
            Color color = module.color.getColor();

            args.set(7, color.getRed() / 255.0f);
            args.set(8, color.getGreen() / 255.0f);
            args.set(9, color.getBlue() / 255.0f);
        }
    }
}