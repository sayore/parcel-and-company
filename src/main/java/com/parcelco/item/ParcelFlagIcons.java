package com.parcelco.item;

import com.parcelco.ParcelCoMod;
import com.parcelco.logistics.ParcelData;
import net.minecraft.network.chat.Component;

public final class ParcelFlagIcons {
    private ParcelFlagIcons() {
    }

    public static boolean hasFlags(ParcelData parcel) {
        return parcel.fragile() || parcel.chilled() || parcel.priority() || parcel.damaged();
    }

    public static Component row(ParcelData parcel) {
        StringBuilder icons = new StringBuilder(4);
        if (parcel.fragile()) icons.append('\uE000');
        if (parcel.chilled()) icons.append('\uE001');
        if (parcel.priority()) icons.append('\uE002');
        if (parcel.damaged()) icons.append('\uE003');
        return Component.literal(icons.toString()).withStyle(style -> style.withFont(ParcelCoMod.id("parcel_flags")));
    }
}
