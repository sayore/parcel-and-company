package com.parcelco.registry;

import com.parcelco.ParcelCoMod;
import com.parcelco.menu.ParcelCartMenu;
import com.parcelco.menu.ParcelLabelDeskMenu;
import com.parcelco.menu.ParcelStationMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, ParcelCoMod.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<ParcelStationMenu>> PARCEL_STATION =
            MENUS.register("parcel_station", () -> IMenuTypeExtension.create(ParcelStationMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ParcelLabelDeskMenu>> PARCEL_LABEL_DESK =
            MENUS.register("parcel_label_desk", () -> IMenuTypeExtension.create(ParcelLabelDeskMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ParcelCartMenu>> PARCEL_CART =
            MENUS.register("parcel_cart", () -> IMenuTypeExtension.create(ParcelCartMenu::new));

    private ModMenus() {
    }
}
