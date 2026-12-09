package com.hoz.ds_quickemotes.client.wheel;

import com.hoz.ds_quickemotes.client.anim.WheelAnim;
import com.hoz.ds_quickemotes.config.QuickEmotesConfig;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 轮盘矢量渲染（无贴图，纯三角网格）。
 * 图层自底向顶：扇区背景（两种排布统一为深浅交替实色）
 * → 悬停高亮扇区 → 外环指示灯弧 → 文字。
 * 所有角度为屏幕坐标角度（0°=正右，顺时针），与 {@link WheelLayout#sectorAt} 一致。
 */
public final class WheelRenderer {
    /** 通用暗色基准（其他控件复用） */
    public static final int COLOR_BACKGROUND = 0x80101010;
    /** 亮灯扇区底色（径向排布） */
    public static final int COLOR_BACKGROUND_ACTIVE = 0x98080808;
    /** 「取消所有表情」扇区底色 */
    public static final int COLOR_CANCEL_BACKGROUND = 0x80606060;
    /** 表情扇区交替底色：深端 / 浅端 */
    public static final int COLOR_SECTOR_GRADIENT_DARK = 0x800C0C0C;
    public static final int COLOR_SECTOR_GRADIENT_LIGHT = 0x80202020;
    /** 悬浮排布下亮灯扇区 */
    public static final int COLOR_SECTOR_ACTIVE_FLOATING = 0x90040404;
    /** 悬停高亮：浅蓝 */
    public static final int COLOR_HIGHLIGHT = 0xFF00B2FF;
    /** 「取消所有表情」扇区高亮：红 */
    public static final int COLOR_CANCEL = 0xFFCE3535;
    /** 外环指示灯（条目全部在播）：亮黄 */
    public static final int COLOR_INDICATOR = 0xFFFFD84D;
    /** 外环指示灯（条目部分在播，如组合里有一次性表情播完退出了）：橙色 */
    public static final int COLOR_INDICATOR_PARTIAL = 0xFFFF9800;
    /** 外环指示灯（强制循环中）：红色 */
    public static final int COLOR_INDICATOR_FORCED = 0xFFFF3B30;

    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final float TEXT_MIN_SCALE = 0.4f;
    private static final float TEXT_DEFAULT_SCALE = 1.0f;
    private static final int TEXT_MAX_LINES = 3;
    /** 断行拆进词中间时的代价（让拆行优先落在词与词之间） */
    private static final double TEXT_BREAK_PENALTY = 8;
    /** 文字与内外边缘的径向留白 */
    private static final double TEXT_PADDING = 6;
    private static final double TEXT_EDGE_MARGIN = 0.5;

    /** 指示灯状态：熄灭 / 条目全部在播（黄） / 部分在播（橙） / 强制循环（红） */
    public enum IndicatorState { OFF, FULL, PARTIAL, FORCED }

    /**
     * 页面上一个扇区的内容：标签 + 指示灯动画值（由屏幕逐帧平滑后传入）。
     *
     * @param indicatorColor     指示灯 ARGB（alpha 通道 = 强度 × 255，熄灭时为 0）
     * @param indicatorIntensity 指示灯强度 0~1（驱动底色变暗的过渡）
     * @param labelGrow          横版悬浮标签放大强度 0~1（选中放大动画）
     */
    public record Slot(String label, int indicatorColor, float indicatorIntensity, float labelGrow) { }

    private WheelRenderer() { }

    public static void render(final GuiGraphicsExtractor graphics, final WheelLayout layout, final int centerX, final int centerY,
                              final List<Slot> slots, final QuickEmotesConfig.LabelStyle labelStyle,
                              final int labelLeftBound, final int labelRightBound, final float alpha,
                              final float geometryScale, final float hoverPosDeg, final float hoverAlpha,
                              final float hoverRedness) {
        if (alpha <= 0.004f) {
            return;
        }

        // 开屏/关屏的整体不透明度：所有几何与文字统一乘进各自的 alpha
        final int textColor = WheelAnim.mulAlpha(TEXT_COLOR, alpha);
        List<Quad> quads = new ArrayList<>();

        // 扇区背景：两种排布统一为深浅交替实色；指示灯强度越高底色越暗，平滑过渡
        boolean floatingStyle = labelStyle == QuickEmotesConfig.LabelStyle.FLOATING;
        int activeColor = floatingStyle ? COLOR_SECTOR_ACTIVE_FLOATING : COLOR_BACKGROUND_ACTIVE;

        for (int sector = 1; sector < layout.sectorCount(); sector++) {
            float intensity = slots.size() > sector ? slots.get(sector).indicatorIntensity() : 0f;
            int background = ARGB.srgbLerp(intensity, sectorBaseColor(sector, layout.sectorCount()), activeColor);
            emitAnnulus(quads, centerX, centerY, layout.centerHoleRadius(), layout.outerRadius(),
                    layout.startAngleDeg(sector), layout.endAngleDeg(sector),
                    WheelAnim.mulAlpha(background, alpha));
        }

        emitAnnulus(quads, centerX, centerY, layout.centerHoleRadius(), layout.outerRadius(),
                layout.startAngleDeg(WheelLayout.CANCEL_SECTOR), layout.endAngleDeg(WheelLayout.CANCEL_SECTOR),
                WheelAnim.mulAlpha(COLOR_CANCEL_BACKGROUND, alpha));

        // 悬停高亮：单个楔形平滑滑向目标扇区（角度由屏幕动画驱动），颜色蓝↔红平滑过渡
        if (hoverAlpha > 0.004f) {
            int color = ARGB.srgbLerp(hoverRedness, COLOR_HIGHLIGHT, COLOR_CANCEL);
            double half = layout.sectorDegrees() / 2.0;
            emitAnnulus(quads, centerX, centerY, layout.centerHoleRadius(), layout.outerRadius(),
                    hoverPosDeg - half, hoverPosDeg + half, WheelAnim.mulAlpha(color, alpha * hoverAlpha));
        }

        // 外环指示灯：取消扇区没有指示灯（颜色与强度由屏幕平滑后传入）
        for (int sector = 1; sector < layout.sectorCount(); sector++) {
            if (slots.size() <= sector || slots.get(sector).indicatorIntensity() <= 0.004f) {
                continue;
            }
            emitAnnulus(quads, centerX, centerY, layout.bandInnerRadius(), layout.outerRadius(),
                    layout.startAngleDeg(sector), layout.endAngleDeg(sector),
                    WheelAnim.mulAlpha(slots.get(sector).indicatorColor(), alpha));
        }

        submitGeometry(graphics, centerX, centerY, layout.outerRadius(), quads);

        for (int sector = 0; sector < layout.sectorCount() && sector < slots.size(); sector++) {
            String label = slots.get(sector).label();
            if (label.isEmpty()) {
                continue;
            }

            boolean floating = labelStyle == QuickEmotesConfig.LabelStyle.FLOATING;

            if (floating) {
                drawFloatingLabel(graphics, layout, centerX, centerY, sector, label, labelLeftBound, labelRightBound,
                        textColor, slots.get(sector).labelGrow());
            } else {
                drawSectorText(graphics, layout, centerX, centerY, sector, label, textColor, geometryScale);
            }
        }
    }

    // ------------------------------------------------------------ 几何网格

    /** 一段四边形：四个顶点 + 两组颜色（起始边 / 终到边） */
    private record Quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3,
                        int colorA, int colorB) { }

    /** 整页几何打包成一个 GUI 渲染状态，避免逐元素分层与批次顺序问题 */
    private static void submitGeometry(final GuiGraphicsExtractor graphics, final int centerX, final int centerY,
                                       final double outerRadius, final List<Quad> quads) {
        if (quads.isEmpty()) {
            return;
        }

        Matrix3x2f pose = new Matrix3x2f(graphics.pose());
        ScreenRectangle scissor = graphics.peekScissorStack();
        int radius = (int) Math.ceil(outerRadius) + 2;
        ScreenRectangle bounds = new ScreenRectangle(centerX - radius, centerY - radius, radius * 2, radius * 2)
                .transformMaxBounds(pose);
        if (scissor != null) {
            bounds = scissor.intersection(bounds);
        }

        graphics.submitGuiElementRenderState(new WheelMesh(pose, quads, scissor, bounds));
    }

    private record WheelMesh(Matrix3x2fc pose, List<Quad> quads, @Nullable ScreenRectangle scissorArea,
                             @Nullable ScreenRectangle bounds) implements GuiElementRenderState {
        @Override
        public void buildVertices(final VertexConsumer consumer) {
            for (Quad quad : quads) {
                consumer.addVertexWith2DPose(pose, quad.x0(), quad.y0()).setColor(quad.colorA());
                consumer.addVertexWith2DPose(pose, quad.x1(), quad.y1()).setColor(quad.colorB());
                consumer.addVertexWith2DPose(pose, quad.x2(), quad.y2()).setColor(quad.colorB());
                consumer.addVertexWith2DPose(pose, quad.x3(), quad.y3()).setColor(quad.colorA());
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

    /** 从「取消所有表情」扇区逆时针数，表情扇区按深-浅-深-浅交替。 */
    private static int sectorBaseColor(final int sector, final int sectorCount) {
        int stepsCounterClockwise = sectorCount - 1 - sector;
        return (stepsCounterClockwise & 1) == 0 ? COLOR_SECTOR_GRADIENT_DARK : COLOR_SECTOR_GRADIENT_LIGHT;
    }

    /** 环形扇区网格（单色；三角化：每步一个环形四边形，最多 4° 一步） */
    private static void emitAnnulus(final List<Quad> quads, final int centerX, final int centerY,
                                    final double innerRadius, final double outerRadius,
                                    final double startDeg, final double endDeg, final int argb) {
        double span = endDeg - startDeg;
        int steps = Math.max(1, (int) Math.ceil(span / 4.0));
        double step = Math.toRadians(span / steps);
        double angle = Math.toRadians(startDeg);

        for (int i = 0; i < steps; i++) {
            double next = angle + step;
            emitQuad(quads, centerX, centerY, innerRadius, outerRadius,
                    (float) Math.cos(angle), (float) Math.sin(angle),
                    (float) Math.cos(next), (float) Math.sin(next), argb, argb);
            angle = next;
        }
    }

    /**
     * 一段环形四边形。顶点绕序必须与 GUI 管线的背面剔除匹配：
     * 与 {@code GuiGraphicsExtractor.fill} 同向（上左 → 下左 → 下右 → 上右）；写反整圈都会被剔除。
     */
    private static void emitQuad(final List<Quad> quads, final int centerX, final int centerY,
                                 final double innerRadius, final double outerRadius,
                                 final float cosA, final float sinA, final float cosB, final float sinB,
                                 final int colorA, final int colorB) {
        quads.add(new Quad(
                (float) (centerX + innerRadius * cosA), (float) (centerY + innerRadius * sinA),
                (float) (centerX + innerRadius * cosB), (float) (centerY + innerRadius * sinB),
                (float) (centerX + outerRadius * cosB), (float) (centerY + outerRadius * sinB),
                (float) (centerX + outerRadius * cosA), (float) (centerY + outerRadius * sinA),
                colorA, colorB));
    }

    // ------------------------------------------------------------ 标签排布

    /**
     * 横版悬浮标签：
     * 在扇区中心角方向、轮盘外缘之外取一个锚点，标签水平摆放——
     * 右半圈以锚点为左端向外展开，左半圈以锚点为右端向内收拢，使文字保持横向可读；
     * 摆放结果整体限制在安全放置区内：屏幕边距之内，且不进入顶部名称栏与底部页码行。
     */
    private static void drawFloatingLabel(final GuiGraphicsExtractor graphics, final WheelLayout layout,
                                          final int centerX, final int centerY, final int sector, final String label,
                                          final int leftBound, final int rightBound, final int textColor,
                                          final float labelGrow) {
        Font font = Minecraft.getInstance().font;
        double angle = Math.toRadians(layout.centerAngleDeg(sector));
        double anchorDistance = layout.outerRadius() + 4;
        double anchorX = centerX + Math.cos(angle) * anchorDistance;
        double anchorY = centerY + Math.sin(angle) * anchorDistance;

        // 走廊内超宽时截断（走廊由屏幕两侧元素夹出，避免与属性面板/预览区重叠）
        int corridorWidth = Math.max(20, rightBound - leftBound);
        String text = label;
        if (font.width(text) > corridorWidth) {
            text = font.plainSubstrByWidth(text, corridorWidth - 6) + "…";
        }

        int textWidth = font.width(text);
        int textHeight = font.lineHeight;

        // 选中标签放大：摆放与夹取都按缩放后尺寸算，放大后不越走廊/安全带
        float scale = 1f + WheelAnim.LABEL_GROW * labelGrow;
        double scaledWidth = textWidth * scale;
        double scaledHeight = textHeight * scale;

        // 先求出标签矩形，再统一夹取，避免逐轴分支
        double left = anchorX >= centerX ? anchorX : anchorX - scaledWidth;
        double top = anchorY - scaledHeight / 2.0;

        left = Mth.clamp(left, (double) leftBound, rightBound - scaledWidth);
        top = Mth.clamp(top, centerY - layout.outerRadius() + 1.0, centerY + layout.outerRadius() + 8.0 - scaledHeight);

        // 以「靠轮盘的锚边 + 行垂直中心」为原点缩放 → 向外扩张，不向轮盘扑
        boolean rightHalf = anchorX >= centerX;
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate((float) (rightHalf ? left : left + scaledWidth), (float) (top + scaledHeight / 2.0));
        pose.scale(scale, scale);
        graphics.text(font, text, (int) (rightHalf ? 0 : -textWidth), (int) (-textHeight / 2.0), textColor, true);
        pose.popMatrix();
    }

    /**
     * 径向文字：水平排布。
     * 依次尝试 1→2→3 行，优先在默认字号下换行；仍放不下才缩小字号，最后省略。
     * 文本块不再固定在扇区正中：沿角平分线搜索最优半径，使其同时贴近环带与扇区夹角边界。
     */
    private static void drawSectorText(final GuiGraphicsExtractor graphics, final WheelLayout layout,
                                       final int centerX, final int centerY,
                                       final int sector, final String label, final int textColor,
                                       final float geometryScale) {
        Font font = Minecraft.getInstance().font;

        double actualInner = layout.centerHoleRadius() + TEXT_PADDING;
        double actualOuter = layout.bandInnerRadius() - TEXT_PADDING;
        if (actualOuter <= actualInner) {
            return;
        }

        // 排版决策用名义几何（开/关屏动画缩放半径时，行数与字号不跳变），绘制时再乘回动画缩放。
        // 注意：TEXT_PADDING 是固定值，不能跟着半径一起除以缩放，否则名义可用宽度会随动画漂移。
        float fitFactor = Math.max(geometryScale, 0.05f);
        double nominalInner = layout.centerHoleRadius() / fitFactor + TEXT_PADDING;
        double nominalOuter = layout.bandInnerRadius() / fitFactor - TEXT_PADDING;
        if (nominalOuter <= nominalInner) {
            return;
        }

        double centerRad = Math.toRadians(layout.centerAngleDeg(sector));
        double halfAngle = Math.toRadians(Math.min(layout.sectorDegrees(), 180.0)) / 2.0;
        FittedText fitted = fitHorizontal(font, label, nominalInner, nominalOuter, centerRad, halfAngle);
        float scale = fitted.scale() * fitFactor;

        List<String> lines = fitted.lines();
        double anchorRadius = fitted.radius() * fitFactor;
        double anchorX = centerX + Math.cos(centerRad) * anchorRadius;
        double anchorY = centerY + Math.sin(centerRad) * anchorRadius;

        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate((float) anchorX, (float) anchorY);
        pose.scale(scale, scale);

        double y = -lines.size() * font.lineHeight / 2.0;
        for (String line : lines) {
            graphics.text(font, line, (int) Math.round(-font.width(line) / 2.0), (int) Math.round(y),
                    textColor, true);
            y += font.lineHeight;
        }

        pose.popMatrix();
    }

    private record FittedText(List<String> lines, float scale, double radius) { }

    private record Placement(float scale, double radius) { }

    private static FittedText fitHorizontal(final Font font, final String label,
                                            final double rInner, final double rOuter,
                                            final double centerRad, final double halfAngle) {
        double ux = Math.cos(centerRad);
        double uy = Math.sin(centerRad);
        double cosHalf = Math.cos(halfAngle);
        double cosHalfSq = cosHalf * cosHalf;
        double desired = centroidRadius(rInner, rOuter, halfAngle);

        FittedText wrapped = null;
        FittedText shrunk = null;
        Placement fallback = null;

        for (int lineCount = 1; lineCount <= TEXT_MAX_LINES; lineCount++) {
            List<String> lines = splitBalanced(font, label, lineCount);
            if (lines.size() != lineCount) {
                break;
            }

            int widest = 1;
            for (String line : lines) {
                widest = Math.max(widest, font.width(line));
            }

            Placement placement = bestPlacement(font, widest, lineCount * font.lineHeight,
                    rInner, rOuter, ux, uy, cosHalfSq, desired);

            if (placement.scale() >= TEXT_DEFAULT_SCALE) {
                if (wrapped == null) {
                    wrapped = new FittedText(lines, TEXT_DEFAULT_SCALE, placement.radius());
                }
            } else if (placement.scale() >= TEXT_MIN_SCALE) {
                if (shrunk == null || placement.scale() > shrunk.scale() * 1.03f) {
                    shrunk = new FittedText(lines, placement.scale(), placement.radius());
                }
            }

            if (fallback == null || placement.scale() > fallback.scale()) {
                fallback = placement;
            }
        }

        if (wrapped != null) {
            return wrapped;
        }
        if (shrunk != null) {
            return shrunk;
        }

        int chars = (int) Math.floor(font.width(label) * fallback.scale() / TEXT_MIN_SCALE) - font.width("…");
        String clipped = chars > 0 ? font.plainSubstrByWidth(label, chars) + "…" : label;
        return new FittedText(List.of(clipped), TEXT_MIN_SCALE, fallback.radius());
    }

    private static Placement bestPlacement(final Font font, final int widest, final double blockHeight,
                                           final double rInner, final double rOuter,
                                           final double ux, final double uy, final double cosHalfSq,
                                           final double desired) {
        double lo = rInner + 1.0;
        double hi = rOuter - 1.0;
        if (hi <= lo) {
            return new Placement(0f, (rInner + rOuter) * 0.5);
        }

        final double invPhi = 0.6180339887498949;
        double c = hi - invPhi * (hi - lo);
        double d = lo + invPhi * (hi - lo);
        float fc = maxScaleAt(widest, blockHeight, c, ux, uy, cosHalfSq, rInner, rOuter);
        float fd = maxScaleAt(widest, blockHeight, d, ux, uy, cosHalfSq, rInner, rOuter);

        for (int i = 0; i < 22; i++) {
            if (fc > fd) {
                hi = d;
                d = c;
                fd = fc;
                c = hi - invPhi * (hi - lo);
                fc = maxScaleAt(widest, blockHeight, c, ux, uy, cosHalfSq, rInner, rOuter);
            } else {
                lo = c;
                c = d;
                fc = fd;
                d = lo + invPhi * (hi - lo);
                fd = maxScaleAt(widest, blockHeight, d, ux, uy, cosHalfSq, rInner, rOuter);
            }
        }

        double radius = (lo + hi) * 0.5;
        float scale = maxScaleAt(widest, blockHeight, radius, ux, uy, cosHalfSq, rInner, rOuter);

        // 接近默认字号时，在峰值附近找一个能真正按默认字号放下的位置，避免亚像素缩放
        if (scale >= TEXT_DEFAULT_SCALE - 0.01f) {
            final double halfWindow = 1.5;
            for (int i = 0; i <= 30; i++) {
                double candidate = radius - halfWindow + 2.0 * halfWindow * i / 30.0;
                if (candidate >= rInner && candidate <= rOuter
                        && fitsAt(widest, blockHeight, TEXT_DEFAULT_SCALE, candidate,
                        ux, uy, cosHalfSq, rInner, rOuter)) {
                    scale = TEXT_DEFAULT_SCALE;
                    radius = candidate;
                    break;
                }
            }
        }

        if (fitsAt(widest, blockHeight, Math.min(scale, TEXT_DEFAULT_SCALE), desired,
                ux, uy, cosHalfSq, rInner, rOuter)) {
            radius = desired;
        }

        return new Placement(scale, radius);
    }

    private static float maxScaleAt(final int widest, final double blockHeight, final double radius,
                                    final double ux, final double uy, final double cosHalfSq,
                                    final double rInner, final double rOuter) {
        if (fitsAt(widest, blockHeight, TEXT_DEFAULT_SCALE, radius, ux, uy, cosHalfSq, rInner, rOuter)) {
            return TEXT_DEFAULT_SCALE;
        }

        float low = 0f;
        float high = TEXT_DEFAULT_SCALE;
        for (int i = 0; i < 12; i++) {
            float mid = (low + high) * 0.5f;
            if (fitsAt(widest, blockHeight, mid, radius, ux, uy, cosHalfSq, rInner, rOuter)) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return low;
    }

    private static boolean fitsAt(final int widest, final double blockHeight, final float scale,
                                  final double anchorRadius, final double ux, final double uy,
                                  final double cosHalfSq, final double rInner, final double rOuter) {
        return rectFits(ux * anchorRadius, uy * anchorRadius,
                widest * scale / 2.0 + TEXT_EDGE_MARGIN,
                blockHeight * scale / 2.0 + TEXT_EDGE_MARGIN,
                ux, uy, cosHalfSq, rInner, rOuter);
    }

    /** 水平文本块的四角都必须落在环带内，且位于扇区夹角内。 */
    private static boolean rectFits(final double cx, final double cy,
                                    final double halfWidth, final double halfHeight,
                                    final double ux, final double uy, final double cosHalfSq,
                                    final double rInner, final double rOuter) {
        double minRadiusSq = rInner * rInner;
        double maxRadiusSq = rOuter * rOuter;

        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                double x = cx + sx * halfWidth;
                double y = cy + sy * halfHeight;
                double radiusSq = x * x + y * y;
                if (radiusSq < minRadiusSq || radiusSq > maxRadiusSq) {
                    return false;
                }

                double dot = x * ux + y * uy;
                if (dot < 0 || dot * dot < radiusSq * cosHalfSq) {
                    return false;
                }
            }
        }
        return true;
    }

    private static double centroidRadius(final double rInner, final double rOuter, final double halfAngle) {
        double angle = Math.max(halfAngle, 1.0e-4);
        double radial = (2.0 / 3.0) * (rOuter * rOuter * rOuter - rInner * rInner * rInner)
                / (rOuter * rOuter - rInner * rInner);
        return radial * Math.sin(angle) / angle;
    }

    /**
     * 把文本拆成 lineCount 行：最小化「最长行宽度 + 断词惩罚」（DP，文本很短，代价可忽略）。
     * 无法合理拆分时返回单行。
     */
    private static List<String> splitBalanced(final Font font, final String text, final int lineCount) {
        int length = text.length();
        if (lineCount <= 1 || length < lineCount) {
            return List.of(text);
        }

        double[][] best = new double[lineCount + 1][length + 1];
        int[][] cut = new int[lineCount + 1][length + 1];
        for (double[] row : best) {
            java.util.Arrays.fill(row, Double.MAX_VALUE);
        }
        best[0][0] = 0;

        for (int k = 1; k <= lineCount; k++) {
            for (int end = k; end <= length; end++) {
                for (int start = k - 1; start < end; start++) {
                    if (best[k - 1][start] == Double.MAX_VALUE || !canBreakAt(text, start)) {
                        continue;
                    }

                    double cost = Math.max(best[k - 1][start],
                            font.width(text.substring(start, end)) + breakPenalty(text, start));
                    if (cost < best[k][end]) {
                        best[k][end] = cost;
                        cut[k][end] = start;
                    }
                }
            }
        }

        if (best[lineCount][length] == Double.MAX_VALUE) {
            return List.of(text);
        }

        List<String> lines = new ArrayList<>(lineCount);
        int end = length;
        for (int k = lineCount; k >= 1; k--) {
            int start = cut[k][end];
            String line = text.substring(start, end).trim();
            if (line.isEmpty()) {
                return List.of(text); // 拆分结果退化（例如空格过多），放弃拆行
            }
            lines.add(line);
            end = start;
        }
        Collections.reverse(lines);
        return lines;
    }

    /** 只在词间（空格）或 CJK 字符间断行；拉丁单词内部禁止切开。 */
    private static boolean canBreakAt(final String text, final int index) {
        if (index <= 0 || index >= text.length()) {
            return true;
        }
        char before = text.charAt(index - 1);
        char after = text.charAt(index);
        if (before == ' ' || after == ' ') {
            return true;
        }
        return isCjk(before) || isCjk(after);
    }

    private static boolean isCjk(final char c) {
        return switch (Character.UnicodeScript.of(c)) {
            case HAN, HIRAGANA, KATAKANA, HANGUL -> true;
            default -> false;
        };
    }

    /** 空格断行无惩罚；CJK 字符间断行有小惩罚，让词间断行优先 */
    private static double breakPenalty(final String text, final int cutIndex) {
        if (cutIndex <= 0 || cutIndex >= text.length()) {
            return 0;
        }
        char before = text.charAt(cutIndex - 1);
        char after = text.charAt(cutIndex);
        return (before == ' ' || after == ' ') ? 0 : TEXT_BREAK_PENALTY;
    }
}
