package com.parcelco.blockentity;

import com.parcelco.item.ParcelItem;
import com.parcelco.block.ParcelPileBlock;
import com.parcelco.logistics.LoadingSlots;
import com.parcelco.logistics.ParcelSize;
import com.parcelco.logistics.ParcelSlotLayout;
import com.parcelco.registry.ModBlockEntities;
import com.parcelco.registry.ModBlocks;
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
import java.util.Optional;
import java.util.List;

public class ParcelPileBlockEntity extends BlockEntity {
    private record Entry(ItemStack stack, LoadingSlots slot) {
    }

    public record Position(int index, ParcelSize size, float x, float z, boolean turned) {
    }

    private final List<Entry> parcels = new ArrayList<>();

    private final IItemHandler itemHandler = new IItemHandler() {
        @Override
        public int getSlots() {
            return 4;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot >= 0 && slot < parcels.size() ? parcels.get(slot).stack() : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!(stack.getItem() instanceof ParcelItem) || stack.isEmpty()) {
                return stack;
            }
            if (simulate ? !canFit(stack) : !tryAddParcel(stack)) return stack;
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
            ItemStack existing = parcels.get(slot).stack();
            if (existing.isEmpty()) {
                return ItemStack.EMPTY;
            }
            ItemStack out = existing.copy();
            if (!simulate) {
                removeForDispatch(slot);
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
        return parcels.stream().map(Entry::stack).toList();
    }

    public List<Position> getPositions() {
        var sizes = parcels.stream().map(entry -> ParcelItem.getData(entry.stack()).size()).toList();
        if (hasFixedPositions()) {
            List<Position> result = new ArrayList<>();
            for (int i = 0; i < parcels.size(); i++) {
                LoadingSlots slot = parcels.get(i).slot();
                result.add(new Position(i, sizes.get(i), slot.x(), slot.z(), slot.turned()));
            }
            return result;
        }
        return ParcelSlotLayout.layoutBlock(sizes, 0).stream()
                .map(p -> new Position(p.index(), p.size(), p.centerX(), p.centerZ(), false)).toList();
    }

    private boolean hasFixedPositions() {
        return !parcels.isEmpty() && parcels.stream().allMatch(entry -> entry.slot() != null);
    }

    private boolean useLoadingSlots() {
        return hasFixedPositions() || (parcels.isEmpty() && level != null
                && level.getBlockState(worldPosition.below()).is(ModBlocks.DISPATCH_FLOOR.get()));
    }

    private Optional<LoadingSlots> findLoadingSlot(ParcelSize size, double x, double z) {
        int occupied = 0;
        for (Entry entry : parcels) occupied |= entry.slot().mask();
        return LoadingSlots.find(size, occupied, x, z);
    }

    public int getUsedCapacity() {
        return parcels.stream().mapToInt(entry -> ParcelItem.getData(entry.stack()).size().capacityCost()).sum();
    }

    public boolean canFit(ItemStack stack) {
        if (!(stack.getItem() instanceof ParcelItem) || stack.isEmpty()) return false;
        ParcelSize size = ParcelItem.getData(stack).size();
        return useLoadingSlots() ? findLoadingSlot(size, 0.5, 0.5).isPresent()
                : getUsedCapacity() + size.capacityCost() <= ParcelSlotLayout.BLOCK_CAPACITY;
    }

    public boolean tryAddParcel(ItemStack stack) {
        return tryAddParcel(stack, 0.5, 0.5);
    }

    public boolean tryAddParcel(ItemStack stack, double x, double z) {
        if (!canFit(stack)) return false;
        LoadingSlots slot = null;
        if (useLoadingSlots()) {
            ParcelSize size = ParcelItem.getData(stack).size();
            slot = findLoadingSlot(size, x, z).orElseThrow();
            var shape = ParcelPileBlock.parcelShape(size, slot.x(), slot.z(), slot.turned())
                    .move(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
            if (level != null && !level.isUnobstructed(null, shape)) return false;
        }
        parcels.add(new Entry(stack.copyWithCount(1), slot));
        sync();
        return true;
    }

    public void removeForDispatch(int index) {
        parcels.remove(index);
        if (parcels.isEmpty() && level != null) {
            level.removeBlock(worldPosition, false);
        } else {
            sync();
        }
    }

    public ItemStack takeAt(double x, double z) {
        if (parcels.isEmpty()) return ItemStack.EMPTY;
        int index = parcels.size() - 1;
        if (hasFixedPositions()) {
            for (var position : getPositions()) {
                double width = position.turned() ? position.size().depth() : position.size().width();
                double depth = position.turned() ? position.size().width() : position.size().depth();
                if (Math.abs(x - position.x()) <= width / 2 + 0.0001 && Math.abs(z - position.z()) <= depth / 2 + 0.0001) {
                    index = position.index();
                    break;
                }
            }
        }
        ItemStack out = parcels.get(index).stack();
        removeForDispatch(index);
        return out;
    }

    public boolean isEmpty() {
        return parcels.isEmpty();
    }

    public void dropAll() {
        if (level == null || level.isClientSide) return;
        for (Entry entry : parcels) {
            ItemStack s = entry.stack();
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
        for (Entry entry : parcels) {
            CompoundTag stack = (CompoundTag) entry.stack().save(registries);
            if (entry.slot() != null) stack.putString("LoadingSlot", entry.slot().name());
            list.add(stack);
        }
        tag.put("Parcels", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        parcels.clear();
        ListTag list = tag.getList("Parcels", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag stack = list.getCompound(i);
            ItemStack item = ItemStack.parseOptional(registries, stack);
            if (!item.isEmpty()) {
                LoadingSlots slot = null;
                if (stack.contains("LoadingSlot")) {
                    try {
                        slot = LoadingSlots.valueOf(stack.getString("LoadingSlot"));
                    } catch (IllegalArgumentException ignored) {
                        // An unrecognized future slot still leaves the parcel available for pickup.
                    }
                }
                parcels.add(new Entry(item, slot));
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
