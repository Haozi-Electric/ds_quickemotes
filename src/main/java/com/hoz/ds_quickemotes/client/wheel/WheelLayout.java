package com.hoz.ds_quickemotes.client.wheel;

import net.minecraft.util.Mth;

public final class WheelLayout {
    public static final int CANCEL_SECTOR = 0;
    public static final int MAX_SECTORS = 10;

    private static final double CENTER_HOLE_RATIO = 34.0 / 110.0;

    private static final double BAND_WIDTH_RATIO = 2.3 / 110.0;

    private static final double FLOATING_RING_WIDTH_RATIO = 0.30;

    private final double radius;
    private final int sectorCount;
    private final boolean narrowRing;

    public WheelLayout(final double radius, final int sectorCount) {
        this(radius, sectorCount, false);
    }

    public WheelLayout(final double radius, final int sectorCount, final boolean narrowRing) {
        this.radius = radius;
        this.sectorCount = Mth.clamp(sectorCount, 1, MAX_SECTORS);
        this.narrowRing = narrowRing;
    }

    public double radius() {
        return radius;
    }

    public int sectorCount() {
        return sectorCount;
    }

    public double centerHoleRadius() {
        return radius * CENTER_HOLE_RATIO;
    }

    public double outerRadius() {
        return narrowRing ? centerHoleRadius() + radius * FLOATING_RING_WIDTH_RATIO : radius;
    }

    public double bandWidth() {
        return radius * BAND_WIDTH_RATIO;
    }

    public double bandInnerRadius() {
        return outerRadius() - bandWidth();
    }

    public double sectorDegrees() {
        return 360.0 / sectorCount;
    }

    public double centerAngleDeg(final int sector) {
        return sector * sectorDegrees();
    }

    public double startAngleDeg(final int sector) {
        return (sector - 0.5) * sectorDegrees();
    }

    public double endAngleDeg(final int sector) {
        return (sector + 0.5) * sectorDegrees();
    }

    public int sectorAt(final double dx, final double dy) {
        double distSq = dx * dx + dy * dy;
        double hole = centerHoleRadius();
        double outer = outerRadius();
        if (distSq < hole * hole || distSq > outer * outer) {
            return -1;
        }
        double degrees = Math.toDegrees(Math.atan2(dy, dx));
        return Math.floorMod((int) Math.round(degrees / sectorDegrees()), sectorCount);
    }
}
