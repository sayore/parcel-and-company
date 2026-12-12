package com.parcelco.logistics;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public enum ParcelStage implements StringRepresentable {
    UNPROCESSED("unprocessed"),
    WEIGHED("weighed"),
    LABELED("labeled"),
    STAMPED("stamped"),
    READY_ORDER("ready_order"),
    OUTGOING_TRADE("outgoing_trade");

    public static final Codec<ParcelStage> CODEC = StringRepresentable.fromEnum(ParcelStage::values);

    private final String serializedName;

    ParcelStage(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }

    public String translationKey() {
        return "parcelco.stage." + serializedName;
    }

    public static ParcelStage byName(String name) {
        if (name == null) {
            return UNPROCESSED;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        for (ParcelStage stage : values()) {
            if (stage.serializedName.equals(lower)) {
                return stage;
            }
        }
        return UNPROCESSED;
    }
}
