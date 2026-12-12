package com.parcelco.logistics;

import java.util.Optional;

public enum LoadingSlots {
    NORTH_WEST(ParcelSize.SMALL, 1, 0.27f, 0.27f, false),
    NORTH_EAST(ParcelSize.SMALL, 2, 0.73f, 0.27f, false),
    SOUTH_WEST(ParcelSize.SMALL, 4, 0.27f, 0.73f, false),
    SOUTH_EAST(ParcelSize.SMALL, 8, 0.73f, 0.73f, false),
    WEST(ParcelSize.MEDIUM, 5, 0.27f, 0.50f, false),
    EAST(ParcelSize.MEDIUM, 10, 0.73f, 0.50f, false),
    NORTH(ParcelSize.MEDIUM, 3, 0.50f, 0.27f, true),
    SOUTH(ParcelSize.MEDIUM, 12, 0.50f, 0.73f, true),
    CENTER(ParcelSize.LARGE, 15, 0.50f, 0.50f, false);

    private final ParcelSize size;
    private final int mask;
    private final float x;
    private final float z;
    private final boolean turned;

    LoadingSlots(ParcelSize size, int mask, float x, float z, boolean turned) {
        this.size = size;
        this.mask = mask;
        this.x = x;
        this.z = z;
        this.turned = turned;
    }

    public int mask() { return mask; }
    public float x() { return x; }
    public float z() { return z; }
    public boolean turned() { return turned; }

    public static Optional<LoadingSlots> find(ParcelSize size, int occupied, double clickX, double clickZ) {
        LoadingSlots chosen = null;
        double distance = Double.POSITIVE_INFINITY;
        for (var slot : values()) {
            if (slot.size != size || (slot.mask & occupied) != 0) continue;
            double dx = clickX - slot.x;
            double dz = clickZ - slot.z;
            double squared = dx * dx + dz * dz;
            if (squared < distance) {
                chosen = slot;
                distance = squared;
            }
        }
        return Optional.ofNullable(chosen);
    }
}
