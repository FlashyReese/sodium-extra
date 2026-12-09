package me.flashyreese.mods.sodiumextra.client.gui;

import me.flashyreese.mods.sodiumextra.client.SodiumExtraClientMod;
import me.flashyreese.mods.sodiumextra.client.config.SodiumExtraGameOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugEntryCategory;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public class SodiumExtraDebugEntryCoords implements DebugScreenEntry {
    static Component formatCoordinates(Entity entity) {
        if (SodiumExtraClientMod.options().extraSettings.coordinateFormat == SodiumExtraGameOptions.CoordinateFormat.BLOCK) {
            BlockPos pos = entity.blockPosition();
            return Component.translatable("sodium-extra.overlay.coordinates", pos.getX(), pos.getY(), pos.getZ());
        }

        Vec3 pos = entity.position();
        return Component.translatable("sodium-extra.overlay.coordinates", String.format("%.2f", pos.x), String.format("%.2f", pos.y), String.format("%.2f", pos.z));
    }

    @Override
    public void display(@NonNull DebugScreenDisplayer displayer, @Nullable Level serverOrClientLevel, @Nullable LevelChunk clientChunk, @Nullable LevelChunk serverChunk) {
        Entity entity = Minecraft.getInstance().getCameraEntity();
        if (entity != null) {
            displayer.addToGroup(SodiumExtraDebugEntryCategory.SODIUM_EXTRA_DEBUG_GROUP, formatCoordinates(entity).getString());
        }
    }

    @Override
    public @NonNull DebugEntryCategory category() {
        return SodiumExtraDebugEntryCategory.SODIUM_EXTRA_DEBUG_CATEGORY;
    }
}
