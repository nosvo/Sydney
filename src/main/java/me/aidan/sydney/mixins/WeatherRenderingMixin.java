package me.aidan.sydney.mixins;

import me.aidan.sydney.Sydney;
import me.aidan.sydney.modules.impl.visuals.NoRenderModule;
import net.minecraft.client.render.WeatherRendering;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WeatherRendering.class)
public class WeatherRenderingMixin {
    @Inject(method = "getPrecipitationAt", at = @At("HEAD"), cancellable = true)
    private void getPrecipitationAt(World world, BlockPos pos, CallbackInfoReturnable<Biome.Precipitation> info) {
        NoRenderModule module = Sydney.MODULE_MANAGER == null ? null : Sydney.MODULE_MANAGER.getModule(NoRenderModule.class);
        if (module == null || !module.isToggled()) return;

        info.setReturnValue(switch (module.weather.getValue()) {
            case "Rain" -> Biome.Precipitation.RAIN;
            case "Snow" -> Biome.Precipitation.SNOW;
            default -> Biome.Precipitation.NONE;
        });
    }
}
