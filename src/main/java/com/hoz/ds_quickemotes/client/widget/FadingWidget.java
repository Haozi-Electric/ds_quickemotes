package com.hoz.ds_quickemotes.client.widget;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** 支持整体透明度淡入淡出的控件基类（开屏/关屏动画期间由屏幕统一驱动）。 */
public abstract class FadingWidget extends AbstractWidget {
    private float alpha = 1f;

    protected FadingWidget(final int x, final int y, final int width, final int height, final Component message) {
        super(x, y, width, height, message);
    }

    public void setAlpha(final float alpha) {
        this.alpha = Mth.clamp(alpha, 0f, 1f);
    }

    protected final float alpha() {
        return alpha;
    }

    @Override
    protected void renderWidget(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick) {
        if (alpha <= 0.004f) {
            return;
        }
        renderFading(graphics, mouseX, mouseY, partialTick);
    }

    protected abstract void renderFading(GuiGraphics graphics, int mouseX, int mouseY, float partialTick);
}
