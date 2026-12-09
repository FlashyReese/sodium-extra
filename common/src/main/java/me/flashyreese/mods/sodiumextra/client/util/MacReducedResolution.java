package me.flashyreese.mods.sodiumextra.client.util;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.pipeline.RenderTarget;
import me.flashyreese.mods.sodiumextra.client.SodiumExtraClientMod;
import net.caffeinemc.mods.sodium.client.compatibility.workarounds.Workarounds;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/**
 * Implements "Reduce Resolution on macOS".
 * <p>
 * The game renders at half of the window's physical (backing-store) resolution and the main
 * render target is stretched over the window's drawable when it is presented. On a Retina
 * display the physical resolution is twice the logical window size, so the game renders at the
 * logical size. On a display without a HiDPI backing scale the physical resolution equals the
 * window size, so the game renders at half of it.
 * <p>
 * The window's framebuffer size reported by GLFW is deliberately not used to decide the render
 * size, only as an upper bound. Depending on the macOS version and window hints, GLFW may report
 * a Retina backing size for a drawable that is actually at the logical size, and NeoForge reuses
 * an early loading window that was created before any window hint of ours could apply. The
 * display's content scale is unaffected by all of that and is used instead.
 */
public final class MacReducedResolution {
    /**
     * Whether the option is active for the current window. The option is read once when the
     * window is created, so changing it requires a restart.
     */
    private static boolean enabledForWindow;

    private static boolean loggedPresentation;

    private MacReducedResolution() {
    }

    public static boolean isEnabled() {
        return enabledForWindow;
    }

    /**
     * Called when the window is being created, before any framebuffer size is known.
     */
    public static void onWindowCreated() {
        enabledForWindow = Util.getPlatform() == Util.OS.OSX
                && SodiumExtraClientMod.options().extraSettings.reduceResolutionOnMac;
    }

    /**
     * @param framebufferWidth  The raw framebuffer width reported for the window
     * @param framebufferHeight The raw framebuffer height reported for the window
     * @return The size the game should render at, or {@code null} if the window has no usable size
     */
    public static int[] computeRenderSize(Window window, int framebufferWidth, int framebufferHeight) {
        if (framebufferWidth <= 0 || framebufferHeight <= 0) {
            return null;
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer windowWidth = stack.mallocInt(1);
            IntBuffer windowHeight = stack.mallocInt(1);
            GLFW.glfwGetWindowSize(window.getWindow(), windowWidth, windowHeight);

            int winWidth = windowWidth.get(0);
            int winHeight = windowHeight.get(0);

            // Query GLFW directly: on Cocoa, the framebuffer callback can run before
            // Minecraft's logical window-size callback.
            if (winWidth <= 0 || winHeight <= 0) {
                return null;
            }

            if (!enabledForWindow) {
                return new int[]{framebufferWidth, framebufferHeight};
            }

            float monitorScale = getMonitorScale(window, stack);
            float scale = getBackingScale(winWidth, winHeight, framebufferWidth, framebufferHeight, monitorScale);

            // Half of the window's physical resolution.
            int width = Math.max(1, Math.round(winWidth * scale * 0.5F));
            int height = Math.max(1, Math.round(winHeight * scale * 0.5F));

            // Never render larger than the drawable itself.
            int renderWidth = Math.min(width, framebufferWidth);
            int renderHeight = Math.min(height, framebufferHeight);

            SodiumExtraClientMod.logger().debug(
                    "Reduce Resolution on macOS: window {}x{}, drawable {}x{}, monitor scale {}, backing scale {} -> rendering {}x{}",
                    winWidth, winHeight, framebufferWidth, framebufferHeight,
                    monitorScale, scale, renderWidth, renderHeight);

            return new int[]{renderWidth, renderHeight};
        }
    }

    /**
     * Presents a reduced main render target stretched over the window's drawable.
     * <p>
     * Vanilla draws the main target to the screen with a fullscreen quad whose viewport is the
     * window's render size, and Sodium replaces that with a framebuffer blit that copies the
     * target one-to-one using the same size. Neither scales a reduced target up: without this,
     * the image only covers the bottom-left part of the window. So the target is presented here
     * directly and the normal presentation is skipped.
     *
     * @return {@code true} if the target was presented, {@code false} if the normal presentation must be used
     */
    public static boolean presentScaled(RenderTarget target) {
        if (!isEnabled()) {
            return false;
        }

        // With this driver workaround active, Sodium falls back to vanilla's shader blit because
        // framebuffer blits can crash on those drivers when unfocused. That path is scaled by the
        // viewport instead (see the RenderTarget mixin), so leave it alone here.
        if (Workarounds.isWorkaroundEnabled(Workarounds.Reference.INTEL_FRAMEBUFFER_BLIT_CRASH_WHEN_UNFOCUSED)) {
            return false;
        }

        Window window = Minecraft.getInstance().getWindow();
        int drawableWidth;
        int drawableHeight;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer width = stack.mallocInt(1);
            IntBuffer height = stack.mallocInt(1);
            if (!getDrawableSize(window.getWindow(), width, height)) {
                return false;
            }
            drawableWidth = width.get(0);
            drawableHeight = height.get(0);
        }

        if (drawableWidth <= target.viewWidth && drawableHeight <= target.viewHeight) {
            return false;
        }

        // Color masks and the scissor test apply to framebuffer blits; ensure the default
        // framebuffer is bound for drawing and every pixel and channel can be written.
        GlStateManager._disableScissorTest();
        GlStateManager._colorMask(true, true, true, true);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, 0);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, target.frameBufferId);
        GL30.glBlitFramebuffer(0, 0, target.viewWidth, target.viewHeight, 0, 0, drawableWidth, drawableHeight,
                GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, 0);

        if (!loggedPresentation) {
            loggedPresentation = true;
            SodiumExtraClientMod.logger().debug("Reduce Resolution on macOS: presenting {}x{} stretched to drawable {}x{}",
                    target.viewWidth, target.viewHeight, drawableWidth, drawableHeight);
        }

        return true;
    }

    /**
     * @return The backing scale factor of the window, which is at least {@code 1}
     */
    private static float getBackingScale(int windowWidth, int windowHeight, int framebufferWidth, int framebufferHeight, float monitorScale) {
        // The drawable's own scale: 2 for a Retina drawable, 1 for a non-HiDPI one.
        float drawableScale = Math.max(
                (float) framebufferWidth / (float) windowWidth,
                (float) framebufferHeight / (float) windowHeight);

        // The display's content scale is authoritative: unlike the window's framebuffer size it
        // does not depend on window hints, and it is 2 on a Retina display even when the
        // drawable is at the logical size. The drawable scale still guards against a display
        // scale that is unavailable or wrong.
        return Math.max(1.0F, Math.max(drawableScale, monitorScale));
    }

    private static float getMonitorScale(Window window, MemoryStack stack) {
        long monitor = GLFW.glfwGetWindowMonitor(window.getWindow());
        if (monitor == 0L) {
            Monitor best = window.findBestMonitor();
            monitor = best != null ? best.getMonitor() : GLFW.glfwGetPrimaryMonitor();
        }

        if (monitor == 0L) {
            return 1.0F;
        }

        FloatBuffer xScale = stack.mallocFloat(1);
        FloatBuffer yScale = stack.mallocFloat(1);
        GLFW.glfwGetMonitorContentScale(monitor, xScale, yScale);
        return Math.max(xScale.get(0), yScale.get(0));
    }

    /**
     * Queries the drawable size of the window into the supplied buffers.
     *
     * @return {@code true} if the window has a positive drawable size
     */
    public static boolean getDrawableSize(long window, IntBuffer width, IntBuffer height) {
        GLFW.glfwGetFramebufferSize(window, width, height);
        return width.get(0) > 0 && height.get(0) > 0;
    }
}
