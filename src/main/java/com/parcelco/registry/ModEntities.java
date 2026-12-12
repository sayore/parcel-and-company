package com.parcelco.registry;

import com.parcelco.ParcelCoMod;
import com.parcelco.entity.ParcelCartEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ParcelCoMod.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<ParcelCartEntity>> PARCEL_CART =
            ENTITIES.register("parcel_cart", () -> EntityType.Builder.<ParcelCartEntity>of(ParcelCartEntity::new, MobCategory.MISC)
                    .sized(1.15f, 0.95f)
                    .clientTrackingRange(10)
                    .updateInterval(3)
                    .build(ParcelCoMod.id("parcel_cart").toString()));

    private ModEntities() {
    }
}
