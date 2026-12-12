package com.parcelco.blockentity;

import com.parcelco.item.ParcelItem;
import com.parcelco.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class ParcelWorkstationBlockEntity extends BlockEntity {
    private ItemStack parcel = ItemStack.EMPTY;

    public ParcelWorkstationBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PARCEL_WORKSTATION.get(), pos, state);
    }

    public ItemStack parcel() {
        return parcel;
    }

    public boolean insert(ItemStack stack) {
        if (!parcel.isEmpty() || stack.isEmpty() || !(stack.getItem() instanceof ParcelItem)) return false;
        parcel = stack.copyWithCount(1);
        sync();
        return true;
    }

    public ItemStack take() {
        ItemStack result = parcel;
        parcel = ItemStack.EMPTY;
        sync();
        return result;
    }

    public void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider access) {
        super.saveAdditional(tag, access);
        if (!parcel.isEmpty()) tag.put("Parcel", parcel.save(access));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider access) {
        super.loadAdditional(tag, access);
        parcel = ItemStack.parseOptional(access, tag.getCompound("Parcel"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider access) {
        return saveWithoutMetadata(access);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
