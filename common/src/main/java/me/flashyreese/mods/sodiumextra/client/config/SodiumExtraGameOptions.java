package me.flashyreese.mods.sodiumextra.client.config;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.annotations.SerializedName;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.device.GpuSurface;
import it.unimi.dsi.fastutil.objects.Object2BooleanLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import me.flashyreese.mods.sodiumextra.client.SodiumExtraClientMod;
import me.flashyreese.mods.sodiumextra.client.fog.FogDistanceHelper;
import me.flashyreese.mods.sodiumextra.common.util.IdentifierSerializer;
import net.caffeinemc.mods.sodium.api.config.StorageEventHandler;
import net.caffeinemc.mods.sodium.client.gui.options.TextProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.system.MemoryStack;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Modifier;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Map;

public class SodiumExtraGameOptions implements StorageEventHandler {
    private static final Gson gson = new GsonBuilder()
            .registerTypeAdapter(Identifier.class, new IdentifierSerializer())
            .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
            .setPrettyPrinting()
            .excludeFieldsWithModifiers(Modifier.PRIVATE)
            .create();
    public AnimationSettings animationSettings = new AnimationSettings();
    public ParticleSettings particleSettings = new ParticleSettings();
    public DetailSettings detailSettings = new DetailSettings();
    public RenderSettings renderSettings = new RenderSettings();
    @SerializedName(SodiumExtraConfigKeys.EXTRA_SETTINGS)
    public ExtraSettings extraSettings = new ExtraSettings();
    private Path path;

    public static SodiumExtraGameOptions load(File file) {
        return load(file.toPath());
    }

    public static SodiumExtraGameOptions load(Path path) {
        SodiumExtraGameOptions config;
        boolean shouldWriteChanges = true;

        if (Files.exists(path)) {
            try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                config = gson.fromJson(reader, SodiumExtraGameOptions.class);
                if (config == null) {
                    throw new JsonParseException("Root element must be a JSON object");
                }
            } catch (IOException | JsonParseException | IllegalStateException e) {
                SodiumExtraClientMod.logger().warn("Could not read config, falling back to defaults", e);
                config = new SodiumExtraGameOptions();
                shouldWriteChanges = moveCorruptConfig(path);
            }
        } else {
            config = new SodiumExtraGameOptions();
        }

        config.sanitize();
        config.path = path;

        if (shouldWriteChanges) {
            config.writeChanges();
        }

        return config;
    }

    private void sanitize() {
        if (this.animationSettings == null) {
            this.animationSettings = new AnimationSettings();
        }

        if (this.particleSettings == null) {
            this.particleSettings = new ParticleSettings();
        }
        this.particleSettings.sanitize();

        if (this.detailSettings == null) {
            this.detailSettings = new DetailSettings();
        }

        if (this.renderSettings == null) {
            this.renderSettings = new RenderSettings();
        }
        this.renderSettings.sanitize();

        if (this.extraSettings == null) {
            this.extraSettings = new ExtraSettings();
        }
        this.extraSettings.sanitize();
    }

    public void writeChanges() {
        if (this.path == null) {
            SodiumExtraClientMod.logger().warn("Could not save configuration file because no path was set");
            return;
        }

        try {
            this.sanitize();
            ConfigFileIO.writeStringAtomically(this.path, gson.toJson(this) + System.lineSeparator());
        } catch (IOException e) {
            SodiumExtraClientMod.logger().warn("Could not save configuration file", e);
        }
    }

    private static boolean moveCorruptConfig(Path path) {
        try {
            Path corruptPath = ConfigFileIO.moveCorruptFile(path);
            SodiumExtraClientMod.logger().warn("Moved corrupt configuration file to {}", corruptPath);
            return true;
        } catch (IOException e) {
            SodiumExtraClientMod.logger().warn("Could not move corrupt configuration file", e);
            return false;
        }
    }

    @Override
    public void afterSave() {
        this.writeChanges();
    }

    public enum OverlayCorner implements TextProvider {
        TOP_LEFT("sodium-extra.option.overlay_corner.top_left"),
        TOP_RIGHT("sodium-extra.option.overlay_corner.top_right"),
        BOTTOM_LEFT("sodium-extra.option.overlay_corner.bottom_left"),
        BOTTOM_RIGHT("sodium-extra.option.overlay_corner.bottom_right");

        private final Component text;

        OverlayCorner(String text) {
            this.text = Component.translatable(text);
        }

        @Override
        public Component getLocalizedName() {
            return this.text;
        }
    }

    public enum TextContrast implements TextProvider {
        NONE("sodium-extra.option.text_contrast.none"),
        BACKGROUND("sodium-extra.option.text_contrast.background"),
        SHADOW("sodium-extra.option.text_contrast.shadow");

        private final Component text;

        TextContrast(String text) {
            this.text = Component.translatable(text);
        }

        @Override
        public Component getLocalizedName() {
            return this.text;
        }
    }

    public enum CoordinateFormat implements TextProvider {
        PLAYER("sodium-extra.option.coordinate_format.player"),
        BLOCK("sodium-extra.option.coordinate_format.block");

        private final Component text;

        CoordinateFormat(String text) {
            this.text = Component.translatable(text);
        }

        @Override
        public Component getLocalizedName() {
            return this.text;
        }
    }

    public enum VerticalSyncOption implements TextProvider {
        OFF("options.off"),
        ON("options.on"),
        ADAPTIVE("sodium-extra.option.use_adaptive_sync.name");

        private final Component name;
        private static long adaptiveSyncContext;
        private static boolean adaptiveSyncSupported;

        VerticalSyncOption(String name) {
            this.name = Component.translatable(name);
        }

        public static VerticalSyncOption[] getAvailableOptions() {
            return Arrays.stream(VerticalSyncOption.values()).filter(VerticalSyncOption::isSupported).toArray(VerticalSyncOption[]::new);
        }

        public static boolean isAdaptiveSyncSupported() {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft == null || minecraft.getWindow() == null) {
                return false;
            }

            GpuDevice device = RenderSystem.tryGetDevice();
            if (device == null) {
                return false;
            }

            if ("OpenGL".equals(device.getDeviceInfo().backendName())) {
                long context = SDLVideo.SDL_GL_GetCurrentContext();
                if (context == 0L) {
                    return false;
                }

                if (adaptiveSyncContext != context) {
                    try (MemoryStack stack = MemoryStack.stackPush()) {
                        IntBuffer interval = stack.mallocInt(1);
                        if (!SDLVideo.SDL_GL_GetSwapInterval(interval)) {
                            return false;
                        }

                        adaptiveSyncSupported = SDLVideo.SDL_GL_SetSwapInterval(-1);
                        SDLVideo.SDL_GL_SetSwapInterval(interval.get(0));
                        adaptiveSyncContext = context;
                    }
                }

                return adaptiveSyncSupported;
            }

            if ("Vulkan".equals(device.getDeviceInfo().backendName())) {
                GpuSurface surface = minecraft.windowSurface();
                return surface.supportedPresentModes().contains(GpuSurface.PresentMode.FIFO_RELAXED);
            }

            return false;
        }

        private boolean isSupported() {
            return this != ADAPTIVE || isAdaptiveSyncSupported();
        }

        @Override
        public Component getLocalizedName() {
            return this.name;
        }
    }

    public static class AnimationSettings {
        public boolean animation;
        public boolean water;
        public boolean lava;
        public boolean fire;
        public boolean portal;
        public boolean blockAnimations;
        public boolean sculkSensor;

        public AnimationSettings() {
            this.animation = true;
            this.water = true;
            this.lava = true;
            this.fire = true;
            this.portal = true;
            this.blockAnimations = true;
            this.sculkSensor = true;
        }
    }

    public static class ParticleSettings {
        public boolean particles;
        public boolean rainSplash;
        public boolean blockBreak;
        public boolean blockBreaking;
        @SerializedName("other")
        public Map<Identifier, Boolean> otherMap;

        public ParticleSettings() {
            this.particles = true;
            this.rainSplash = true;
            this.blockBreak = true;
            this.blockBreaking = true;
            this.otherMap = new Object2BooleanLinkedOpenHashMap<>();
        }

        public void sanitize() {
            // Normalize to a hashed map for O(1) lookups on the particle-creation hot path while keeping
            // insertion order for stable config serialization. Gson deserializes into a plain map.
            if (this.otherMap == null) {
                this.otherMap = new Object2BooleanLinkedOpenHashMap<>();
            } else if (!(this.otherMap instanceof Object2BooleanLinkedOpenHashMap)) {
                this.otherMap = new Object2BooleanLinkedOpenHashMap<>(this.otherMap);
            }
        }

        public boolean isParticleEnabled(Identifier particleTypeId) {
            if (!this.particles) {
                return false;
            }

            // Unidentified particle types (e.g. unregistered modded types) are never filtered. Read without
            // mutating so this stays thread-safe and does not bloat the config with every particle seen.
            if (particleTypeId == null || this.otherMap == null) {
                return true;
            }

            return this.otherMap.getOrDefault(particleTypeId, true);
        }
    }

    public static class DetailSettings {
        public boolean sky;
        public boolean sun;
        public boolean moon;
        public boolean stars;
        public boolean rainSnow;
        public boolean biomeColors;
        public boolean skyColors;

        public DetailSettings() {
            this.sky = true;
            this.sun = true;
            this.moon = true;
            this.stars = true;
            this.rainSnow = true;
            this.biomeColors = true;
            this.skyColors = true;
        }
    }

    public static class RenderSettings {
        public FogSettings fogSettings;
        public boolean lightUpdates;
        public boolean itemFrame;
        public boolean armorStand;
        public boolean painting;
        public boolean piston;
        public boolean beaconBeam;
        public boolean limitBeaconBeamHeight;
        public boolean enchantingTableBook;
        public boolean itemFrameNameTag;
        public boolean playerNameTag;

        public RenderSettings() {
            this.fogSettings = new FogSettings();
            this.lightUpdates = true;
            this.itemFrame = true;
            this.armorStand = true;
            this.painting = true;
            this.piston = true;
            this.beaconBeam = true;
            this.limitBeaconBeamHeight = false;
            this.enchantingTableBook = true;
            this.itemFrameNameTag = true;
            this.playerNameTag = true;
        }

        public void sanitize() {
            if (this.fogSettings == null) {
                this.fogSettings = new FogSettings();
            }

            this.fogSettings.sanitize();
        }

    }

    public enum FogShapeMode implements TextProvider {
        VANILLA("sodium-extra.option.fog_shape.vanilla"),
        CYLINDRICAL("sodium-extra.option.fog_shape.cylindrical"),
        RADIAL("sodium-extra.option.fog_shape.radial"),
        PLANAR("sodium-extra.option.fog_shape.planar");

        private final Component text;

        FogShapeMode(String text) {
            this.text = Component.translatable(text);
        }

        public static EnumSet<FogShapeMode> getAvailableOptions() {
            return EnumSet.of(VANILLA, CYLINDRICAL, RADIAL, PLANAR);
        }

        @Override
        public Component getLocalizedName() {
            return this.text;
        }
    }

    public static class FogSettings {
        public boolean advanced;
        public boolean multiDimensionFogControl;
        public AtmosphericFogSettings atmospheric;
        public Map<Identifier, AtmosphericFogSettings> dimensionOverrides;
        public ProtectedFogSettings protectedGameplay;

        public FogSettings() {
            this.advanced = false;
            this.multiDimensionFogControl = false;
            this.atmospheric = new AtmosphericFogSettings();
            this.dimensionOverrides = new Object2ObjectArrayMap<>();
            this.protectedGameplay = new ProtectedFogSettings();
        }

        public void sanitize() {
            if (this.atmospheric == null) {
                this.atmospheric = new AtmosphericFogSettings();
            }
            this.atmospheric.sanitize();

            if (this.dimensionOverrides == null) {
                this.dimensionOverrides = new Object2ObjectArrayMap<>();
            }

            Map<Identifier, AtmosphericFogSettings> sanitizedDimensionOverrides = new Object2ObjectArrayMap<>(this.dimensionOverrides.size());
            for (Map.Entry<Identifier, AtmosphericFogSettings> entry : this.dimensionOverrides.entrySet()) {
                Identifier identifier = entry.getKey();
                if (identifier == null) {
                    continue;
                }

                AtmosphericFogSettings settings = entry.getValue();
                if (settings == null) {
                    settings = new AtmosphericFogSettings();
                }

                settings.sanitize();
                sanitizedDimensionOverrides.put(identifier, settings);
            }
            this.dimensionOverrides = sanitizedDimensionOverrides;

            if (this.protectedGameplay == null) {
                this.protectedGameplay = new ProtectedFogSettings();
            }
        }

        public AtmosphericFogSettings getAtmospheric(Identifier dimensionId) {
            if (!this.advanced || !this.multiDimensionFogControl) {
                return this.atmospheric;
            }

            return this.getOrCreateDimensionOverride(dimensionId);
        }

        public int getDimensionFogDistance(Identifier dimensionId) {
            AtmosphericFogSettings settings = this.dimensionOverrides.get(dimensionId);
            return settings != null ? settings.distanceChunks : FogDistanceHelper.FOG_DISTANCE_VANILLA;
        }

        public int getDimensionFogStart(Identifier dimensionId) {
            return this.getDimensionOrFallback(dimensionId).startPercent;
        }

        public FogShapeMode getDimensionFogShape(Identifier dimensionId) {
            return this.getDimensionOrFallback(dimensionId).shapeMode;
        }

        public int getDimensionCloudFogPercent(Identifier dimensionId) {
            return this.getDimensionOrFallback(dimensionId).cloudFogPercent;
        }

        // Unlike terrain distance, these settings inherit the global atmospheric values until the
        // dimension is first edited; see createInheritedAtmospheric.
        private AtmosphericFogSettings getDimensionOrFallback(Identifier dimensionId) {
            AtmosphericFogSettings settings = this.dimensionOverrides.get(dimensionId);
            return settings != null ? settings : this.getAtmosphericFallback();
        }

        public AtmosphericFogSettings getOrCreateDimensionOverride(Identifier dimensionId) {
            AtmosphericFogSettings settings = this.dimensionOverrides.computeIfAbsent(dimensionId, ignored -> this.createInheritedAtmospheric());
            settings.sanitize();
            return settings;
        }

        // New per-dimension overrides inherit the global atmospheric settings (except terrain distance) at the
        // moment they are first edited, rather than being pre-created when the config screen is opened.
        private AtmosphericFogSettings createInheritedAtmospheric() {
            AtmosphericFogSettings base = this.getAtmosphericFallback();
            AtmosphericFogSettings settings = new AtmosphericFogSettings();
            settings.startPercent = base.startPercent;
            settings.shapeMode = base.shapeMode;
            settings.cloudFogPercent = base.cloudFogPercent;
            return settings;
        }

        private AtmosphericFogSettings getAtmosphericFallback() {
            return this.atmospheric != null ? this.atmospheric : new AtmosphericFogSettings();
        }
    }

    public static class AtmosphericFogSettings {
        public int distanceChunks;
        public int startPercent;
        public FogShapeMode shapeMode;
        public int cloudFogPercent;

        public AtmosphericFogSettings() {
            this.distanceChunks = FogDistanceHelper.FOG_DISTANCE_VANILLA;
            this.startPercent = 100;
            this.shapeMode = FogShapeMode.VANILLA;
            this.cloudFogPercent = FogDistanceHelper.VANILLA_CLOUD_FOG_PERCENT;
        }

        public void sanitize() {
            this.startPercent = Math.clamp(this.startPercent, 0, 100);
            this.cloudFogPercent = Math.clamp(this.cloudFogPercent, 0, 100);

            if (this.shapeMode == null) {
                this.shapeMode = FogShapeMode.VANILLA;
            } else if (!FogShapeMode.getAvailableOptions().contains(this.shapeMode)) {
                this.shapeMode = FogShapeMode.VANILLA;
            }
        }
    }

    public static class ProtectedFogSettings {
        @SerializedName(value = "enabled_when_allowed", alternate = "enabled_in_private_singleplayer")
        public boolean enabledWhenAllowed;
        @SerializedName(value = "blindness_distance_blocks", alternate = "blindness_distance_chunks")
        public int blindnessDistanceBlocks;
        @SerializedName(value = "darkness_distance_blocks", alternate = "darkness_distance_chunks")
        public int darknessDistanceBlocks;
        @SerializedName(value = "lava_distance_blocks", alternate = "lava_distance_chunks")
        public int lavaDistanceBlocks;
        @SerializedName(value = "powder_snow_distance_blocks", alternate = "powder_snow_distance_chunks")
        public int powderSnowDistanceBlocks;
        public int waterDistanceBlocks;

        public ProtectedFogSettings() {
            this.enabledWhenAllowed = false;
            this.blindnessDistanceBlocks = FogDistanceHelper.FOG_DISTANCE_VANILLA;
            this.darknessDistanceBlocks = FogDistanceHelper.FOG_DISTANCE_VANILLA;
            this.lavaDistanceBlocks = FogDistanceHelper.FOG_DISTANCE_VANILLA;
            this.powderSnowDistanceBlocks = FogDistanceHelper.FOG_DISTANCE_VANILLA;
            this.waterDistanceBlocks = FogDistanceHelper.FOG_DISTANCE_VANILLA;
        }
    }

    public static class ExtraSettings {
        public OverlayCorner overlayCorner;
        public TextContrast textContrast;
        public boolean showFps;
        public boolean showFPSExtended;
        public boolean showCoords;
        public CoordinateFormat coordinateFormat;
        public boolean reduceResolutionOnMac;
        public boolean useAdaptiveSync;
        public boolean cloudHeightOverride;
        public int cloudHeight;
        public boolean toasts;
        public boolean advancementToast;
        public boolean recipeToast;
        public boolean systemToast;
        public boolean tutorialToast;
        public boolean instantSneak;
        public boolean preventShaders;
        public boolean paniniProjection;
        public int paniniProjectionStrength;
        public int paniniProjectionQuality;
        public boolean steadyDebugHud;
        public int steadyDebugHudRefreshInterval;

        public ExtraSettings() {
            this.overlayCorner = OverlayCorner.TOP_LEFT;
            this.textContrast = TextContrast.NONE;
            this.showFps = false;
            this.showFPSExtended = true;
            this.showCoords = false;
            this.coordinateFormat = CoordinateFormat.PLAYER;
            this.reduceResolutionOnMac = false;
            this.useAdaptiveSync = false;
            this.cloudHeightOverride = false;
            this.cloudHeight = 192;
            this.toasts = true;
            this.advancementToast = true;
            this.recipeToast = true;
            this.systemToast = true;
            this.tutorialToast = true;
            this.instantSneak = false;
            this.preventShaders = false;
            this.paniniProjection = false;
            this.paniniProjectionStrength = 25;
            this.paniniProjectionQuality = 150;
            this.steadyDebugHud = true;
            this.steadyDebugHudRefreshInterval = 1;
        }

        public void sanitize() {
            if (this.overlayCorner == null) {
                this.overlayCorner = OverlayCorner.TOP_LEFT;
            }

            if (this.textContrast == null) {
                this.textContrast = TextContrast.NONE;
            }

            if (this.coordinateFormat == null) {
                this.coordinateFormat = CoordinateFormat.PLAYER;
            }

            this.paniniProjectionStrength = Math.clamp(this.paniniProjectionStrength, 0, 100);

            this.paniniProjectionQuality = Math.clamp(this.paniniProjectionQuality, 100, 400);

            if (this.steadyDebugHudRefreshInterval < 1) {
                this.steadyDebugHudRefreshInterval = 1;
            }
        }
    }
}
