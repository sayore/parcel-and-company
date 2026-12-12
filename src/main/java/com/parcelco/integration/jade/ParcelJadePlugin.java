package com.parcelco.integration.jade;

import com.parcelco.ParcelCoMod;
import com.parcelco.block.ParcelLabelDeskBlock;
import com.parcelco.block.ParcelPalletBlock;
import com.parcelco.block.ParcelPileBlock;
import com.parcelco.block.ParcelScaleBlock;
import com.parcelco.block.ParcelShelterBlock;
import com.parcelco.block.ParcelStampPressBlock;
import com.parcelco.block.ParcelWorkstationBlock;
import com.parcelco.blockentity.ParcelLabelDeskBlockEntity;
import com.parcelco.blockentity.ParcelPalletBlockEntity;
import com.parcelco.blockentity.ParcelPileBlockEntity;
import com.parcelco.blockentity.ParcelScaleBlockEntity;
import com.parcelco.blockentity.ParcelStampPressBlockEntity;
import com.parcelco.blockentity.ParcelStationBlockEntity;
import com.parcelco.blockentity.ParcelWorkstationBlockEntity;
import com.parcelco.entity.ParcelCartEntity;
import com.parcelco.item.ParcelFlagIcons;
import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.logistics.ParcelSlotLayout;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

import java.util.List;

@WailaPlugin
public final class ParcelJadePlugin implements IWailaPlugin {
    private static final ResourceLocation DETAILS = ParcelCoMod.id("parcel_details");

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(BlockDetails.INSTANCE, ParcelPileBlock.class);
        registration.registerBlockComponent(BlockDetails.INSTANCE, ParcelPalletBlock.class);
        registration.registerBlockComponent(BlockDetails.INSTANCE, ParcelScaleBlock.class);
        registration.registerBlockComponent(BlockDetails.INSTANCE, ParcelStampPressBlock.class);
        registration.registerBlockComponent(BlockDetails.INSTANCE, ParcelLabelDeskBlock.class);
        registration.registerBlockComponent(BlockDetails.INSTANCE, ParcelShelterBlock.class);
        registration.registerBlockComponent(BlockDetails.INSTANCE, ParcelWorkstationBlock.class);
        registration.registerEntityComponent(CartDetails.INSTANCE, ParcelCartEntity.class);
    }

    private enum BlockDetails implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public ResourceLocation getUid() {
            return DETAILS;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            switch (accessor.getBlockEntity()) {
                case ParcelPileBlockEntity pile ->
                        addCargo(tooltip, pile.getParcels(), pile.getUsedCapacity(), ParcelSlotLayout.BLOCK_CAPACITY);
                case ParcelPalletBlockEntity pallet -> {
                    addCargo(tooltip, pallet.getParcels(), pallet.getUsedCapacity(), ParcelSlotLayout.BLOCK_CAPACITY);
                    if (pallet.getZoneFilter() != null) {
                        tooltip.add(Component.translatable("parcelco.jade.zone_filter",
                                Component.translatable(pallet.getZoneFilter().translationKey())));
                    }
                }
                case ParcelScaleBlockEntity scale -> addParcel(tooltip, scale.getParcel());
                case ParcelStampPressBlockEntity press -> addParcel(tooltip, press.getParcel());
                case ParcelWorkstationBlockEntity station -> addParcel(tooltip, station.parcel());
                case ParcelLabelDeskBlockEntity desk -> addParcel(tooltip, desk.getWorkSlot().getStackInSlot(0));
                case ParcelStationBlockEntity station -> tooltip.add(station.getDisplayName());
                case null, default -> { }
            }
        }
    }

    private enum CartDetails implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public ResourceLocation getUid() {
            return DETAILS;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            if (accessor.getEntity() instanceof ParcelCartEntity cart) {
                addCargo(tooltip, cart.getParcels(), cart.getUsedCapacity(), ParcelSlotLayout.CART_CAPACITY);
            }
        }
    }

    private static void addCargo(ITooltip tooltip, List<ItemStack> parcels, int used, int capacity) {
        tooltip.add(Component.translatable("parcelco.jade.cargo", used, capacity));
        if (!parcels.isEmpty()) {
            addParcel(tooltip, parcels.getLast());
        }
    }

    private static void addParcel(ITooltip tooltip, ItemStack stack) {
        if (stack.getItem() instanceof ParcelItem) {
            ParcelData data = ParcelItem.getData(stack);
            tooltip.add(Component.translatable(data.stage().translationKey()));
            if (ParcelFlagIcons.hasFlags(data)) {
                tooltip.add(ParcelFlagIcons.row(data));
            }
        }
    }
}
