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

import java.util.List;

public class SimpleRow extends FadingWidget {
    public enum Arrow { LEFT, RIGHT }

    private final Runnable onPress;
    private boolean selected;
    private float hoverA;

    private int textColorOverride;

    private Arrow hoverArrow;

    private List<Component> hoverHint;

    public SimpleRow(final int x, final int y, final int width, final int height, final Component message, final Runnable onPress) {
        super(x, y, width, height, message);
        this.onPress = onPress;
    }

    public void setSelected(final boolean selected) {
        this.selected = selected;
    }

    public void setTextColorOverride(final int textColorOverride) {
        this.textColorOverride = textColorOverride;
    }

    public void setHoverArrow(final Arrow hoverArrow) {
        this.hoverArrow = hoverArrow;
    }

    public void setHoverHint(final Component hoverHint) {
        this.hoverHint = hoverHint == null ? null : List.of(hoverHint);
    }

    public void setHoverLines(final List<Component> hoverLines) {
        this.hoverHint = hoverLines == null || hoverLines.isEmpty() ? null : List.copyOf(hoverLines);
    }

    public List<Component> getHoverHint() {
        return hoverHint;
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
        hoverA = WheelAnim.smooth(hoverA, (active && isHovered()) ? 1f : 0f, WheelAnim.BUTTON_TAU, frameDelta());

        Font font = Minecraft.getInstance().font;
        String text = getMessage().getString();
        int maxWidth = getWidth() - 12 - (hoverArrow != null ? 14 : 0);
        int color;
        if (textColorOverride != 0) {
            color = textColorOverride;
        } else if (!active) {
            color = 0xFF70757C;
        } else {
            color = FastColor.ARGB32.lerp(Math.max(hoverA, selected ? 1f : 0f), 0xFFD0D0D0, 0xFFFFFFFF);
        }
        int textColor = WheelAnim.mulAlpha(color, alpha());
        int textX = getX() + 8;
        if (isHovered() && font.width(text) > maxWidth) {
            renderScrollingString(graphics, font, getMessage(), textX, getY(),
                    textX + maxWidth, getY() + getHeight(), textColor);
        } else {
            if (font.width(text) > maxWidth) {
                text = font.plainSubstrByWidth(text, Math.max(0, maxWidth - 4)) + "…";
            }
            graphics.drawString(font, text, textX, getY() + (getHeight() - 8) / 2, textColor, false);
        }

        if (active && hoverArrow != null && hoverA > 0.05f) {
            VectorIcons.triangle(graphics, getX() + getWidth() - 12, getY() + (getHeight() - 8) / 2,
                    4, 8, hoverArrow == Arrow.LEFT, WheelAnim.mulAlpha(0xFFFFFFFF, alpha() * hoverA));
        }
    }

    @Override
    protected void updateWidgetNarration(final NarrationElementOutput narration) {
        defaultButtonNarrationText(narration);
    }
}
