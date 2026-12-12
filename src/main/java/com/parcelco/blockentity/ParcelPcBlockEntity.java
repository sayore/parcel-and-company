package com.parcelco.blockentity;

import com.parcelco.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class ParcelPcBlockEntity extends BlockEntity {
    public ParcelPcBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PARCEL_PC.get(), pos, state);
    }
}
