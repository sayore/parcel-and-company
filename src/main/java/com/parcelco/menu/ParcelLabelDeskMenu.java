package com.parcelco.menu;

import com.parcelco.blockentity.ParcelLabelDeskBlockEntity;
import com.parcelco.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

public class ParcelLabelDeskMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final ParcelLabelDeskBlockEntity desk;

    public ParcelLabelDeskMenu(int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        this(containerId, playerInv, (ParcelLabelDeskBlockEntity) playerInv.player.level().getBlockEntity(buf.readBlockPos()));
    }

    public ParcelLabelDeskMenu(int containerId, Inventory playerInv, ParcelLabelDeskBlockEntity desk) {
        super(ModMenus.PARCEL_LABEL_DESK.get(), containerId);
        this.desk = desk;
        this.pos = desk != null ? desk.getBlockPos() : BlockPos.ZERO;

        if (desk != null) {
            // Slot 0: Work parcel slot (top left)
            addSlot(new SlotItemHandler(desk.getWorkSlot(), 0, 20, 32));
            // Slots 1..4: Packing slots (bottom section)
            for (int i = 0; i < 4; i++) {
                addSlot(new SlotItemHandler(desk.getPackSlots(), i, 20 + i * 20, 86));
            }
            // Slot 5: Packed output slot
            addSlot(new SlotItemHandler(desk.getOutputSlot(), 0, 146, 86));
        }

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv, col + row * 9 + 9, 18 + col * 18, 120 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, 18 + col * 18, 178));
        }
    }

    public BlockPos getPos() {
        return pos;
    }

    public ParcelLabelDeskBlockEntity getDesk() {
        return desk;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < 6) {
            if (!moveItemStackTo(stack, 6, this.slots.size(), true)) return ItemStack.EMPTY;
        } else {
            if (!moveItemStackTo(stack, 0, 5, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return desk == null || player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }
}
