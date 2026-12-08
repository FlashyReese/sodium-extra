package me.flashyreese.mods.sodiumextra.mixin.steady_debug_hud;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import me.flashyreese.mods.sodiumextra.client.SodiumExtraClientMod;
import me.flashyreese.mods.sodiumextra.client.config.SodiumExtraGameOptions;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.gui.components.debug.DebugGroup;
import net.minecraft.client.gui.components.debug.DebugGroupContents;
import net.minecraft.client.gui.components.debug.DebugGroups;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Mixin(DebugScreenOverlay.class)
public abstract class MixinDebugScreenOverlay {
    @Unique
    private final Map<DebugGroup, DebugGroupContents> cachedGroupText = new LinkedHashMap<>();
    @Unique
    private DebugGroupContents cachedLeftPriority = new DebugGroupContents(DebugGroups.PRIORITY);
    @Unique
    private DebugGroupContents cachedRightPriority = new DebugGroupContents(DebugGroups.PRIORITY);
    @Unique
    private long nextRefresh;
    @Unique
    private boolean refreshText;

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void sodiumExtra$scheduleTextRefresh(CallbackInfo ci) {
        SodiumExtraGameOptions.ExtraSettings settings = SodiumExtraClientMod.options().extraSettings;
        if (!settings.steadyDebugHud) {
            this.refreshText = true;
            return;
        }

        long now = Util.getMillis();
        this.refreshText = now > this.nextRefresh;
        if (this.refreshText) {
            this.nextRefresh = now + settings.steadyDebugHudRefreshInterval * 50L;
        }
    }

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getWindow()Lcom/mojang/blaze3d/platform/Window;", ordinal = 0))
    private void sodiumExtra$applyDebugText(CallbackInfo ci, @Local(ordinal = 0) LocalRef<DebugGroupContents> leftPriority,
                                           @Local(ordinal = 1) LocalRef<DebugGroupContents> rightPriority,
                                           @Local Map<DebugGroup, DebugGroupContents> groups) {
        if (this.refreshText) {
            this.cachedLeftPriority = sodiumExtra$copyText(leftPriority.get());
            this.cachedRightPriority = sodiumExtra$copyText(rightPriority.get());
            this.cachedGroupText.clear();
            for (DebugGroupContents contents : groups.values()) {
                if (!contents.lines().isEmpty() || !contents.facts().isEmpty()) {
                    this.cachedGroupText.put(contents.group(), sodiumExtra$copyText(contents));
                }
            }
            return;
        }

        leftPriority.set(this.cachedLeftPriority);
        rightPriority.set(this.cachedRightPriority);

        // Keep the text order from the last refresh and use this frame's custom renderers.
        Map<DebugGroup, DebugGroupContents> liveGroups = new LinkedHashMap<>(groups);
        groups.clear();
        for (DebugGroupContents text : this.cachedGroupText.values()) {
            DebugGroupContents live = liveGroups.remove(text.group());
            if (live != null && !live.customRenderers().isEmpty()) {
                groups.put(text.group(), new DebugGroupContents(text.group(), text.lines(), text.facts(), live.customRenderers()));
            } else {
                groups.put(text.group(), text);
            }
        }
        for (DebugGroupContents live : liveGroups.values()) {
            if (!live.customRenderers().isEmpty()) {
                groups.put(live.group(), new DebugGroupContents(live.group(), List.of(), List.of(), live.customRenderers()));
            }
        }
    }

    @Unique
    private static DebugGroupContents sodiumExtra$copyText(DebugGroupContents contents) {
        return new DebugGroupContents(contents.group(), List.copyOf(contents.lines()), List.copyOf(contents.facts()), List.of());
    }
}
