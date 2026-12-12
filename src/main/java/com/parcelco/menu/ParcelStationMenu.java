package com.parcelco.menu;

import com.parcelco.blockentity.ParcelStationBlockEntity;
import com.parcelco.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

import java.util.ArrayList;
import java.util.List;

public class ParcelStationMenu extends AbstractContainerMenu {
    private final BlockPos stationPos;
    private final ParcelStationBlockEntity blockEntity;
    private final List<ToggleableSlot> sellSlots = new ArrayList<>();
    private final List<ToggleableSlot> inboxSlots = new ArrayList<>();
    private final List<ToggleableSlot> playerSlots = new ArrayList<>();

    public ParcelStationMenu(int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        this(containerId, playerInv, (ParcelStationBlockEntity) playerInv.player.level().getBlockEntity(buf.readBlockPos()));
    }

    public ParcelStationMenu(int containerId, Inventory playerInv, ParcelStationBlockEntity be) {
        super(ModMenus.PARCEL_STATION.get(), containerId);
        this.blockEntity = be;
        this.stationPos = be != null ? be.getBlockPos() : BlockPos.ZERO;

        if (be != null) {
            // Sell tray: 6 slots
            for (int i = 0; i < ParcelStationBlockEntity.SELL_SLOTS; i++) {
                ToggleableSlot slot = new ToggleableSlot(be.getSellTray(), i, 24 + i * 20, 62);
                sellSlots.add(slot);
                addSlot(slot);
            }
            // Incoming buffer: 18 slots (2 rows of 9)
            int activeIncoming = be.getActiveIncomingSlots();
            for (int i = 0; i < activeIncoming; i++) {
                int col = i % 9;
                int row = i / 9;
                ToggleableSlot slot = new ToggleableSlot(be.getIncoming(), i, 18 + col * 18, 46 + row * 18);
                inboxSlots.add(slot);
                addSlot(slot);
            }
            // Outgoing dispatch slot
            ToggleableSlot outSlot = new ToggleableSlot(be.getOutgoing(), 0, 210, 56);
            inboxSlots.add(outSlot);
            addSlot(outSlot);
        }

        // Player inventory (3 rows + hotbar)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                ToggleableSlot slot = new ToggleableSlot(playerInv, col + row * 9 + 9, 18 + col * 18, 126 + row * 18);
                playerSlots.add(slot);
                addSlot(slot);
            }
        }
        for (int col = 0; col < 9; col++) {
            ToggleableSlot slot = new ToggleableSlot(playerInv, col, 18 + col * 18, 184);
            playerSlots.add(slot);
            addSlot(slot);
        }

        setActiveTab(0);
    }

    public BlockPos getStationPos() {
        return stationPos;
    }

    public ParcelStationBlockEntity getBlockEntity() {
        return blockEntity;
    }

    /**
     * 0 = Catalog, 1 = Sell, 2 = Inbox/Contracts, 3 = Station/Network
     */
    public void setActiveTab(int tab) {
        boolean showSell = tab == 1;
        boolean showInbox = tab == 2;
        boolean showPlayer = showSell || showInbox;
        for (ToggleableSlot s : sellSlots) s.setVisible(showSell);
        for (ToggleableSlot s : inboxSlots) s.setVisible(showInbox);
        for (ToggleableSlot s : playerSlots) s.setVisible(showPlayer);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int containerSlots = sellSlots.size() + inboxSlots.size();
        if (index < containerSlots) {
            if (!moveItemStackTo(stack, containerSlots, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!moveItemStackTo(stack, 0, sellSlots.size(), false)) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return blockEntity == null || player.distanceToSqr(stationPos.getX() + 0.5, stationPos.getY() + 0.5, stationPos.getZ() + 0.5) <= 64.0;
    }

    public static final class ToggleableSlot extends SlotItemHandler {
        private boolean visible = true;

        public ToggleableSlot(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        public ToggleableSlot(Inventory inv, int index, int x, int y) {
            super(new net.neoforged.neoforge.items.wrapper.PlayerInvWrapper(inv), index, x, y);
        }

        public void setVisible(boolean visible) {
            this.visible = visible;
        }

        @Override
        public boolean isActive() {
            return visible;
        }
    }
}
