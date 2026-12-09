package me.flashyreese.mods.sodiumextra.mixin.reduce_resolution_on_mac;

import com.mojang.blaze3d.platform.Window;
import me.flashyreese.mods.sodiumextra.client.util.MacReducedResolution;
import org.lwjgl.glfw.GLFW;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Approach is based on that used by RetiNo, by Julian Dunskus
 * https://github.com/juliand665/retiNO
 * Original is licensed under MIT
 * <p>
 * Code directly pulled from Canvas by grondag
 * https://github.com/grondag/canvas/blob/7e01cf333388bbeb7f31de55266e83c2d3252cae/src/main/java/grondag/canvas/mixin/MixinWindow.java
 * Licensed under Apache-2.0
 */
@Mixin(Window.class)
public class MixinWindow {
    @Shadow
    private int framebufferWidth;

    @Shadow
    private int framebufferHeight;

    @Redirect(at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwDefaultWindowHints()V"), method = "<init>", remap = false)
    private void sodiumExtra$onDefaultWindowHints() {
        GLFW.glfwDefaultWindowHints();

        // No GLFW_COCOA_RETINA_FRAMEBUFFER hint is requested: the drawable keeps its native backing
        // scale, the render size is reduced instead and presentation is scaled up to the drawable.
        // This behaves the same for a window NeoForge reuses from its early loading screen, which
        // was created before any window hint of ours could apply.
        MacReducedResolution.onWindowCreated();
    }

    // Startup: NeoForge may hand over a Retina early loading window whose framebuffer size does not
    // match what the window hints asked for, so the size has to be normalized here as well.
    @Inject(at = @At(value = "RETURN"), method = "refreshFramebufferSize")
    private void sodiumExtra$afterRefreshFramebufferSize(CallbackInfo ci) {
        this.sodiumExtra$applyRenderSize();
    }

    // Resizing and fullscreen transitions.
    @Inject(method = "onFramebufferResize", at = @At(value = "FIELD", target = "Lcom/mojang/blaze3d/platform/Window;framebufferHeight:I", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void sodiumExtra$afterFramebufferResize(long handle, int newWidth, int newHeight, CallbackInfo ci) {
        this.sodiumExtra$applyRenderSize();
    }

    @Unique
    private void sodiumExtra$applyRenderSize() {
        if (!MacReducedResolution.isEnabled()) {
            return;
        }

        // The framebuffer fields hold the raw drawable size at this point.
        int[] size = MacReducedResolution.computeRenderSize((Window) (Object) this, this.framebufferWidth, this.framebufferHeight);

        if (size == null) {
            return;
        }

        this.framebufferWidth = size[0];
        this.framebufferHeight = size[1];
    }
}
