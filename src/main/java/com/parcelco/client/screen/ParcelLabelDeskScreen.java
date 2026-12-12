package com.parcelco.client.screen;

import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.menu.ParcelLabelDeskMenu;
import com.parcelco.network.ClientSyncCache;
import com.parcelco.network.ModNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class ParcelLabelDeskScreen extends AbstractContainerScreen<ParcelLabelDeskMenu> {
    private int targetStationIndex = -1; // -1 = Market Sale

    public ParcelLabelDeskScreen(ParcelLabelDeskMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 220;
        this.imageHeight = 204;
        this.inventoryLabelY = 10000;
        this.titleLabelY = 10000;
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos;
        int y = topPos;

        addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.apply_label"), b ->
                PacketDistributor.sendToServer(new ModNetworking.C2SLabelDeskActionPayload(menu.getPos(), "APPLY_LABEL", "")))
                .bounds(x + 128, y + 20, 82, 18).build());

        addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.repair"), b ->
                PacketDistributor.sendToServer(new ModNetworking.C2SLabelDeskActionPayload(menu.getPos(), "REPAIR_PARCEL", "")))
                .bounds(x + 128, y + 42, 82, 18).build());

        addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.cycle_dest"), b -> {
            int max = ClientSyncCache.stations.size();
            targetStationIndex = (targetStationIndex + 2 > max) ? -1 : (targetStationIndex + 1);
        }).bounds(x + 104, y + 66, 106, 16).build());

        addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.pack_parcel"), b -> {
            String destId = (targetStationIndex >= 0 && targetStationIndex < ClientSyncCache.stations.size())
                    ? ClientSyncCache.stations.get(targetStationIndex).id() : "";
            PacketDistributor.sendToServer(new ModNetworking.C2SLabelDeskActionPayload(menu.getPos(), "PACK_CUSTOM", destId));
        }).bounds(x + 168, y + 85, 44, 18).build());
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF1B2028);
        g.renderOutline(x, y, imageWidth, imageHeight, 0xFFFFCC00);
        g.fill(x + 1, y + 19, x + imageWidth - 1, y + 21, 0xFFD40511);
        g.fill(x + 6, y + 22, x + imageWidth - 6, y + 112, 0xFF252C37);

        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF171B22);
            g.renderOutline(x + s.x - 1, y + s.y - 1, 18, 18, 0xFF475569);
        }

        g.drawString(font, Component.translatable("block.parcelco.parcel_label_desk"), x + 12, y + 8, 0xFFFFCC00);

        if (menu.getDesk() != null) {
            ItemStack work = menu.getDesk().getWorkSlot().getStackInSlot(0);
            if (!work.isEmpty() && work.getItem() instanceof ParcelItem) {
                ParcelData data = ParcelItem.getData(work);
                g.drawString(font, font.plainSubstrByWidth(data.trackingId() + " (" + data.zone().code() + ")", 80), x + 44, y + 24, 0xFFF2E6D8);
                g.drawString(font, font.plainSubstrByWidth(Component.translatable(data.stage().translationKey()).getString(), 80), x + 44, y + 36, 0xFFB8A38E);
                if (data.damaged()) {
                    g.drawString(font, Component.translatable("parcelco.ui.damaged"), x + 44, y + 48, 0xFFFF6666);
                }
            } else {
                g.drawString(font, Component.translatable("parcelco.ui.place_parcel"), x + 44, y + 34, 0xFF998877);
            }
        }

        String destLabel = (targetStationIndex >= 0 && targetStationIndex < ClientSyncCache.stations.size())
                ? ClientSyncCache.stations.get(targetStationIndex).name()
                : Component.translatable("parcelco.ui.market_sale").getString();
        g.drawString(font, font.plainSubstrByWidth(destLabel, 84), x + 16, y + 70, 0xFF8CC8FF);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
