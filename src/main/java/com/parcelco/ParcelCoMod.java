package com.parcelco;

import com.mojang.logging.LogUtils;
import com.parcelco.client.ParcelCoClient;
import com.parcelco.command.ParcelCommands;
import com.parcelco.demo.DemoWorldBuilder;
import com.parcelco.economy.CatalogManager;
import com.parcelco.economy.ParcelWorldData;
import com.parcelco.network.ModNetworking;
import com.parcelco.registry.ModBlockEntities;
import com.parcelco.registry.ModBlocks;
import com.parcelco.registry.ModCreativeTabs;
import com.parcelco.registry.ModDataComponents;
import com.parcelco.registry.ModEntities;
import com.parcelco.registry.ModItems;
import com.parcelco.registry.ModMenus;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

import java.util.UUID;

@Mod(ParcelCoMod.MOD_ID)
public final class ParcelCoMod {
    public static final String MOD_ID = "parcelco";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ParcelCoMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, ParcelConfig.SPEC);

        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModEntities.ENTITIES.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModCreativeTabs.CREATIVE_TABS.register(modEventBus);

        modEventBus.addListener(this::registerCapabilities);
        modEventBus.addListener(ModNetworking::register);

        NeoForge.EVENT_BUS.addListener(this::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(this::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(this::onServerTick);
        NeoForge.EVENT_BUS.addListener(this::onServerStarted);
        NeoForge.EVENT_BUS.addListener(this::onPlayerLoggedIn);

        if (FMLEnvironment.dist.isClient()) {
            ParcelCoClient.init(modEventBus);
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.PARCEL_STATION.get(), (be, side) -> be.getAutomationHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.PARCEL_PILE.get(), (be, side) -> be.getItemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.PARCEL_PALLET.get(), (be, side) -> be.getItemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.PARCEL_SCALE.get(), (be, side) -> be.getItemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.PARCEL_LABEL_DESK.get(), (be, side) -> be.getAutomationHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.PARCEL_STAMP_PRESS.get(), (be, side) -> be.getItemHandler());
    }

    private void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(CatalogManager.INSTANCE);
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        ParcelCommands.register(event.getDispatcher());
    }

    private void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 10 == 0) {
            ParcelWorldData.get(server).tick(server);
        }
    }

    private void onServerStarted(ServerStartedEvent event) {
        if (Boolean.getBoolean("parcelco.generateDemoWorld")) {
            MinecraftServer server = event.getServer();
            LOGGER.info("Building Parcel & Company flatworld demo...");
            DemoWorldBuilder.buildDemo(server.overworld(), new UUID(0L, 1L));
            server.saveEverything(true, true, true);
            LOGGER.info("Parcel & Company flatworld demo saved. Halting bootstrap server.");
            server.halt(false);
        }
    }

    private void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            ParcelWorldData data = ParcelWorldData.get(sp.server);
            if (data.isDemoWorld() && !data.isDemoEquipped(sp.getUUID())) {
                DemoWorldBuilder.equipDemoPlayer(sp);
            }
        }
    }
}
