package com.parcelco.client.screen;

import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.PostalAddress;
import com.parcelco.entity.ParcelCartEntity;
import com.parcelco.logistics.ParcelSlotLayout;
import com.parcelco.menu.ParcelCartMenu;
import com.parcelco.network.ClientSyncCache;
import com.parcelco.network.ModNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Locale;

public class ParcelCartScreen extends AbstractContainerScreen<ParcelCartMenu> {
    private int targetStationIndex = -1; // -1 = Regional Courier Hub
    private boolean parkAtTarget = false;

    public ParcelCartScreen(ParcelCartMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 240;
        this.imageHeight = 166;
        this.inventoryLabelY = 10000;
        this.titleLabelY = 10000;
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos;
        int y = topPos;

        addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.toggle_pull"), b ->
                PacketDistributor.sendToServer(new ModNetworking.C2SCartActionPayload(menu.getEntityId(), "TOGGLE_FOLLOW", "", false)))
                .bounds(x + 14, y + 82, 102, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.cycle_dest"), b -> {
            int max = ClientSyncCache.stations.size();
            targetStationIndex = (targetStationIndex + 2 > max) ? -1 : (targetStationIndex + 1);
        }).bounds(x + 122, y + 82, 104, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.park_toggle"), b -> parkAtTarget = !parkAtTarget)
                .bounds(x + 14, y + 108, 102, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.dispatch_cart"), b -> {
            String destId = (targetStationIndex >= 0 && targetStationIndex < ClientSyncCache.stations.size())
                    ? ClientSyncCache.stations.get(targetStationIndex).id() : "";
            PacketDistributor.sendToServer(new ModNetworking.C2SCartActionPayload(menu.getEntityId(), "DISPATCH", destId, parkAtTarget));
        }).bounds(x + 122, y + 108, 104, 20).build());
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF1B2028);
        g.renderOutline(x, y, imageWidth, imageHeight, 0xFFFFCC00);
        g.fill(x + 1, y + 22, x + imageWidth - 1, y + 24, 0xFFD40511);
        g.fill(x + 6, y + 25, x + imageWidth - 6, y + imageHeight - 6, 0xFF252C37);

        g.drawString(font, Component.translatable("entity.parcelco.parcel_cart"), x + 14, y + 9, 0xFFFFCC00);

        ParcelCartEntity cart = menu.getCart();
        int used = cart != null ? cart.getUsedCapacity() : 0;
        int count = cart != null ? cart.getParcels().size() : 0;
        String kg = cart != null ? String.format(Locale.ROOT, "%.2f kg", cart.getTotalWeightGrams() / 1000.0) : "0.00 kg";

        g.drawString(font, Component.translatable("parcelco.ui.cart_capacity", used, ParcelSlotLayout.CART_CAPACITY, count), x + 14, y + 28, 0xFFF2E6D8);
        g.drawString(font, Component.translatable("parcelco.ui.cart_weight", kg), x + 14, y + 40, 0xFFB8A38E);
        g.drawString(font, Component.translatable("parcelco.post.transit_time", ClientSyncCache.cartTransitSeconds),
                x + 14, y + 52, 0xFFB8A38E);

        String dest = (targetStationIndex >= 0 && targetStationIndex < ClientSyncCache.stations.size())
                ? ClientSyncCache.stations.get(targetStationIndex).name()
                : Component.translatable("parcelco.ui.courier_hub").getString();
        if (cart != null) {
            var cities = cart.getParcels().stream().map(ParcelItem::getData)
                    .flatMap(parcel -> parcel.postalAddress().stream()).map(PostalAddress::city).distinct().toList();
            if (cities.size() == 1) dest = cities.getFirst();
            if (cities.size() > 1) dest = Component.translatable("parcelco.post.mixed_destinations").getString();
        }
        g.drawString(font, font.plainSubstrByWidth(Component.translatable("parcelco.ui.destination", dest).getString(), imageWidth - 28), x + 14, y + 66, 0xFF8CC8FF);

        Component mode = Component.translatable(ClientSyncCache.cartFollowing ? "parcelco.ui.cart_pull_on" : "parcelco.ui.cart_pull_off")
                .append("  ·  ")
                .append(Component.translatable(parkAtTarget ? "parcelco.ui.cart_park" : "parcelco.ui.cart_return"));
        g.drawString(font, mode, x + 14, y + 138, 0xFFD0C4B8);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
