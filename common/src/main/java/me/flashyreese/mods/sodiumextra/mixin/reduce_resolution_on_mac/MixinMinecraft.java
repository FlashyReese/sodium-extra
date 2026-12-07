package me.flashyreese.mods.sodiumextra.mixin.reduce_resolution_on_mac;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import me.flashyreese.mods.sodiumextra.client.util.MacReducedResolution;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public class MixinMinecraft {
    @Shadow
    @Final
    public RenderTarget mainRenderTarget;

    // The main target is normally presented with the window's render size as both the source and
    // destination size (vanilla's shader blit, or Sodium's one-to-one framebuffer blit), which
    // only covers part of the window when the resolution is reduced. Present it stretched instead.
    @WrapOperation(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen(II)V"))
    private void sodiumExtra$presentMainTarget(RenderTarget target, int width, int height, Operation<Void> original) {
        if (target == this.mainRenderTarget && MacReducedResolution.presentScaled(target)) {
            return;
        }

        original.call(target, width, height);
    }
}
