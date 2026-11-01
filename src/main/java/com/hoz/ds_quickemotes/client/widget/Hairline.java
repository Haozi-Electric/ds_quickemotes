package com.hoz.ds_quickemotes.client.widget;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

import java.util.List;

public final class Hairline {
    private Hairline() { }

    public static void border(final GuiGraphicsExtractor graphics, final float x, final float y,
                              final float width, final float height, final int color) {
        float t = thickness();
        submit(graphics, List.of(
                new Rect(x, y, x + width, y + t, color),
                new Rect(x, y + height - t, x + width, y + height, color),
                new Rect(x, y + t, x + t, y + height - t, color),
                new Rect(x + width - t, y + t, x + width, y + height - t, color)));
    }

    public static void hLine(final GuiGraphicsExtractor graphics, final float x1, final float y,
                             final float x2, final int color) {
        submit(graphics, List.of(new Rect(x1, y, x2, y + thickness(), color)));
    }

    public static void fill(final GuiGraphicsExtractor graphics, final float x, final float y,
                            final float width, final float height, final int color) {
        submit(graphics, List.of(new Rect(x, y, x + width, y + height, color)));
    }

    private static float thickness() {
        return 1f / Minecraft.getInstance().getWindow().getGuiScale();
    }

    private record Rect(float x0, float y0, float x1, float y1, int color) { }

    private static void submit(final GuiGraphicsExtractor graphics, final List<Rect> rects) {
        Matrix3x2f pose = new Matrix3x2f(graphics.pose());
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for (Rect rect : rects) {
            minX = Math.min(minX, Math.min(rect.x0(), rect.x1()));
            minY = Math.min(minY, Math.min(rect.y0(), rect.y1()));
            maxX = Math.max(maxX, Math.max(rect.x0(), rect.x1()));
            maxY = Math.max(maxY, Math.max(rect.y0(), rect.y1()));
        }
        int bx = (int) Math.floor(minX);
        int by = (int) Math.floor(minY);
        ScreenRectangle bounds = new ScreenRectangle(bx, by,
                Math.max(1, (int) Math.ceil(maxX) - bx), Math.max(1, (int) Math.ceil(maxY) - by))
                .transformMaxBounds(pose);
        ScreenRectangle scissor = graphics.peekScissorStack();
        if (scissor != null) {
            bounds = scissor.intersection(bounds);
        }
        graphics.submitGuiElementRenderState(new RectMesh(pose, List.copyOf(rects), scissor, bounds));
    }

    private record RectMesh(Matrix3x2fc pose, List<Rect> rects, @Nullable ScreenRectangle scissorArea,
                            @Nullable ScreenRectangle bounds) implements GuiElementRenderState {
        @Override
        public void buildVertices(final VertexConsumer consumer) {
            for (Rect rect : rects) {
                consumer.addVertexWith2DPose(pose, rect.x0(), rect.y0()).setColor(rect.color());
                consumer.addVertexWith2DPose(pose, rect.x0(), rect.y1()).setColor(rect.color());
                consumer.addVertexWith2DPose(pose, rect.x1(), rect.y1()).setColor(rect.color());
                consumer.addVertexWith2DPose(pose, rect.x1(), rect.y0()).setColor(rect.color());
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.noTexture();
        }
    }
}
