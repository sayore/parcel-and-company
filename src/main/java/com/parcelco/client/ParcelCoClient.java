package com.parcelco.client;

import com.parcelco.ParcelCoMod;
import com.parcelco.client.renderer.ParcelWorkstationRenderer;
import com.parcelco.client.renderer.ParcelCartRenderer;
import com.parcelco.client.renderer.ParcelPalletRenderer;
import com.parcelco.client.renderer.ParcelPcRenderer;
import com.parcelco.client.renderer.ParcelPileRenderer;
import com.parcelco.client.renderer.ParcelScaleRenderer;
import com.parcelco.client.renderer.ParcelStampPressRenderer;
import com.parcelco.client.renderer.ParcelStationRenderer;
import com.parcelco.client.screen.ParcelCartScreen;
import com.parcelco.client.screen.ParcelLabelDeskScreen;
import com.parcelco.client.screen.ParcelStationScreen;
import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.registry.ModBlockEntities;
import com.parcelco.registry.ModEntities;
import com.parcelco.registry.ModItems;
import com.parcelco.registry.ModMenus;
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class ParcelCoClient {
    private ParcelCoClient() {
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(ParcelCoClient::registerScreens);
        modEventBus.addListener(ParcelCoClient::registerRenderers);
        modEventBus.addListener(ParcelCoClient::onClientSetup);
        if (Boolean.getBoolean("parcelco.visualAudit")) {
            NeoForge.EVENT_BUS.addListener(VisualAuditRunner::onClientTick);
        }
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.PARCEL_STATION.get(), ParcelStationScreen::new);
        event.register(ModMenus.PARCEL_LABEL_DESK.get(), ParcelLabelDeskScreen::new);
        event.register(ModMenus.PARCEL_CART.get(), ParcelCartScreen::new);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.PARCEL_WORKSTATION.get(), ParcelWorkstationRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PARCEL_STATION.get(), ParcelStationRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PARCEL_PILE.get(), ParcelPileRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PARCEL_PALLET.get(), ParcelPalletRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PARCEL_SCALE.get(), ParcelScaleRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PARCEL_STAMP_PRESS.get(), ParcelStampPressRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PARCEL_PC.get(), ParcelPcRenderer::new);
        event.registerEntityRenderer(ModEntities.PARCEL_CART.get(), ParcelCartRenderer::new);
    }

    public static void openParazonAppScreen() {
        net.minecraft.client.Minecraft.getInstance().setScreen(new com.parcelco.client.screen.ParazonAppScreen());
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(
                ModItems.PARCEL.get(),
                ParcelCoMod.id("parcel_size"),
                (stack, level, entity, seed) -> {
                    ParcelData data = ParcelItem.getData(stack);
                    return switch (data.size()) {
                        case SMALL -> 0.0f;
                        case MEDIUM -> 0.5f;
                        case LARGE -> 1.0f;
                    };
                }
        ));
    }
}
