package me.flashyreese.mods.sodiumextra.mixin.reduce_resolution_on_mac;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Window;
import me.flashyreese.mods.sodiumextra.client.util.MacReducedResolution;
import net.minecraft.client.Minecraft;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import java.nio.IntBuffer;

@Mixin(RenderTarget.class)
public class MixinRenderTarget {
    @Shadow
    public int viewWidth;

    @Shadow
    public int viewHeight;

    // Fallback for when the main target is presented through vanilla's shader blit (Sodium
    // normally replaces it, see MacReducedResolution#presentScaled). Vanilla blits the target into
    // a viewport of the window's render size, which with a reduced resolution only covers the
    // bottom-left part of the drawable, so stretch the blit to the full drawable instead.
    @ModifyArgs(method = "_blitToScreen", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/GlStateManager;_viewport(IIII)V"))
    private void sodiumExtra$scalePresentation(Args args) {
        Minecraft minecraft = Minecraft.getInstance();
        Window window = minecraft == null ? null : minecraft.getWindow();

        if (window == null || !MacReducedResolution.isEnabled()) {
            return;
        }

        // Only the main render target is reduced.
        if ((Object) this != minecraft.getMainRenderTarget()) {
            return;
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer drawableWidth = stack.mallocInt(1);
            IntBuffer drawableHeight = stack.mallocInt(1);

            if (!MacReducedResolution.getDrawableSize(window.getWindow(), drawableWidth, drawableHeight)) {
                return;
            }

            int width = drawableWidth.get(0);
            int height = drawableHeight.get(0);

            if (width <= this.viewWidth && height <= this.viewHeight) {
                return;
            }

            args.set(2, width);
            args.set(3, height);
        }
    }
}
