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
import net.minecraft.util.FastColor;

import java.util.function.Consumer;

public class SimpleToggle extends FadingWidget {
    private boolean checked;
    private final Consumer<Boolean> onToggle;

    private float hoverA;

    private float onA;

    public SimpleToggle(final int x, final int y, final Component label, final boolean initial, final Consumer<Boolean> onToggle) {
        this(x, y, Minecraft.getInstance().font.width(label) + 18, label, initial, onToggle);
    }

    public SimpleToggle(final int x, final int y, final int width, final Component label, final boolean initial, final Consumer<Boolean> onToggle) {
        super(x, y, width, 18, label);
        this.checked = initial;
        this.onToggle = onToggle;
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
        float dt = frameDelta();
        hoverA = WheelAnim.smooth(hoverA, isHovered() ? 1f : 0f, WheelAnim.BUTTON_TAU, dt);
        onA = WheelAnim.smooth(onA, checked ? 1f : 0f, WheelAnim.BUTTON_TAU, dt);

        int background = FastColor.ARGB32.lerp(onA, WheelRenderer.COLOR_BACKGROUND, WheelRenderer.COLOR_BACKGROUND_ACTIVE);
        graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), WheelAnim.mulAlpha(background, alpha()));

        if (hoverA > 0.01f) {
            graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(),
                    WheelAnim.mulAlpha(WheelStyle.FILL_HOVER, alpha() * hoverA));
        }

        if (onA > 0.004f) {
            graphics.fill(getX(), getY(), getX() + 2, getY() + getHeight(),
                    WheelAnim.mulAlpha(WheelRenderer.COLOR_INDICATOR, alpha() * onA));
        }

        if (hoverA > 0.01f) {
            Hairline.border(graphics, getX(), getY(), getWidth(), getHeight(),
                    WheelAnim.mulAlpha(WheelStyle.BORDER, alpha() * hoverA));
        }

        Font font = Minecraft.getInstance().font;

        int color = FastColor.ARGB32.lerp(Math.max(hoverA, onA), 0xFFD0D0D0, 0xFFFFFFFF);
        graphics.drawString(font, getMessage(), getX() + 8, getY() + (getHeight() - 8) / 2,
                WheelAnim.mulAlpha(color, alpha()), true);
    }

    @Override
    protected void updateWidgetNarration(final NarrationElementOutput narration) {
        defaultButtonNarrationText(narration);
    }
}
