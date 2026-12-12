package com.parcelco.registry;

import com.parcelco.ParcelCoMod;
import com.parcelco.logistics.ParcelData;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ParcelCoMod.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ParcelData>> PARCEL_DATA =
            DATA_COMPONENTS.registerComponentType("parcel_data", builder -> builder
                    .persistent(ParcelData.CODEC)
                    .networkSynchronized(ParcelData.STREAM_CODEC));

    private ModDataComponents() {
    }
}
