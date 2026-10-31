package com.hoz.ds_quickemotes.client.widget;

import com.hoz.ds_quickemotes.client.anim.WheelAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FastColor;

public class SimpleButton extends FadingWidget {
    private final Runnable onPress;

    private float hoverA;

    public SimpleButton(final int x, final int y, final int width, final int height, final Component message, final Runnable onPress) {
        super(x, y, width, height, message);
        this.onPress = onPress;
    }

    public SimpleButton(final Component message, final Runnable onPress) {
        this(0, 0, Minecraft.getInstance().font.width(message) + 24, 16, message, onPress);
    }

    @Override
    public void onClick(final double mouseX, final double mouseY) {
        onPress.run();
    }

    @Override
    public void playDownSound(final net.minecraft.client.sounds.SoundManager handler) {
        handler.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Override
    protected void renderFading(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick) {
        hoverA = WheelAnim.smooth(hoverA, isHovered() ? 1f : 0f, WheelAnim.BUTTON_TAU, frameDelta());

        int fill = active ? FastColor.ARGB32.lerp(hoverA, WheelStyle.FILL, WheelStyle.FILL_HOVER) : WheelStyle.FILL;
        graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), WheelAnim.mulAlpha(fill, alpha()));

        if (active && hoverA > 0.01f) {
            Hairline.border(graphics, getX(), getY(), getWidth(), getHeight(),
                    WheelAnim.mulAlpha(WheelStyle.BORDER, alpha() * hoverA));
        }

        Font font = Minecraft.getInstance().font;

        int color = active ? FastColor.ARGB32.lerp(hoverA, 0xFFD0D0D0, 0xFFFFFFFF) : 0x808080;

        renderScrollingString(graphics, font, 4, WheelAnim.mulAlpha(color, alpha()));
    }

    @Override
    protected void updateWidgetNarration(final NarrationElementOutput narration) {
        defaultButtonNarrationText(narration);
    }
}
