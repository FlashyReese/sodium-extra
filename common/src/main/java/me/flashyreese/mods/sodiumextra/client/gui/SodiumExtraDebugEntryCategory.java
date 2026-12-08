package me.flashyreese.mods.sodiumextra.client.gui;

import net.minecraft.client.gui.components.debug.DebugEntryCategory;
import net.minecraft.client.gui.components.debug.DebugGroup;
import net.minecraft.network.chat.Component;

public class SodiumExtraDebugEntryCategory {
    public static final DebugEntryCategory SODIUM_EXTRA_DEBUG_CATEGORY = new DebugEntryCategory(Component.literal("Sodium Extra"), 0F);
    public static final DebugGroup SODIUM_EXTRA_DEBUG_GROUP = DebugGroup.Builder.titled("Sodium Extra").build();
}
