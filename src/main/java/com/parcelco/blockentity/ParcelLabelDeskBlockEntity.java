package com.parcelco.blockentity;

import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.logistics.ParcelStage;
import com.parcelco.menu.ParcelLabelDeskMenu;
import com.parcelco.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

public class ParcelLabelDeskBlockEntity extends BlockEntity implements MenuProvider {
    private int autoLabelTicks = 0;

    private final ItemStackHandler workSlot = new ItemStackHandler(1) {
        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof ParcelItem;
        }

        @Override
        protected void onContentsChanged(int slot) {
            autoLabelTicks = 0;
            sync();
        }
    };

    private final ItemStackHandler packSlots = new ItemStackHandler(4) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private final ItemStackHandler outputSlot = new ItemStackHandler(1) {
        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private final IItemHandler automationHandler = new IItemHandler() {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return workSlot.getStackInSlot(0);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!(stack.getItem() instanceof ParcelItem)) return stack;
            if (ParcelItem.getData(stack).stage() != ParcelStage.WEIGHED) return stack;
            return workSlot.insertItem(0, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemStack cur = workSlot.getStackInSlot(0);
            if (cur.isEmpty() || ParcelItem.getData(cur).stage() != ParcelStage.LABELED) {
                return ItemStack.EMPTY;
            }
            return workSlot.extractItem(0, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof ParcelItem && ParcelItem.getData(stack).stage() == ParcelStage.WEIGHED;
        }
    };

    public ParcelLabelDeskBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PARCEL_LABEL_DESK.get(), pos, state);
    }

    public ItemStackHandler getWorkSlot() {
        return workSlot;
    }

    public ItemStackHandler getPackSlots() {
        return packSlots;
    }

    public ItemStackHandler getOutputSlot() {
        return outputSlot;
    }

    public IItemHandler getAutomationHandler() {
        return automationHandler;
    }

    public boolean tryInsertWorkParcel(ItemStack stack) {
        if (!(stack.getItem() instanceof ParcelItem) || !workSlot.getStackInSlot(0).isEmpty()) {
            return false;
        }
        workSlot.setStackInSlot(0, stack.copyWithCount(1));
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ParcelLabelDeskBlockEntity be) {
        ItemStack cur = be.workSlot.getStackInSlot(0);
        if (cur.isEmpty() || !(cur.getItem() instanceof ParcelItem)) {
            be.autoLabelTicks = 0;
            return;
        }
        ParcelData data = ParcelItem.getData(cur);
        // Passive Create automation: auto-label undamaged weighed parcels after 40 ticks
        if (data.stage() == ParcelStage.WEIGHED && !data.damaged()) {
            be.autoLabelTicks++;
            if (be.autoLabelTicks >= 40) {
                ParcelItem.setData(cur, data.withStage(ParcelStage.LABELED));
                be.autoLabelTicks = 0;
                be.sync();
                level.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 0.5f, 1.2f);
            }
        }
    }

    public void dropAll() {
        if (level == null || level.isClientSide) return;
        dropHandler(workSlot);
        dropHandler(packSlots);
        dropHandler(outputSlot);
    }

    private void dropHandler(ItemStackHandler h) {
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (!s.isEmpty()) {
                Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, s);
                h.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    public void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.parcelco.parcel_label_desk");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new ParcelLabelDeskMenu(containerId, playerInv, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Work", workSlot.serializeNBT(registries));
        tag.put("Pack", packSlots.serializeNBT(registries));
        tag.put("Out", outputSlot.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Work")) workSlot.deserializeNBT(registries, tag.getCompound("Work"));
        if (tag.contains("Pack")) packSlots.deserializeNBT(registries, tag.getCompound("Pack"));
        if (tag.contains("Out")) outputSlot.deserializeNBT(registries, tag.getCompound("Out"));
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
