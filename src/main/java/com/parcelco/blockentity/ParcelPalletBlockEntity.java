package com.parcelco.blockentity;

import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.logistics.ParcelSize;
import com.parcelco.logistics.ParcelSlotLayout;
import com.parcelco.logistics.ParcelZone;
import com.parcelco.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ParcelPalletBlockEntity extends BlockEntity {
    private final List<ItemStack> parcels = new ArrayList<>();
    private ParcelZone zoneFilter = null; // null = accept any zone

    private final IItemHandler itemHandler = new IItemHandler() {
        @Override
        public int getSlots() {
            return 4;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot >= 0 && slot < parcels.size() ? parcels.get(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!canFit(stack)) {
                return stack;
            }
            if (!simulate) {
                parcels.add(stack.copyWithCount(1));
                sync();
            }
            if (stack.getCount() <= 1) {
                return ItemStack.EMPTY;
            }
            ItemStack rem = stack.copy();
            rem.shrink(1);
            return rem;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0 || slot < 0 || slot >= parcels.size()) {
                return ItemStack.EMPTY;
            }
            ItemStack out = parcels.get(slot).copy();
            if (!simulate) {
                parcels.remove(slot);
                sync();
            }
            return out;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return canFit(stack);
        }
    };

    public ParcelPalletBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PARCEL_PALLET.get(), pos, state);
    }

    public IItemHandler getItemHandler() {
        return itemHandler;
    }

    public List<ItemStack> getParcels() {
        return Collections.unmodifiableList(parcels);
    }

    public ParcelZone getZoneFilter() {
        return zoneFilter;
    }

    public ParcelZone cycleZoneFilter() {
        if (zoneFilter == null) {
            zoneFilter = ParcelZone.LINDENBROOK;
        } else if (zoneFilter == ParcelZone.MILLVALE) {
            zoneFilter = null;
        } else {
            zoneFilter = zoneFilter.next();
        }
        sync();
        return zoneFilter;
    }

    public int getUsedCapacity() {
        int sum = 0;
        for (ItemStack s : parcels) {
            sum += ParcelItem.getData(s).size().capacityCost();
        }
        return sum;
    }

    public boolean canFit(ItemStack stack) {
        if (!(stack.getItem() instanceof ParcelItem) || stack.isEmpty()) {
            return false;
        }
        ParcelData data = ParcelItem.getData(stack);
        if (zoneFilter != null && data.zone() != zoneFilter) {
            return false;
        }
        return getUsedCapacity() + data.size().capacityCost() <= ParcelSlotLayout.BLOCK_CAPACITY;
    }

    public boolean tryAddParcel(ItemStack stack) {
        if (!canFit(stack)) {
            return false;
        }
        parcels.add(stack.copyWithCount(1));
        sync();
        return true;
    }

    public ItemStack popLastParcel() {
        if (parcels.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack out = parcels.remove(parcels.size() - 1);
        sync();
        return out;
    }

    public int getComparatorSignal() {
        return Math.min(15, (getUsedCapacity() * 15) / ParcelSlotLayout.BLOCK_CAPACITY);
    }

    public void dropAll() {
        if (level == null || level.isClientSide) return;
        for (ItemStack s : parcels) {
            if (!s.isEmpty()) {
                Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.3, worldPosition.getZ() + 0.5, s);
            }
        }
        parcels.clear();
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (zoneFilter != null) {
            tag.putString("ZoneFilter", zoneFilter.getSerializedName());
        }
        ListTag list = new ListTag();
        for (ItemStack s : parcels) {
            if (!s.isEmpty()) {
                list.add(s.save(registries));
            }
        }
        tag.put("Parcels", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        zoneFilter = tag.contains("ZoneFilter") ? ParcelZone.byName(tag.getString("ZoneFilter")) : null;
        parcels.clear();
        ListTag list = tag.getList("Parcels", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            ItemStack s = ItemStack.parseOptional(registries, list.getCompound(i));
            if (!s.isEmpty()) {
                parcels.add(s);
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
