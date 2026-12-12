package com.parcelco.blockentity;

import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.logistics.ParcelStage;
import com.parcelco.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.Locale;

public class ParcelScaleBlockEntity extends BlockEntity {
    public static final int WEIGH_TICKS = 20;

    private int progress = 0;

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
            progress = 0;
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
            if (ParcelItem.getData(stack).stage() != ParcelStage.UNPROCESSED) return stack;
            return slot.insertItem(0, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int s, int amount, boolean simulate) {
            ItemStack cur = slot.getStackInSlot(0);
            if (cur.isEmpty() || ParcelItem.getData(cur).stage() == ParcelStage.UNPROCESSED) {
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
            return stack.getItem() instanceof ParcelItem && ParcelItem.getData(stack).stage() == ParcelStage.UNPROCESSED;
        }
    };

    public ParcelScaleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PARCEL_SCALE.get(), pos, state);
    }

    public IItemHandler getItemHandler() {
        return automationHandler;
    }

    public ItemStack getParcel() {
        return slot.getStackInSlot(0);
    }

    public int getProgress() {
        return progress;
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

    public int getComparatorSignal() {
        ItemStack cur = getParcel();
        if (cur.isEmpty()) return 0;
        ParcelData data = ParcelItem.getData(cur);
        if (data.stage() == ParcelStage.UNPROCESSED) return 1;
        return data.weightComparatorSignal();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ParcelScaleBlockEntity be) {
        ItemStack cur = be.getParcel();
        if (cur.isEmpty()) {
            be.progress = 0;
            return;
        }
        ParcelData data = ParcelItem.getData(cur);
        if (data.stage() == ParcelStage.UNPROCESSED) {
            be.progress++;
            if (be.progress >= WEIGH_TICKS) {
                ParcelData weighed = data.withStage(ParcelStage.WEIGHED);
                ParcelItem.setData(cur, weighed);
                be.progress = WEIGH_TICKS;
                be.sync();
                level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.55f, 1.4f);

                String kg = String.format(Locale.ROOT, "%.2f kg", weighed.weightGrams() / 1000.0);
                Component msg = Component.translatable("parcelco.msg.weighed", weighed.trackingId(), kg, Component.translatable(weighed.weightClassKey()))
                        .withStyle(ChatFormatting.GOLD);
                for (Player p : level.getEntitiesOfClass(Player.class, new AABB(pos).inflate(6.0))) {
                    p.displayClientMessage(msg, true);
                }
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
        tag.putInt("Progress", progress);
        tag.put("Slot", slot.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        progress = tag.getInt("Progress");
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
