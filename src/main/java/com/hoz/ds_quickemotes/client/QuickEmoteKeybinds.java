package com.hoz.ds_quickemotes.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

public final class QuickEmoteKeybinds {
    public static final String CATEGORY = "key.categories.ds_quickemotes";

    public static final KeyMapping UNIVERSAL_WHEEL = new KeyMapping(
            "key.ds_quickemotes.universal_wheel",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_Z,
            CATEGORY
    );

    public static final KeyMapping QUICK_WHEEL = new KeyMapping(
            "key.ds_quickemotes.quick_wheel",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            CATEGORY
    );

    public static final KeyMapping FULL_WHEEL = new KeyMapping(
            "key.ds_quickemotes.full_wheel",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            CATEGORY
    );

    public static final KeyMapping MODIFIER = new KeyMapping(
            "key.ds_quickemotes.modifier",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            CATEGORY
    );

    private QuickEmoteKeybinds() { }

    public static void register(final RegisterKeyMappingsEvent event) {
        event.register(UNIVERSAL_WHEEL);
        event.register(QUICK_WHEEL);
        event.register(FULL_WHEEL);
        event.register(MODIFIER);
    }
}
