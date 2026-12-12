package com.parcelco.registry;

import com.parcelco.ParcelCoMod;
import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.logistics.ParcelSize;
import com.parcelco.logistics.ParcelStage;
import com.parcelco.logistics.ParcelZone;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ParcelCoMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> PARCELCO_TAB =
            CREATIVE_TABS.register("parcelco_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.parcelco"))
                    .icon(() -> new ItemStack(ModItems.PARCEL_SHELTER.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.REPAIR_STATION.get());
                        output.accept(ModItems.LABEL_MACHINE.get());
                        output.accept(ModItems.DISPATCH_FLOOR.get());
                        output.accept(ModItems.PACKING_TAPE.get());
                        output.accept(ModItems.PARCEL_GUIDE.get());
                        output.accept(ModItems.PARCEL_SHELTER.get());
                        output.accept(ModItems.POST_OFFICE_DESK.get());
                        output.accept(ModItems.PARCEL_PHONE.get());
                        output.accept(ModItems.PARCEL_PC.get());
                        output.accept(ModItems.PARCEL_PALLET.get());
                        output.accept(ModItems.PARCEL_SCALE.get());
                        output.accept(ModItems.PARCEL_LABEL_DESK.get());
                        output.accept(ModItems.PARCEL_STAMP_PRESS.get());
                        output.accept(ModItems.PARCEL_CART.get());
                        output.accept(ModItems.SHIPPING_MANIFEST.get());

                        output.accept(ParcelItem.of(new ParcelData(
                                "PC-1001A", ParcelSize.SMALL, 850,
                                false, false, false, false, true,
                                "Lindenbrook Post", "Elara – Bäckerin", "", ParcelZone.LINDENBROOK,
                                24, 14, ParcelStage.UNPROCESSED, List.of())));
                        output.accept(ParcelItem.of(new ParcelData(
                                "PC-2002B", ParcelSize.MEDIUM, 3400,
                                true, false, true, false, true,
                                "Hafenamt", "Arthur – Schmied", "", ParcelZone.HARBORWARD,
                                42, 22, ParcelStage.UNPROCESSED, List.of())));
                        output.accept(ParcelItem.of(new ParcelData(
                                "PC-3003C", ParcelSize.LARGE, 8200,
                                false, true, false, true, true,
                                "Mühle Millvale", "Familie Winter", "", ParcelZone.MILLVALE,
                                68, 32, ParcelStage.UNPROCESSED, List.of())));
                    })
                    .build());

    private ModCreativeTabs() {
    }
}
