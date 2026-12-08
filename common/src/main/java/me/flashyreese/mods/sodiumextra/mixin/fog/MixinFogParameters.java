package me.flashyreese.mods.sodiumextra.mixin.fog;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import me.flashyreese.mods.sodiumextra.client.fog.FogDistanceHelper;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FogParameters.class)
public abstract class MixinFogParameters {
    @Shadow
    @Final
    private float renderStart;

    @Shadow
    @Final
    private float renderEnd;

    @ModifyReturnValue(method = "cullDistance", at = @At("RETURN"))
    private float sodiumExtra$useRenderDistanceForPlanarFog(float distance) {
        // Planar fog uses view depth. Chunks farther from the camera can still be visible at an angle.
        if (FogDistanceHelper.isPlanarRenderDistanceEncoded(this.renderStart, this.renderEnd)) {
            return Float.POSITIVE_INFINITY;
        }

        return distance;
    }
}
