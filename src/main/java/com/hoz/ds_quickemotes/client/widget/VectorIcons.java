package com.hoz.ds_quickemotes.client.widget;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

public final class VectorIcons {
    private VectorIcons() { }

    public static void triangle(final GuiGraphics graphics, final int x, final int y, final int width,
                                final int height, final boolean left, final int color) {
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        Matrix4f matrix = graphics.pose().last().pose();
        float tipY = y + height / 2f;
        if (left) {
            vertex(vertices, matrix, x, tipY - 0.01f, color);
            vertex(vertices, matrix, x, tipY + 0.01f, color);
            vertex(vertices, matrix, x + width, y + height, color);
            vertex(vertices, matrix, x + width, y, color);
        } else {
            vertex(vertices, matrix, x, y, color);
            vertex(vertices, matrix, x, y + height, color);
            vertex(vertices, matrix, x + width, tipY + 0.01f, color);
            vertex(vertices, matrix, x + width, tipY - 0.01f, color);
        }
        graphics.flush();
    }

    private static void vertex(final VertexConsumer vertices, final Matrix4f matrix,
                               final float x, final float y, final int color) {
        float alpha = ((color >> 24) & 0xFF) / 255f;
        float red = ((color >> 16) & 0xFF) / 255f;
        float green = ((color >> 8) & 0xFF) / 255f;
        float blue = (color & 0xFF) / 255f;
        vertices.addVertex(matrix, x, y, 0).setColor(red, green, blue, alpha);
    }
}
