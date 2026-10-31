package com.hoz.ds_quickemotes.client.widget;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

public final class Hairline {
    private Hairline() { }

    public static void border(final GuiGraphics graphics, final int x, final int y, final int width, final int height, final int color) {
        double scale = scale();
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.scale((float) (1.0 / scale), (float) (1.0 / scale), 1f);
        int x1 = (int) Math.round(x * scale);
        int y1 = (int) Math.round(y * scale);
        int x2 = (int) Math.round((x + width) * scale);
        int y2 = (int) Math.round((y + height) * scale);
        graphics.fill(x1, y1, x2, y1 + 1, color);
        graphics.fill(x1, y2 - 1, x2, y2, color);
        graphics.fill(x1, y1 + 1, x1 + 1, y2 - 1, color);
        graphics.fill(x2 - 1, y1 + 1, x2, y2 - 1, color);
        pose.popPose();
    }

    public static void hLine(final GuiGraphics graphics, final int x1, final int y, final int x2, final int color) {
        double scale = scale();
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.scale((float) (1.0 / scale), (float) (1.0 / scale), 1f);
        int dy = (int) Math.round(y * scale);
        graphics.fill((int) Math.round(x1 * scale), dy, (int) Math.round(x2 * scale), dy + 1, color);
        pose.popPose();
    }

    public static void fill(final GuiGraphics graphics, final float x, final float y,
                            final float width, final float height, final int color) {
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        Matrix4f matrix = graphics.pose().last().pose();
        vertex(vertices, matrix, x, y, color);
        vertex(vertices, matrix, x, y + height, color);
        vertex(vertices, matrix, x + width, y + height, color);
        vertex(vertices, matrix, x + width, y, color);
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

    private static double scale() {
        return Minecraft.getInstance().getWindow().getGuiScale();
    }
}
