package com.hoz.ds_quickemotes.client;

import com.hoz.ds_quickemotes.bridge.DSEmoteBridge;
import com.hoz.ds_quickemotes.client.screen.EmoteWheelScreen;
import com.hoz.ds_quickemotes.config.QuickEmotesConfig;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(Dist.CLIENT)
public final class WheelInputHandler {
    private WheelInputHandler() { }

    @SubscribeEvent
    public static void onKey(final InputEvent.Key event) {
        if (event.getAction() != GLFW.GLFW_PRESS || !canOpen()) {
            return;
        }
        if (QuickEmoteKeybinds.UNIVERSAL_WHEEL.matches(event.getKey(), event.getScanCode())) {
            openUniversal();
        } else if (QuickEmoteKeybinds.QUICK_WHEEL.matches(event.getKey(), event.getScanCode())) {
            openByModifier(false);
        } else if (QuickEmoteKeybinds.FULL_WHEEL.matches(event.getKey(), event.getScanCode())) {
            openByModifier(true);
        }
    }

    @SubscribeEvent
    public static void onMouse(final InputEvent.MouseButton.Pre event) {
        if (event.getAction() != GLFW.GLFW_PRESS || !canOpen()) {
            return;
        }
        if (QuickEmoteKeybinds.UNIVERSAL_WHEEL.matchesMouse(event.getButton())) {
            openUniversal();
        } else if (QuickEmoteKeybinds.QUICK_WHEEL.matchesMouse(event.getButton())) {
            openByModifier(false);
        } else if (QuickEmoteKeybinds.FULL_WHEEL.matchesMouse(event.getButton())) {
            openByModifier(true);
        }
    }

    private static void openByModifier(final boolean fullWheelKey) {
        WheelMode trigger = fullWheelKey ? WheelMode.FULL : WheelMode.QUICK;
        open(trigger, modifierHeld());
    }

    private static void openUniversal() {
        open(QuickEmotesConfig.UNIVERSAL_MODE.get(), modifierHeld(), true);
    }

    private static boolean modifierHeld() {
        InputConstants.Key key = QuickEmoteKeybinds.MODIFIER.getKey();
        long window = Minecraft.getInstance().getWindow().getWindow();

        return switch (key.getType()) {
            case KEYSYM -> InputConstants.isKeyDown(window, key.getValue());
            case MOUSE -> GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
            default -> false;
        };
    }

    private static boolean canOpen() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        return minecraft.screen == null
                && minecraft.level != null
                && player != null
                && !player.isSpectator()
                && DSEmoteBridge.isDragon(player);
    }

    private static void open(final WheelMode initialTrigger, final boolean modifierHeld) {
        open(initialTrigger, modifierHeld, false);
    }

    private static void open(final WheelMode initialTrigger, final boolean modifierHeld, final boolean universal) {
        Minecraft.getInstance().setScreen(new EmoteWheelScreen(initialTrigger, modifierHeld, universal));
    }
}
