package com.parcelco.registry;

import com.parcelco.ParcelCoMod;
import com.parcelco.item.ParcelCartItem;
import com.parcelco.item.ParcelItem;
import com.parcelco.item.ParcelGuideItem;
import com.parcelco.item.ParcelPhoneItem;
import com.parcelco.item.ShippingManifestItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ParcelCoMod.MOD_ID);

    public static final DeferredItem<BlockItem> PARCEL_SHELTER = ITEMS.registerSimpleBlockItem(ModBlocks.PARCEL_SHELTER);
    public static final DeferredItem<BlockItem> POST_OFFICE_DESK = ITEMS.registerSimpleBlockItem(ModBlocks.POST_OFFICE_DESK);
    public static final DeferredItem<BlockItem> PARCEL_PALLET = ITEMS.registerSimpleBlockItem(ModBlocks.PARCEL_PALLET);
    public static final DeferredItem<BlockItem> PARCEL_SCALE = ITEMS.registerSimpleBlockItem(ModBlocks.PARCEL_SCALE);
    public static final DeferredItem<BlockItem> PARCEL_LABEL_DESK = ITEMS.registerSimpleBlockItem(ModBlocks.PARCEL_LABEL_DESK);
    public static final DeferredItem<BlockItem> PARCEL_STAMP_PRESS = ITEMS.registerSimpleBlockItem(ModBlocks.PARCEL_STAMP_PRESS);
    public static final DeferredItem<BlockItem> PARCEL_PC = ITEMS.registerSimpleBlockItem(ModBlocks.PARCEL_PC);

    public static final DeferredItem<ParcelGuideItem> PARCEL_GUIDE = ITEMS.register("parcel_guide",
            () -> new ParcelGuideItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<ParcelItem> PARCEL = ITEMS.register("parcel",
            () -> new ParcelItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<ParcelPhoneItem> PARCEL_PHONE = ITEMS.register("parcel_phone",
            () -> new ParcelPhoneItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<ParcelCartItem> PARCEL_CART = ITEMS.register("parcel_cart",
            () -> new ParcelCartItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<ShippingManifestItem> SHIPPING_MANIFEST = ITEMS.register("shipping_manifest",
            () -> new ShippingManifestItem(new Item.Properties().stacksTo(1)));

    private ModItems() {
    }
}
