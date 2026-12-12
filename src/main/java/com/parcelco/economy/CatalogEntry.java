package com.parcelco.economy;

import com.parcelco.logistics.ParcelSize;
import net.minecraft.resources.ResourceLocation;

public record CatalogEntry(
        String id,
        ResourceLocation itemId,
        int count,
        int buyPrice,
        int sellPrice,
        int dailyStock,
        int deliveryDays,
        String category,
        int minReputation,
        String seasonTag,
        ParcelSize parcelSize
) {
}
