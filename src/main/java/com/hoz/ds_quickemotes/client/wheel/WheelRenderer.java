package com.hoz.ds_quickemotes.client.wheel;

import com.hoz.ds_quickemotes.client.anim.WheelAnim;
import com.hoz.ds_quickemotes.config.QuickEmotesConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class WheelRenderer {
    public static final int COLOR_BACKGROUND = 0x80101010;

    public static final int COLOR_BACKGROUND_ACTIVE = 0x98080808;

    public static final int COLOR_CANCEL_BACKGROUND = 0x80606060;

    public static final int COLOR_SECTOR_GRADIENT_LIGHT = 0x80202020;
    public static final int COLOR_SECTOR_GRADIENT_DARK = 0x800C0C0C;

    public static final int COLOR_SECTOR_ACTIVE_FLOATING = 0x90040404;

    public static final int COLOR_HIGHLIGHT = 0xFF00B2FF;

    public static final int COLOR_CANCEL = 0xFFCE3535;

    public static final int COLOR_INDICATOR = 0xFFFFD84D;

    public static final int COLOR_INDICATOR_PARTIAL = 0xFFFF9800;

    public static final int COLOR_INDICATOR_FORCED = 0xFFFF3B30;

    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final float TEXT_MIN_SCALE = 0.4f;
    private static final float TEXT_DEFAULT_SCALE = 1.0f;

    private static final int TEXT_MAX_LINES = 3;

    private static final double TEXT_BREAK_PENALTY = 8;

    private static final double TEXT_PADDING = 6;

    private static final double TEXT_EDGE_MARGIN = 0.5;

    public enum IndicatorState { OFF, FULL, PARTIAL, FORCED }

    public record Slot(String label, int indicatorColor, float indicatorIntensity, float labelGrow) { }

    private WheelRenderer() { }

    public static void render(final GuiGraphics graphics, final WheelLayout layout, final int centerX, final int centerY,
                              final List<Slot> slots, final QuickEmotesConfig.LabelStyle labelStyle,
                              final int labelLeftBound, final int labelRightBound, final float alpha,
                              final float geometryScale, final float hoverPosDeg, final float hoverAlpha,
                              final float hoverRedness) {
        if (alpha <= 0.004f) {
            return;
        }

        final int textColor = WheelAnim.mulAlpha(TEXT_COLOR, alpha);
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        Matrix4f matrix = graphics.pose().last().pose();

        boolean floatingStyle = labelStyle == QuickEmotesConfig.LabelStyle.FLOATING;
        int activeColor = floatingStyle ? COLOR_SECTOR_ACTIVE_FLOATING : COLOR_BACKGROUND_ACTIVE;

        for (int sector = 1; sector < layout.sectorCount(); sector++) {
            float intensity = slots.size() > sector ? slots.get(sector).indicatorIntensity() : 0f;
            int background = FastColor.ARGB32.lerp(intensity, sectorBaseColor(sector, layout.sectorCount()), activeColor);
            emitAnnulus(vertices, matrix, centerX, centerY, layout.centerHoleRadius(), layout.outerRadius(),
                    layout.startAngleDeg(sector), layout.endAngleDeg(sector),
                    WheelAnim.mulAlpha(background, alpha));
        }

        emitAnnulus(vertices, matrix, centerX, centerY, layout.centerHoleRadius(), layout.outerRadius(),
                layout.startAngleDeg(WheelLayout.CANCEL_SECTOR), layout.endAngleDeg(WheelLayout.CANCEL_SECTOR),
                WheelAnim.mulAlpha(COLOR_CANCEL_BACKGROUND, alpha));

        if (hoverAlpha > 0.004f) {
            int color = FastColor.ARGB32.lerp(hoverRedness, COLOR_HIGHLIGHT, COLOR_CANCEL);
            double half = layout.sectorDegrees() / 2.0;
            emitAnnulus(vertices, matrix, centerX, centerY, layout.centerHoleRadius(), layout.outerRadius(),
                    hoverPosDeg - half, hoverPosDeg + half, WheelAnim.mulAlpha(color, alpha * hoverAlpha));
        }

        for (int sector = 1; sector < layout.sectorCount(); sector++) {
            if (slots.size() <= sector || slots.get(sector).indicatorIntensity() <= 0.004f) {
                continue;
            }
            emitAnnulus(vertices, matrix, centerX, centerY, layout.bandInnerRadius(), layout.outerRadius(),
                    layout.startAngleDeg(sector), layout.endAngleDeg(sector),
                    WheelAnim.mulAlpha(slots.get(sector).indicatorColor(), alpha));
        }

        graphics.flush();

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

    /** 从「取消所有表情」扇区逆时针数，表情扇区按深-浅-深-浅交替。 */
    private static int sectorBaseColor(final int sector, final int sectorCount) {
        int stepsCounterClockwise = sectorCount - 1 - sector;
        return (stepsCounterClockwise & 1) == 0 ? COLOR_SECTOR_GRADIENT_DARK : COLOR_SECTOR_GRADIENT_LIGHT;
    }

    private static void emitAnnulus(final VertexConsumer vertices, final Matrix4f matrix,
                                    final int centerX, final int centerY,
                                    final double innerRadius, final double outerRadius,
                                    final double startDeg, final double endDeg, final int argb) {
        double span = endDeg - startDeg;
        int steps = Math.max(1, (int) Math.ceil(span / 4.0));
        double step = Math.toRadians(span / steps);
        double angle = Math.toRadians(startDeg);

        for (int i = 0; i < steps; i++) {
            double next = angle + step;
            emitQuad(vertices, matrix, centerX, centerY, innerRadius, outerRadius,
                    (float) Math.cos(angle), (float) Math.sin(angle),
                    (float) Math.cos(next), (float) Math.sin(next), argb, argb);
            angle = next;
        }
    }

    private static void emitQuad(final VertexConsumer vertices, final Matrix4f matrix,
                                 final int centerX, final int centerY,
                                 final double innerRadius, final double outerRadius,
                                 final float cosA, final float sinA, final float cosB, final float sinB,
                                 final int colorA, final int colorB) {
        vertex(vertices, matrix, centerX + innerRadius * cosA, centerY + innerRadius * sinA, colorA);
        vertex(vertices, matrix, centerX + innerRadius * cosB, centerY + innerRadius * sinB, colorB);
        vertex(vertices, matrix, centerX + outerRadius * cosB, centerY + outerRadius * sinB, colorB);
        vertex(vertices, matrix, centerX + outerRadius * cosA, centerY + outerRadius * sinA, colorA);
    }

    private static void vertex(final VertexConsumer vertices, final Matrix4f matrix,
                               final double x, final double y, final int argb) {
        float alpha = ((argb >> 24) & 0xFF) / 255f;
        float red = ((argb >> 16) & 0xFF) / 255f;
        float green = ((argb >> 8) & 0xFF) / 255f;
        float blue = (argb & 0xFF) / 255f;
        vertices.addVertex(matrix, (float) x, (float) y, 0).setColor(red, green, blue, alpha);
    }

    private static void drawFloatingLabel(final GuiGraphics graphics, final WheelLayout layout,
                                          final int centerX, final int centerY, final int sector, final String label,
                                          final int leftBound, final int rightBound, final int textColor,
                                          final float labelGrow) {
        Font font = Minecraft.getInstance().font;
        double angle = Math.toRadians(layout.centerAngleDeg(sector));
        double anchorDistance = layout.outerRadius() + 4;
        double anchorX = centerX + Math.cos(angle) * anchorDistance;
        double anchorY = centerY + Math.sin(angle) * anchorDistance;

        int corridorWidth = Math.max(20, rightBound - leftBound);
        String text = label;
        if (font.width(text) > corridorWidth) {
            text = font.plainSubstrByWidth(text, corridorWidth - 6) + "…";
        }

        int textWidth = font.width(text);
        int textHeight = font.lineHeight;

        float scale = 1f + WheelAnim.LABEL_GROW * labelGrow;
        double scaledWidth = textWidth * scale;
        double scaledHeight = textHeight * scale;

        double left = anchorX >= centerX ? anchorX : anchorX - scaledWidth;
        double top = anchorY - scaledHeight / 2.0;

        left = Mth.clamp(left, (double) leftBound, rightBound - scaledWidth);
        top = Mth.clamp(top, centerY - layout.outerRadius() + 1.0, centerY + layout.outerRadius() + 8.0 - scaledHeight);

        boolean rightHalf = anchorX >= centerX;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(rightHalf ? left : left + scaledWidth, top + scaledHeight / 2.0, 0);
        pose.scale(scale, scale, 1);
        graphics.drawString(font, text, (int) (rightHalf ? 0 : -textWidth), (int) (-textHeight / 2.0), textColor, true);
        pose.popPose();
    }

    private static void drawSectorText(final GuiGraphics graphics, final WheelLayout layout,
                                       final int centerX, final int centerY,
                                       final int sector, final String label, final int textColor,
                                       final float geometryScale) {
        Font font = Minecraft.getInstance().font;

        double actualInner = layout.centerHoleRadius() + TEXT_PADDING;
        double actualOuter = layout.bandInnerRadius() - TEXT_PADDING;
        if (actualOuter <= actualInner) {
            return;
        }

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

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(anchorX, anchorY, 0);
        pose.scale(scale, scale, 1f);

        double y = -lines.size() * font.lineHeight / 2.0;
        for (String line : lines) {
            graphics.drawString(font, line, (int) Math.round(-font.width(line) / 2.0), (int) Math.round(y),
                    textColor, true);
            y += font.lineHeight;
        }

        pose.popPose();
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
                return List.of(text);
            }
            lines.add(line);
            end = start;
        }
        Collections.reverse(lines);
        return lines;
    }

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

    private static double breakPenalty(final String text, final int cutIndex) {
        if (cutIndex <= 0 || cutIndex >= text.length()) {
            return 0;
        }
        char before = text.charAt(cutIndex - 1);
        char after = text.charAt(cutIndex);
        return (before == ' ' || after == ' ') ? 0 : TEXT_BREAK_PENALTY;
    }
}
