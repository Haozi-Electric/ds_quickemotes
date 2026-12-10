package com.hoz.ds_quickemotes.client;

import com.hoz.ds_quickemotes.bridge.DSEmoteBridge;
import com.hoz.ds_quickemotes.client.screen.EmoteWheelScreen;
import com.hoz.ds_quickemotes.config.QuickEmotesConfig;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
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
        if (QuickEmoteKeybinds.UNIVERSAL_WHEEL.matches(event.getKeyEvent())) {
            openUniversal();
        } else if (QuickEmoteKeybinds.QUICK_WHEEL.matches(event.getKeyEvent())) {
            openByModifier(false);
        } else if (QuickEmoteKeybinds.FULL_WHEEL.matches(event.getKeyEvent())) {
            openByModifier(true);
        }
    }

    @SubscribeEvent
    public static void onMouse(final InputEvent.MouseButton.Pre event) {
        if (event.getAction() != GLFW.GLFW_PRESS || !canOpen()) {
            return;
        }
        if (QuickEmoteKeybinds.matchesMouseButton(QuickEmoteKeybinds.UNIVERSAL_WHEEL, event.getButton())) {
            openUniversal();
        } else if (QuickEmoteKeybinds.matchesMouseButton(QuickEmoteKeybinds.QUICK_WHEEL, event.getButton())) {
            openByModifier(false);
        } else if (QuickEmoteKeybinds.matchesMouseButton(QuickEmoteKeybinds.FULL_WHEEL, event.getButton())) {
            openByModifier(true);
        }
    }

    /** 快捷键打开轮盘；修饰键状态一并记录，供之后最新键为快捷键时推导模式 */
    private static void openByModifier(final boolean fullWheelKey) {
        WheelMode trigger = fullWheelKey ? WheelMode.FULL : WheelMode.QUICK;
        open(trigger, modifierHeld());
    }

    private static void openUniversal() {
        open(QuickEmotesConfig.UNIVERSAL_MODE.get(), modifierHeld(), true);
    }

    /** 直接查询物理按键状态（不用 KeyMapping.isDown，避免受冲突上下文影响） */
    private static boolean modifierHeld() {
        InputConstants.Key key = QuickEmoteKeybinds.MODIFIER.getKey();
        Window window = Minecraft.getInstance().getWindow();

        return switch (key.getType()) {
            case KEYSYM -> InputConstants.isKeyDown(window, key.getValue());
            case MOUSE -> GLFW.glfwGetMouseButton(window.handle(), key.getValue()) == GLFW.GLFW_PRESS;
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
