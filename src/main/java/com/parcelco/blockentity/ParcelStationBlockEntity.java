package com.parcelco.blockentity;

import com.parcelco.economy.ParcelWorldData;
import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.logistics.ParcelSlotLayout;
import com.parcelco.menu.ParcelStationMenu;
import com.parcelco.registry.ModBlockEntities;
import com.parcelco.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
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

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class ParcelStationBlockEntity extends BlockEntity implements MenuProvider {
    public static final int INCOMING_SLOTS = 18;
    public static final int SELL_SLOTS = 6;

    private String stationId = "";
    private String displayName = "Paketunterstand";

    private final ItemStackHandler incoming = new ItemStackHandler(INCOMING_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            sync();
        }
    };

    private final ItemStackHandler sellTray = new ItemStackHandler(SELL_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private final ItemStackHandler outgoing = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof ParcelItem && ParcelItem.getData(stack).isReadyForDispatch();
        }

        @Override
        protected void onContentsChanged(int slot) {
            sync();
        }
    };

    private final IItemHandler automationHandler = new IItemHandler() {
        @Override
        public int getSlots() {
            return getActiveIncomingSlots() + 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            int active = getActiveIncomingSlots();
            if (slot < active) {
                return incoming.getStackInSlot(slot);
            }
            return outgoing.getStackInSlot(0);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            int active = getActiveIncomingSlots();
            if (slot == active) {
                return outgoing.insertItem(0, stack, simulate);
            }
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            int active = getActiveIncomingSlots();
            if (slot < active) {
                return incoming.extractItem(slot, amount, simulate);
            }
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == getActiveIncomingSlots() && outgoing.isItemValid(0, stack);
        }
    };

    public ParcelStationBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PARCEL_STATION.get(), pos, state);
    }

    public boolean isPostOffice() {
        return getBlockState().is(ModBlocks.POST_OFFICE_DESK.get());
    }

    public int getActiveIncomingSlots() {
        return isPostOffice() ? 18 : 9;
    }

    public String getStationId() {
        return stationId;
    }

    public void setStationInfo(String id, String name) {
        this.stationId = id;
        this.displayName = name;
        sync();
    }

    public String getStationDisplayName() {
        return displayName;
    }

    public ItemStackHandler getIncoming() {
        return incoming;
    }

    public ItemStackHandler getSellTray() {
        return sellTray;
    }

    public ItemStackHandler getOutgoing() {
        return outgoing;
    }

    public IItemHandler getAutomationHandler() {
        return automationHandler;
    }

    public boolean insertIncomingParcel(ItemStack parcelStack) {
        int limit = getActiveIncomingSlots();
        for (int i = 0; i < limit; i++) {
            if (incoming.getStackInSlot(i).isEmpty()) {
                incoming.setStackInSlot(i, parcelStack.copyWithCount(1));
                return true;
            }
        }
        return false;
    }

    public List<ItemStack> getVisibleDeckParcels() {
        List<ItemStack> list = new ArrayList<>();
        int remaining = ParcelSlotLayout.BLOCK_CAPACITY;
        for (int i = 0; i < getActiveIncomingSlots() && remaining > 0; i++) {
            ItemStack stack = incoming.getStackInSlot(i);
            if (!stack.isEmpty() && stack.getItem() instanceof ParcelItem) {
                int cost = ParcelItem.getData(stack).size().capacityCost();
                if (cost <= remaining) {
                    list.add(stack);
                    remaining -= cost;
                }
            }
        }
        return list;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ParcelStationBlockEntity be) {
        if (!(level instanceof ServerLevel sl) || sl.getGameTime() % 20 != 0) {
            return;
        }
        ParcelWorldData worldData = ParcelWorldData.get(sl.getServer());
        ParcelWorldData.StationRecord record = be.stationId.isEmpty()
                ? worldData.findStationAt(sl.dimension(), pos)
                : worldData.getStation(be.stationId);
        if (record == null) {
            return;
        }
        if (!record.stationId.equals(be.stationId) || !record.name.equals(be.displayName)) {
            be.setStationInfo(record.stationId, record.name);
        }
        // Flush any chunk-unloaded overflow buffer into incoming slots
        if (!record.pendingBuffer.isEmpty()) {
            Iterator<ParcelData> it = record.pendingBuffer.iterator();
            boolean changed = false;
            while (it.hasNext()) {
                ParcelData p = it.next();
                if (be.insertIncomingParcel(ParcelItem.of(p))) {
                    it.remove();
                    changed = true;
                } else {
                    break;
                }
            }
            if (changed) {
                worldData.setDirty();
            }
        }
    }

    public void dropAllContents() {
        if (level == null || level.isClientSide) return;
        dropHandler(incoming);
        dropHandler(sellTray);
        dropHandler(outgoing);
    }

    private void dropHandler(ItemStackHandler handler) {
        for (int i = 0; i < handler.getSlots(); i++) {
            ItemStack s = handler.getStackInSlot(i);
            if (!s.isEmpty()) {
                Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, s);
                handler.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.literal(displayName + (stationId.isEmpty() ? "" : " [" + stationId + "]"));
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new ParcelStationMenu(containerId, playerInv, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("StationId", stationId);
        tag.putString("StationName", displayName);
        tag.put("Incoming", incoming.serializeNBT(registries));
        tag.put("SellTray", sellTray.serializeNBT(registries));
        tag.put("Outgoing", outgoing.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stationId = tag.getString("StationId");
        displayName = tag.contains("StationName") ? tag.getString("StationName") : "Paketunterstand";
        if (tag.contains("Incoming")) incoming.deserializeNBT(registries, tag.getCompound("Incoming"));
        if (tag.contains("SellTray")) sellTray.deserializeNBT(registries, tag.getCompound("SellTray"));
        if (tag.contains("Outgoing")) outgoing.deserializeNBT(registries, tag.getCompound("Outgoing"));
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
