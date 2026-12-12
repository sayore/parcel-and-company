package com.parcelco.blockentity;

import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.logistics.ParcelSize;
import com.parcelco.logistics.ParcelSlotLayout;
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

public class ParcelPileBlockEntity extends BlockEntity {
    private final List<ItemStack> parcels = new ArrayList<>();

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
            if (!(stack.getItem() instanceof ParcelItem) || stack.isEmpty()) {
                return stack;
            }
            if (!canFit(stack)) {
                return stack;
            }
            if (!simulate) {
                ItemStack copy = stack.copyWithCount(1);
                parcels.add(copy);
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
            ItemStack existing = parcels.get(slot);
            if (existing.isEmpty()) {
                return ItemStack.EMPTY;
            }
            ItemStack out = existing.copy();
            if (!simulate) {
                parcels.remove(slot);
                sync();
                if (parcels.isEmpty() && level != null && !level.isClientSide) {
                    level.removeBlock(worldPosition, false);
                }
            }
            return out;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof ParcelItem && canFit(stack);
        }
    };

    public ParcelPileBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PARCEL_PILE.get(), pos, state);
    }

    public IItemHandler getItemHandler() {
        return itemHandler;
    }

    public List<ItemStack> getParcels() {
        return Collections.unmodifiableList(parcels);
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
        ParcelSize size = ParcelItem.getData(stack).size();
        return getUsedCapacity() + size.capacityCost() <= ParcelSlotLayout.BLOCK_CAPACITY;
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

    public boolean isEmpty() {
        return parcels.isEmpty();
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
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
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
