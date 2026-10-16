package com.hoz.ds_quickemotes.client.widget;

import com.hoz.ds_quickemotes.client.anim.WheelAnim;
import com.hoz.ds_quickemotes.client.wheel.WheelRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.function.Consumer;

/**
 * 开关按钮（勾选项的替代样式）：与径向模式扇区一致——
 * 暗色纯色底；激活后背景更深，且左侧边一条细黄线（指示灯）亮起；取消即恢复原样。
 */
public class SimpleToggle extends FadingWidget {
    private boolean checked;
    private final Consumer<Boolean> onToggle;

    public SimpleToggle(final int x, final int y, final Component label, final boolean initial, final Consumer<Boolean> onToggle) {
        super(x, y, Minecraft.getInstance().font.width(label) + 18, 18, label);
        this.checked = initial;
        this.onToggle = onToggle;
    }

    public boolean isChecked() {
        return checked;
    }

    public void setChecked(final boolean checked) {
        this.checked = checked;
    }

    @Override
    public void onClick(final double mouseX, final double mouseY) {
        checked = !checked;
        onToggle.accept(checked);
    }

    @Override
    public void playDownSound(final net.minecraft.client.sounds.SoundManager handler) {
        handler.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Override
    protected void renderFading(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick) {
        boolean hovered = isHovered();

        // 与径向模式扇区同款纯色底：激活后变暗
        graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(),
                WheelAnim.mulAlpha(checked ? WheelRenderer.COLOR_BACKGROUND_ACTIVE : WheelRenderer.COLOR_BACKGROUND, alpha()));

        // 左侧细指示灯（亮黄），仅激活时亮起
        if (checked) {
            graphics.fill(getX(), getY(), getX() + 2, getY() + getHeight(),
                    WheelAnim.mulAlpha(WheelRenderer.COLOR_INDICATOR, alpha()));
        }

        Font font = Minecraft.getInstance().font;
        int color = hovered || checked ? WheelStyle.TEXT : WheelStyle.TEXT_DIM;
        graphics.drawString(font, getMessage(), getX() + 8, getY() + (getHeight() - 8) / 2,
                WheelAnim.mulAlpha(color, alpha()), true);
    }

    @Override
    protected void updateWidgetNarration(final NarrationElementOutput narration) {
        defaultButtonNarrationText(narration);
    }
}
