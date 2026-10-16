package com.hoz.ds_quickemotes.client.screen;

import com.hoz.ds_quickemotes.bridge.DSEmoteBridge;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.Map;

/**
 * 组合编辑器骨架（M6 实现完整两级菜单）。
 * M4 仅提供入口与关屏回路，保证轮盘底部按钮可用。
 */
public class ComboEditorScreen extends Screen {
    /** 编辑器打开期间同样挂起 DS 全局表情快捷键（其监听在任意非 DS 界面都会触发绑定表情） */
    private Map<Integer, String> savedEmoteKeybinds;

    public ComboEditorScreen() {
        super(Component.translatable("ds_quickemotes.editor.title"));
    }

    @Override
    protected void init() {
        savedEmoteKeybinds = DSEmoteBridge.suspendEmoteKeybinds();

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(width / 2 - 60, height - 34, 120, 20)
                .build());
    }

    @Override
    public void removed() {
        if (savedEmoteKeybinds != null) {
            DSEmoteBridge.restoreEmoteKeybinds(savedEmoteKeybinds);
            savedEmoteKeybinds = null;
        }
        super.removed();
    }

    @Override
    public void render(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 20, 0xFFFFFF);
        graphics.drawCenteredString(font, Component.translatable("ds_quickemotes.editor.todo"), width / 2, height / 2 - 4, 0xAAAAAA);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(null);
    }
}
