package me.aidan.sydney.mixins;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.modules.impl.visuals.NoRenderModule;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public class WorldMixin {
    @Inject(method = "getRainGradient", at = @At("HEAD"), cancellable = true)
    private void getRainGradient(float delta, CallbackInfoReturnable<Float> info) {
        NoRenderModule module = getNoRender();
        if (module == null || !module.isToggled()) return;

        info.setReturnValue(module.weather.getValue().equals("Clear") ? 0.0f : 1.0f);
    }

    @Inject(method = "getThunderGradient", at = @At("HEAD"), cancellable = true)
    private void getThunderGradient(float delta, CallbackInfoReturnable<Float> info) {
        NoRenderModule module = getNoRender();
        if (module == null || !module.isToggled() || !module.weather.getValue().equals("Clear")) return;

        info.setReturnValue(0.0f);
    }

    private NoRenderModule getNoRender() {
        if (!((Object) this instanceof ClientWorld) || Sydney.MODULE_MANAGER == null) return null;
        return Sydney.MODULE_MANAGER.getModule(NoRenderModule.class);
    }
}
