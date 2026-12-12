package com.parcelco.logistics;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public enum ParcelZone implements StringRepresentable {
    LINDENBROOK("lindenbrook", "LIN", 0x4FA866),
    HARBORWARD("harborward", "HAR", 0x3E86B8),
    HIGHPEAK("highpeak", "HGP", 0x8B6BB8),
    MILLVALE("millvale", "MIL", 0xD19436);

    public static final Codec<ParcelZone> CODEC = StringRepresentable.fromEnum(ParcelZone::values);

    private final String serializedName;
    private final String code;
    private final int colorRgb;

    ParcelZone(String serializedName, String code, int colorRgb) {
        this.serializedName = serializedName;
        this.code = code;
        this.colorRgb = colorRgb;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }

    public String code() {
        return code;
    }

    public int colorRgb() {
        return colorRgb;
    }

    public String translationKey() {
        return "parcelco.zone." + serializedName;
    }

    public ParcelZone next() {
        ParcelZone[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public static ParcelZone byName(String name) {
        if (name == null) {
            return LINDENBROOK;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        for (ParcelZone zone : values()) {
            if (zone.serializedName.equals(lower) || zone.code.equalsIgnoreCase(lower)) {
                return zone;
            }
        }
        return LINDENBROOK;
    }
}
