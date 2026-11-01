package com.hoz.ds_quickemotes.client.widget;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class WheelStyle {
    public static final int FILL = 0x98101010;

    public static final int FILL_HOVER = 0xA01A222C;

    public static final int BORDER = 0x55FFFFFF;

    public static final int TEXT = 0xFFFFFF;
    public static final int TEXT_DIM = 0xD0D0D0;
    public static final int ACCENT = 0xFF00B2FF;

    private WheelStyle() { }

    public static void panel(final GuiGraphicsExtractor graphics, final int left, final int top, final int right, final int bottom,
                             final int fill, final int border) {
        graphics.fill(left, top, right, bottom, fill);
        Hairline.border(graphics, left, top, right - left, bottom - top, border);
    }
}
