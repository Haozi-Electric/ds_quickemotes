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
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class WheelRenderer {
    public static final int COLOR_BACKGROUND = 0x80101010;

    public static final int COLOR_BACKGROUND_ACTIVE = 0xB00A0A0A;

    public static final int COLOR_CANCEL_TINT = 0x20FFFFFF;

    public static final int COLOR_SECTOR_GRADIENT_LIGHT = 0x80262626;
    public static final int COLOR_SECTOR_GRADIENT_DARK = 0x800C0C0C;

    public static final int COLOR_SECTOR_ACTIVE_FLOATING = 0x90040404;

    public static final int COLOR_HIGHLIGHT = 0xFF00B2FF;

    public static final int COLOR_CANCEL = 0xFFCE3535;

    public static final int COLOR_INDICATOR = 0xFFFFD84D;

    public static final int COLOR_INDICATOR_PARTIAL = 0xFFFF9800;

    public static final int COLOR_INDICATOR_FORCED = 0xFFFF3B30;

    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final float TEXT_MIN_SCALE = 0.4f;
    private static final float TEXT_MAX_SCALE = 1.2f;

    private static final float TEXT_COMFORT_SCALE = 0.9f;
    private static final int TEXT_MAX_LINES = 3;

    private static final double TEXT_BREAK_PENALTY = 8;

    private static final double TEXT_PADDING = 6;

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

        for (int sector = 1; sector < layout.sectorCount(); sector++) {
            float intensity = slots.size() > sector ? slots.get(sector).indicatorIntensity() : 0f;
            double startDeg = layout.startAngleDeg(sector);
            double endDeg = layout.endAngleDeg(sector);

            if (labelStyle == QuickEmotesConfig.LabelStyle.FLOATING) {
                int light = FastColor.ARGB32.lerp(intensity, COLOR_SECTOR_GRADIENT_LIGHT, COLOR_SECTOR_ACTIVE_FLOATING);
                int dark = FastColor.ARGB32.lerp(intensity, COLOR_SECTOR_GRADIENT_DARK, COLOR_SECTOR_ACTIVE_FLOATING);
                emitGradientAnnulus(vertices, matrix, centerX, centerY, layout.centerHoleRadius(), layout.outerRadius(),
                        startDeg, endDeg, WheelAnim.mulAlpha(light, alpha), WheelAnim.mulAlpha(dark, alpha));
            } else {
                int background = FastColor.ARGB32.lerp(intensity, COLOR_BACKGROUND, COLOR_BACKGROUND_ACTIVE);
                emitAnnulus(vertices, matrix, centerX, centerY, layout.centerHoleRadius(), layout.outerRadius(),
                        startDeg, endDeg, WheelAnim.mulAlpha(background, alpha));
            }
        }

        emitAnnulus(vertices, matrix, centerX, centerY, layout.centerHoleRadius(), layout.outerRadius(),
                layout.startAngleDeg(WheelLayout.CANCEL_SECTOR), layout.endAngleDeg(WheelLayout.CANCEL_SECTOR),
                WheelAnim.mulAlpha(COLOR_BACKGROUND, alpha));

        emitAnnulus(vertices, matrix, centerX, centerY, layout.centerHoleRadius(), layout.outerRadius(),
                layout.startAngleDeg(WheelLayout.CANCEL_SECTOR), layout.endAngleDeg(WheelLayout.CANCEL_SECTOR),
                WheelAnim.mulAlpha(COLOR_CANCEL_TINT, alpha));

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

    private static void emitGradientAnnulus(final VertexConsumer vertices, final Matrix4f matrix,
                                            final int centerX, final int centerY,
                                            final double innerRadius, final double outerRadius,
                                            final double startDeg, final double endDeg,
                                            final int fromArgb, final int toArgb) {
        double span = endDeg - startDeg;
        int steps = Math.max(1, (int) Math.ceil(span / 4.0));
        double step = Math.toRadians(span / steps);
        double angle = Math.toRadians(startDeg);

        for (int i = 0; i < steps; i++) {
            double next = angle + step;
            float tA = i / (float) steps;
            float tB = (i + 1) / (float) steps;
            emitQuad(vertices, matrix, centerX, centerY, innerRadius, outerRadius,
                    (float) Math.cos(angle), (float) Math.sin(angle),
                    (float) Math.cos(next), (float) Math.sin(next),
                    FastColor.ARGB32.lerp(tA, fromArgb, toArgb),
                    FastColor.ARGB32.lerp(tB, fromArgb, toArgb));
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
        double centerRad = Math.toRadians(layout.centerAngleDeg(sector));
        boolean flipped = Math.cos(centerRad) < 0;

        double innerRadius = layout.centerHoleRadius() + TEXT_PADDING;
        double outerRadius = layout.bandInnerRadius() - TEXT_PADDING;
        double available = outerRadius - innerRadius;
        if (available <= 0) {
            return;
        }

        float fitFactor = Math.max(geometryScale, 0.05f);
        double nominalInner = layout.centerHoleRadius() / fitFactor + TEXT_PADDING;
        double nominalOuter = layout.bandInnerRadius() / fitFactor - TEXT_PADDING;
        double nominalAvailable = nominalOuter - nominalInner;
        if (nominalAvailable <= 0) {
            return;
        }
        FittedText fitted = fitText(font, label, nominalAvailable, nominalInner, layout.sectorDegrees());
        List<String> lines = fitted.lines();
        float scale = fitted.scale() * fitFactor;
        double blockHeight = lines.size() * font.lineHeight * scale;

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(centerX, centerY, 0);
        pose.mulPose(new Quaternionf().rotationZ(flipped ? (float) (centerRad + Math.PI) : (float) centerRad));

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);

            if (font.width(line) * fitted.scale() > nominalAvailable + 1.0e-3) {
                String ellipsis = "…";
                int maxWidth = (int) Math.floor(nominalAvailable / fitted.scale()) - font.width(ellipsis);
                if (maxWidth > 0) {
                    line = font.plainSubstrByWidth(line, maxWidth) + ellipsis;
                }
            }

            double lineWidth = font.width(line) * scale;
            double halfGap = (available - lineWidth) / 2.0;

            double along = flipped ? -(outerRadius - halfGap) : innerRadius + halfGap;
            double across = -blockHeight / 2.0 + i * font.lineHeight * scale;

            pose.pushPose();
            pose.translate(along, across, 0);
            pose.scale(scale, scale, 1);
            graphics.drawString(font, line, 0, 0, textColor, true);
            pose.popPose();
        }

        pose.popPose();
    }

    private record FittedText(List<String> lines, float scale) { }

    private static FittedText fitText(final Font font, final String label, final double available,
                                      final double innerRadius, final double sectorDegrees) {
        FittedText best = null;

        boolean preferWrap = label.chars().anyMatch(Character::isWhitespace);

        for (int lineCount = 1; lineCount <= TEXT_MAX_LINES; lineCount++) {
            List<String> lines = splitBalanced(font, label, lineCount);
            if (lines.size() != lineCount) {
                break;
            }

            int widest = 1;
            for (String line : lines) {
                widest = Math.max(widest, font.width(line));
            }

            float scale = (float) Mth.clamp(available / widest, TEXT_MIN_SCALE, TEXT_MAX_SCALE);

            double chordDegrees = Math.min(sectorDegrees, 180.0);
            double chord = 2 * innerRadius * Math.sin(Math.toRadians(chordDegrees) / 2);
            if (lineCount * font.lineHeight * scale > chord) {
                continue;
            }

            if (best == null || scale > best.scale()) {
                best = new FittedText(lines, scale);
            }

            if (scale >= TEXT_MAX_SCALE) {
                break;
            }

            if ((!preferWrap || lineCount > 1) && scale >= TEXT_COMFORT_SCALE) {
                break;
            }
        }

        return best != null ? best : new FittedText(List.of(label), TEXT_MIN_SCALE);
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
