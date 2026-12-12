package com.parcelco.logistics;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public enum ParcelSize implements StringRepresentable {
    SMALL("small", 1, 0.38f, 0.28f, 0.38f),
    MEDIUM("medium", 2, 0.42f, 0.40f, 0.80f),
    LARGE("large", 4, 0.84f, 0.62f, 0.84f);

    public static final Codec<ParcelSize> CODEC = StringRepresentable.fromEnum(ParcelSize::values);

    private final String serializedName;
    private final int capacityCost;
    private final float width;
    private final float height;
    private final float depth;

    ParcelSize(String serializedName, int capacityCost, float width, float height, float depth) {
        this.serializedName = serializedName;
        this.capacityCost = capacityCost;
        this.width = width;
        this.height = height;
        this.depth = depth;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }

    public int capacityCost() {
        return capacityCost;
    }

    public float width() {
        return width;
    }

    public float height() {
        return height;
    }

    public float depth() {
        return depth;
    }

    public String translationKey() {
        return "parcelco.size." + serializedName;
    }

    public static ParcelSize byName(String name) {
        if (name == null) {
            return SMALL;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        for (ParcelSize size : values()) {
            if (size.serializedName.equals(lower) || size.name().equalsIgnoreCase(lower)) {
                return size;
            }
        }
        return SMALL;
    }

    public static ParcelSize fromItemCount(int totalItems, int stackCount) {
        if (stackCount >= 3 || totalItems > 96) {
            return LARGE;
        }
        if (stackCount >= 2 || totalItems > 24) {
            return MEDIUM;
        }
        return SMALL;
    }
}
