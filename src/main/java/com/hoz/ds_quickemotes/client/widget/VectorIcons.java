package com.hoz.ds_quickemotes.client.widget;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

public final class VectorIcons {
    private VectorIcons() { }

    public static void triangle(final GuiGraphicsExtractor graphics, final float x, final float y,
                                final float width, final float height, final boolean left, final int color) {
        float tipY = y + height / 2f;
        float[] xs;
        float[] ys;
        if (left) {
            xs = new float[]{x, x, x + width, x + width};
            ys = new float[]{tipY - 0.01f, tipY + 0.01f, y + height, y};
        } else {
            xs = new float[]{x, x, x + width, x + width};
            ys = new float[]{y, y + height, tipY + 0.01f, tipY - 0.01f};
        }

        Matrix3x2f pose = new Matrix3x2f(graphics.pose());
        ScreenRectangle scissor = graphics.peekScissorStack();
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        ScreenRectangle bounds = new ScreenRectangle(bx, by,
                Math.max(1, (int) Math.ceil(width) + 1), Math.max(1, (int) Math.ceil(height) + 1))
                .transformMaxBounds(pose);
        if (scissor != null) {
            bounds = scissor.intersection(bounds);
        }

        graphics.submitGuiElementRenderState(new TriangleMesh(pose, xs, ys, color, scissor, bounds));
    }

    private record TriangleMesh(Matrix3x2fc pose, float[] xs, float[] ys, int color,
                                @Nullable ScreenRectangle scissorArea,
                                @Nullable ScreenRectangle bounds) implements GuiElementRenderState {
        @Override
        public void buildVertices(final VertexConsumer consumer) {
            for (int i = 0; i < 4; i++) {
                consumer.addVertexWith2DPose(pose, xs[i], ys[i]).setColor(color);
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
