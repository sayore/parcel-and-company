package com.parcelco.registry;

import com.parcelco.ParcelCoMod;
import com.parcelco.blockentity.ParcelLabelDeskBlockEntity;
import com.parcelco.blockentity.ParcelPalletBlockEntity;
import com.parcelco.blockentity.ParcelPcBlockEntity;
import com.parcelco.blockentity.ParcelPileBlockEntity;
import com.parcelco.blockentity.ParcelScaleBlockEntity;
import com.parcelco.blockentity.ParcelStampPressBlockEntity;
import com.parcelco.blockentity.ParcelStationBlockEntity;
import com.parcelco.blockentity.ParcelWorkstationBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ParcelCoMod.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ParcelStationBlockEntity>> PARCEL_STATION =
            BLOCK_ENTITIES.register("parcel_station", () -> BlockEntityType.Builder.of(
                    ParcelStationBlockEntity::new,
                    ModBlocks.PARCEL_SHELTER.get(),
                    ModBlocks.POST_OFFICE_DESK.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ParcelPileBlockEntity>> PARCEL_PILE =
            BLOCK_ENTITIES.register("parcel_pile", () -> BlockEntityType.Builder.of(
                    ParcelPileBlockEntity::new,
                    ModBlocks.PARCEL_PILE.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ParcelPalletBlockEntity>> PARCEL_PALLET =
            BLOCK_ENTITIES.register("parcel_pallet", () -> BlockEntityType.Builder.of(
                    ParcelPalletBlockEntity::new,
                    ModBlocks.PARCEL_PALLET.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ParcelScaleBlockEntity>> PARCEL_SCALE =
            BLOCK_ENTITIES.register("parcel_scale", () -> BlockEntityType.Builder.of(
                    ParcelScaleBlockEntity::new,
                    ModBlocks.PARCEL_SCALE.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ParcelLabelDeskBlockEntity>> PARCEL_LABEL_DESK =
            BLOCK_ENTITIES.register("parcel_label_desk", () -> BlockEntityType.Builder.of(
                    ParcelLabelDeskBlockEntity::new,
                    ModBlocks.PARCEL_LABEL_DESK.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ParcelStampPressBlockEntity>> PARCEL_STAMP_PRESS =
            BLOCK_ENTITIES.register("parcel_stamp_press", () -> BlockEntityType.Builder.of(
                    ParcelStampPressBlockEntity::new,
                    ModBlocks.PARCEL_STAMP_PRESS.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ParcelPcBlockEntity>> PARCEL_PC =
            BLOCK_ENTITIES.register("parcel_pc", () -> BlockEntityType.Builder.of(
                    ParcelPcBlockEntity::new,
                    ModBlocks.PARCEL_PC.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ParcelWorkstationBlockEntity>> PARCEL_WORKSTATION =
            BLOCK_ENTITIES.register("parcel_workstation", () -> BlockEntityType.Builder.of(
                    ParcelWorkstationBlockEntity::new, ModBlocks.REPAIR_STATION.get(), ModBlocks.LABEL_MACHINE.get()
            ).build(null));

    private ModBlockEntities() {
    }
}
