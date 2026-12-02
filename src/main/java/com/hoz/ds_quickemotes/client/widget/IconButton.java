package com.hoz.ds_quickemotes.client.widget;

import com.hoz.ds_quickemotes.client.anim.WheelAnim;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;

public class IconButton extends SimpleButton {
    private final Identifier icon;
    private final int iconSize;

    public IconButton(final int x, final int y, final int width, final int height,
                      final Identifier icon, final int iconSize, final Runnable onPress) {
        super(x, y, width, height, Component.empty(), onPress);
        this.icon = icon;
        this.iconSize = iconSize;
    }

    @Override
    protected void renderFading(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partialTick) {
        super.renderFading(graphics, mouseX, mouseY, partialTick);

        int x = getX() + (getWidth() - iconSize) / 2;
        int y = getY() + (getHeight() - iconSize) / 2;
        AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(icon);
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        graphics.submitGuiElementRenderState(new BlitRenderState(
                RenderPipelines.GUI_TEXTURED,
                TextureSetup.singleTexture(texture.getTextureView(), sampler),
                new Matrix3x2f(graphics.pose()),
                x, y, x + iconSize, y + iconSize,
                0f, 1f, 0f, 1f,
                WheelAnim.mulAlpha(0xFFFFFFFF, alpha()),
                graphics.peekScissorStack()));
    }
}