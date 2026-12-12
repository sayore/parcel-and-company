package com.parcelco.blockentity;

import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.logistics.ParcelStage;
import com.parcelco.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

public class ParcelStampPressBlockEntity extends BlockEntity {
    private int stampAnimTicks = 0;
    private int autoStampTicks = 0;

    private final ItemStackHandler slot = new ItemStackHandler(1) {
        @Override
        public int getSlotLimit(int slotIndex) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slotIndex, ItemStack stack) {
            return stack.getItem() instanceof ParcelItem;
        }

        @Override
        protected void onContentsChanged(int slotIndex) {
            autoStampTicks = 0;
            sync();
        }
    };

    private final IItemHandler automationHandler = new IItemHandler() {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int s) {
            return slot.getStackInSlot(0);
        }

        @Override
        public ItemStack insertItem(int s, ItemStack stack, boolean simulate) {
            if (!(stack.getItem() instanceof ParcelItem)) return stack;
            ParcelStage st = ParcelItem.getData(stack).stage();
            if (st != ParcelStage.LABELED && st != ParcelStage.WEIGHED) return stack;
            return slot.insertItem(0, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int s, int amount, boolean simulate) {
            ItemStack cur = slot.getStackInSlot(0);
            if (cur.isEmpty() || ParcelItem.getData(cur).stage() != ParcelStage.STAMPED) {
                return ItemStack.EMPTY;
            }
            return slot.extractItem(0, amount, simulate);
        }

        @Override
        public int getSlotLimit(int s) {
            return 1;
        }

        @Override
        public boolean isItemValid(int s, ItemStack stack) {
            if (!(stack.getItem() instanceof ParcelItem)) return false;
            ParcelStage st = ParcelItem.getData(stack).stage();
            return st == ParcelStage.LABELED || st == ParcelStage.WEIGHED;
        }
    };

    public ParcelStampPressBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PARCEL_STAMP_PRESS.get(), pos, state);
    }

    public IItemHandler getItemHandler() {
        return automationHandler;
    }

    public ItemStack getParcel() {
        return slot.getStackInSlot(0);
    }

    public int getStampAnimTicks() {
        return stampAnimTicks;
    }

    public boolean tryPlaceParcel(ItemStack stack) {
        if (!(stack.getItem() instanceof ParcelItem) || !slot.getStackInSlot(0).isEmpty()) {
            return false;
        }
        slot.setStackInSlot(0, stack.copyWithCount(1));
        return true;
    }

    public ItemStack takeParcel() {
        ItemStack cur = slot.getStackInSlot(0);
        if (cur.isEmpty()) return ItemStack.EMPTY;
        slot.setStackInSlot(0, ItemStack.EMPTY);
        return cur;
    }

    public boolean triggerStamp() {
        ItemStack cur = getParcel();
        if (cur.isEmpty()) return false;
        ParcelData data = ParcelItem.getData(cur);
        if (data.stage() != ParcelStage.LABELED && data.stage() != ParcelStage.WEIGHED) {
            return false;
        }
        ParcelItem.setData(cur, data.withStage(ParcelStage.STAMPED));
        stampAnimTicks = 12;
        autoStampTicks = 0;
        sync();
        if (level != null && !level.isClientSide) {
            level.playSound(null, worldPosition, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.35f, 1.8f);
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.CRIT, worldPosition.getX() + 0.5, worldPosition.getY() + 0.55, worldPosition.getZ() + 0.5, 8, 0.15, 0.1, 0.15, 0.03);
            }
        }
        return true;
    }

    public int getComparatorSignal() {
        ItemStack cur = getParcel();
        if (cur.isEmpty()) return 0;
        return ParcelItem.getData(cur).stage() == ParcelStage.STAMPED ? 15 : 4;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, ParcelStampPressBlockEntity be) {
        if (be.stampAnimTicks > 0) {
            be.stampAnimTicks--;
        }
        if (level.isClientSide) {
            return;
        }
        ItemStack cur = be.getParcel();
        if (!cur.isEmpty() && ParcelItem.getData(cur).stage() == ParcelStage.LABELED) {
            be.autoStampTicks++;
            if (be.autoStampTicks >= 25) {
                be.triggerStamp();
            }
        }
    }

    public void dropAll() {
        if (level == null || level.isClientSide) return;
        ItemStack s = slot.getStackInSlot(0);
        if (!s.isEmpty()) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, s);
            slot.setStackInSlot(0, ItemStack.EMPTY);
        }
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
        tag.putInt("StampAnim", stampAnimTicks);
        tag.put("Slot", slot.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stampAnimTicks = tag.getInt("StampAnim");
        if (tag.contains("Slot")) slot.deserializeNBT(registries, tag.getCompound("Slot"));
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
