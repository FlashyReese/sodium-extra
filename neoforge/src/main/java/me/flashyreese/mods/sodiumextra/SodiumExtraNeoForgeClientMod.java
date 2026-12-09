package me.flashyreese.mods.sodiumextra;

import me.flashyreese.mods.sodiumextra.client.SodiumExtraClientMod;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.components.debug.DebugScreenProfile;
import net.minecraft.resources.ResourceKey;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.AppendDebugScreenProfilesEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(value = "sodium_extra", dist = Dist.CLIENT)
public class SodiumExtraNeoForgeClientMod {
    public SodiumExtraNeoForgeClientMod(IEventBus bus, ModContainer modContainer) {
        bus.addListener(this::registerDebugEntries);
        bus.addListener(this::appendDebugProfiles);
    }

    private void registerDebugEntries(RegisterEvent event) {
        event.register(ClientRegistries.DEBUG_SCREEN_ENTRY, helper -> SodiumExtraClientMod.registerAll(helper::register));
    }

    private void appendDebugProfiles(AppendDebugScreenProfilesEvent event) {
        ResourceKey<DebugScreenEntry> lightUpdatesWarning = SodiumExtraClientMod.lightUpdatesWarningKey();
        event.includeInProfile(lightUpdatesWarning, DebugScreenProfile.DEFAULT, DebugScreenEntryStatus.IN_OVERLAY);
        event.includeInProfile(lightUpdatesWarning, DebugScreenProfile.PERFORMANCE, DebugScreenEntryStatus.IN_OVERLAY);
    }
}
