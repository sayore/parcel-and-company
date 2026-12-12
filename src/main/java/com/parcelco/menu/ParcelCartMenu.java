package com.parcelco.menu;

import com.parcelco.entity.ParcelCartEntity;
import com.parcelco.registry.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public class ParcelCartMenu extends AbstractContainerMenu {
    private final int entityId;
    private final ParcelCartEntity cart;

    public ParcelCartMenu(int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        this(containerId, playerInv, resolveCart(playerInv, buf.readVarInt()));
    }

    public ParcelCartMenu(int containerId, Inventory playerInv, ParcelCartEntity cart) {
        super(ModMenus.PARCEL_CART.get(), containerId);
        this.cart = cart;
        this.entityId = cart != null ? cart.getId() : -1;
    }

    private static ParcelCartEntity resolveCart(Inventory inv, int id) {
        Entity e = inv.player.level().getEntity(id);
        return e instanceof ParcelCartEntity c ? c : null;
    }

    public int getEntityId() {
        return entityId;
    }

    public ParcelCartEntity getCart() {
        return cart;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return cart != null && cart.isAlive() && cart.distanceToSqr(player) <= 64.0;
    }
}
