package me.flashyreese.mods.sodiumextra;

import me.flashyreese.mods.sodiumextra.client.SodiumExtraClientMod;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.components.debug.DebugScreenProfile;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class SodiumExtraFabricClientModInitializer implements ClientModInitializer {
    public static void initFabric() {
        SodiumExtraClientMod.registerAll((key, entry) -> Registry.register(BuiltInClientRegistries.DEBUG_SCREEN_ENTRY, key, entry));

        Map<ResourceKey<DebugScreenEntry>, DebugScreenEntryStatus> defaultProfile =
                new HashMap<>(DebugScreenEntries.PROFILES.get(DebugScreenProfile.DEFAULT));
        Map<ResourceKey<DebugScreenEntry>, DebugScreenEntryStatus> performanceProfile =
                new HashMap<>(DebugScreenEntries.PROFILES.get(DebugScreenProfile.PERFORMANCE));

        ResourceKey<DebugScreenEntry> lightUpdatesWarning = SodiumExtraClientMod.lightUpdatesWarningKey();
        defaultProfile.put(lightUpdatesWarning, DebugScreenEntryStatus.IN_OVERLAY);
        performanceProfile.put(lightUpdatesWarning, DebugScreenEntryStatus.IN_OVERLAY);

        Map<DebugScreenProfile, Map<ResourceKey<DebugScreenEntry>, DebugScreenEntryStatus>> modifiedProfiles =
                new HashMap<>(DebugScreenEntries.PROFILES);
        modifiedProfiles.put(DebugScreenProfile.DEFAULT, Map.copyOf(defaultProfile));
        modifiedProfiles.put(DebugScreenProfile.PERFORMANCE, Map.copyOf(performanceProfile));

        DebugScreenEntries.PROFILES = Collections.unmodifiableMap(modifiedProfiles);
    }

    @Override
    public void onInitializeClient() {
        initFabric();
    }
}
