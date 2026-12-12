package com.parcelco.client.screen;

import com.parcelco.client.JeiEmiSearchBridge;
import com.parcelco.economy.CatalogManager;
import com.parcelco.integration.SoftIntegrations;
import com.parcelco.menu.ParcelStationMenu;
import com.parcelco.network.ClientSyncCache;
import com.parcelco.network.ModNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ParcelStationScreen extends AbstractContainerScreen<ParcelStationMenu> {
    private static final int BG_DARK = 0xFF1B2028;
    private static final int BG_PANEL = 0xFF252C37;
    private static final int BORDER = 0xFFFFCC00;
    private static final String[] TAB_NAMES = {"catalog", "sell", "inbox", "station"};
    private static final int[] TAB_STARTS = {8, 78, 142, 260};
    private static final int[] TAB_WIDTHS = {66, 60, 114, 72};
    private static final int TAB_RULE = 0xFF40343A;
    private static final int SLOT_BG = 0xFF171B22;

    private int activeTab = 0; // 0=Catalog, 1=Sell, 2=Inbox/Contracts, 3=Station
    private int scrollOffset = 0;
    private String selectedCategory = "all";
    private final Map<String, Integer> cart = new LinkedHashMap<>();
    private EditBox renameBox;
    private EditBox catalogSearchBox;
    private String lastExternalSearch = "";

    public ParcelStationScreen(ParcelStationMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 340;
        this.imageHeight = 212;
        this.inventoryLabelY = 10000;
        this.titleLabelY = 10000;
    }

    @Override
    protected void init() {
        super.init();
        rebuildTabWidgets();
    }

    public void selectTabForAudit(int tab) {
        switchTab(tab);
    }

    private void switchTab(int tab) {
        this.activeTab = tab;
        this.scrollOffset = 0;
        this.menu.setActiveTab(tab);
        rebuildTabWidgets();
    }

    private void rebuildTabWidgets() {
        clearWidgets();
        int x = leftPos;
        int y = topPos;

        for (int i = 0; i < TAB_NAMES.length; i++) {
            int tab = i;
            Button button = Button.builder(Component.translatable("parcelco.tab." + TAB_NAMES[tab]), b -> switchTab(tab))
                    .bounds(x + TAB_STARTS[tab], y + 6, TAB_WIDTHS[tab], 18).build();
            button.active = activeTab != tab;
            addRenderableWidget(button);
        }

        if (activeTab == 0) {
            // Compact search box + JEI/EMI sync on bottom left of catalog
            catalogSearchBox = new EditBox(font, x + 10, y + 185, 118, 17, Component.translatable("parcelco.app.search_hint"));
            catalogSearchBox.setMaxLength(40);
            catalogSearchBox.setHint(Component.translatable("parcelco.app.search_hint"));
            String ext = JeiEmiSearchBridge.getExternalSearch();
            if (!ext.isEmpty()) {
                catalogSearchBox.setValue(ext);
                lastExternalSearch = ext;
            }
            catalogSearchBox.setResponder(text -> {
                scrollOffset = 0;
                if (!text.equals(lastExternalSearch)) {
                    lastExternalSearch = text;
                    JeiEmiSearchBridge.setExternalSearch(text);
                }
            });
            addRenderableWidget(catalogSearchBox);

            // Category pills (compact so balance header on right never overlaps)
            String[] cats = {"all", "basics", "create", "food", "tech"};
            int cx = x + 10;
            for (String cat : cats) {
                String c = cat;
                addRenderableWidget(Button.builder(Component.translatable("parcelco.cat." + c), b -> {
                    selectedCategory = c;
                    scrollOffset = 0;
                }).bounds(cx, y + 30, 42, 16).build());
                cx += 44;
            }
            addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.order"), b -> placeOrder())
                    .bounds(x + 244, y + 184, 86, 20).build());
            addRenderableWidget(Button.builder(Component.literal("▲"), b -> scrollOffset = Math.max(0, scrollOffset - 1))
                    .bounds(x + 314, y + 52, 16, 16).build());
            addRenderableWidget(Button.builder(Component.literal("▼"), b -> scrollOffset++)
                    .bounds(x + 314, y + 162, 16, 16).build());
        } else if (activeTab == 1) {
            addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.sell_now"), b ->
                    PacketDistributor.sendToServer(new ModNetworking.C2SSellItemsPayload(menu.getStationPos(), false)))
                    .bounds(x + 194, y + 54, 134, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.pack_for_sale"), b ->
                    PacketDistributor.sendToServer(new ModNetworking.C2SSellItemsPayload(menu.getStationPos(), true)))
                    .bounds(x + 194, y + 78, 134, 20).build());
        } else if (activeTab == 2) {
            addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.dispatch_one"), b ->
                    PacketDistributor.sendToServer(new ModNetworking.C2SStationActionPayload(menu.getStationPos(), "DISPATCH_OUTGOING", "")))
                    .bounds(x + 234, y + 54, 96, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("parcelco.post.claim_mail"), b ->
                    PacketDistributor.sendToServer(new ModNetworking.C2SStationActionPayload(menu.getStationPos(), "CLAIM_MAIL", "")))
                    .bounds(x + 234, y + 78, 96, 20).build());
            // Contract fulfill buttons (up to 3 visible)
            int maxC = Math.min(3, ClientSyncCache.contracts.size());
            for (int i = 0; i < maxC; i++) {
                String cid = ClientSyncCache.contracts.get(i).id();
                addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.deliver"), b ->
                        PacketDistributor.sendToServer(new ModNetworking.C2SStationActionPayload(menu.getStationPos(), "FULFILL_CONTRACT", cid)))
                        .bounds(x + 286, y + 126 + i * 24, 46, 18).build());
            }
        } else if (activeTab == 3) {
            renameBox = new EditBox(font, x + 16, y + 52, 160, 18, Component.literal("Name"));
            renameBox.setMaxLength(32);
            renameBox.setValue(ClientSyncCache.stationName);
            addRenderableWidget(renameBox);
            addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.save_name"), b ->
                    PacketDistributor.sendToServer(new ModNetworking.C2SStationActionPayload(menu.getStationPos(), "RENAME", renameBox.getValue())))
                    .bounds(x + 182, y + 51, 72, 20).build());

            addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.request_batch"), b ->
                    PacketDistributor.sendToServer(new ModNetworking.C2SStationActionPayload(menu.getStationPos(), "REQUEST_BATCH", "")))
                    .bounds(x + 16, y + 80, 152, 20).build());

            addRenderableWidget(Button.builder(Component.translatable(
                    ClientSyncCache.autoBatches ? "parcelco.btn.auto_on" : "parcelco.btn.auto_off"), b -> {
                PacketDistributor.sendToServer(new ModNetworking.C2SStationActionPayload(menu.getStationPos(), "TOGGLE_AUTO", ""));
            }).bounds(x + 174, y + 80, 150, 20).build());

            if (!ClientSyncCache.isPostOffice) {
                addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.upgrade_post"), b ->
                        PacketDistributor.sendToServer(new ModNetworking.C2SStationActionPayload(menu.getStationPos(), "UPGRADE_POST_OFFICE", "")))
                        .bounds(x + 16, y + 106, 220, 20).build());
            }
        }
    }

    private void placeOrder() {
        if (cart.isEmpty()) return;
        PacketDistributor.sendToServer(new ModNetworking.C2SPlaceOrderPayload(menu.getStationPos(), new LinkedHashMap<>(cart)));
        cart.clear();
    }

    private List<ClientSyncCache.CatalogSnapshot> getFilteredCatalog() {
        String query = (catalogSearchBox != null ? catalogSearchBox.getValue().trim().toLowerCase(java.util.Locale.ROOT) : "");
        List<ClientSyncCache.CatalogSnapshot> out = new ArrayList<>();
        for (var c : ClientSyncCache.catalog) {
            if (!"all".equals(selectedCategory) && !c.category().equalsIgnoreCase(selectedCategory)) {
                continue;
            }
            if (!query.isEmpty()) {
                ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(c.itemId())));
                String name = icon.getHoverName().getString().toLowerCase(java.util.Locale.ROOT);
                if (!name.contains(query) && !c.itemId().toLowerCase(java.util.Locale.ROOT).contains(query)) {
                    continue;
                }
            }
            out.add(c);
        }
        return out;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (activeTab == 0 && JeiEmiSearchBridge.syncEnabled && catalogSearchBox != null && !catalogSearchBox.isFocused()) {
            String ext = JeiEmiSearchBridge.getExternalSearch();
            if (!ext.equals(lastExternalSearch)) {
                lastExternalSearch = ext;
                catalogSearchBox.setValue(ext);
                scrollOffset = 0;
            }
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((catalogSearchBox != null && catalogSearchBox.isFocused()) || (renameBox != null && renameBox.isFocused())) {
            if (keyCode == 256) { // ESC
                return super.keyPressed(keyCode, scanCode, modifiers);
            }
            if (catalogSearchBox != null && catalogSearchBox.isFocused() && catalogSearchBox.keyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
            if (renameBox != null && renameBox.isFocused() && renameBox.keyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
            return true; // Prevent 'E' inventory close key while typing in search/rename box
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (activeTab == 0) {
            int maxScroll = Math.max(0, getFilteredCatalog().size() - 5);
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) Math.signum(scrollY)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (activeTab == 0) {
            List<ClientSyncCache.CatalogSnapshot> items = getFilteredCatalog();
            int start = Math.min(scrollOffset, Math.max(0, items.size() - 5));
            for (int i = 0; i < 5 && start + i < items.size(); i++) {
                var entry = items.get(start + i);
                int rowY = topPos + 52 + i * 25;
                int minusX = leftPos + 250;
                int plusX = leftPos + 292;
                if (mouseY >= rowY + 3 && mouseY <= rowY + 19) {
                    if (mouseX >= minusX && mouseX <= minusX + 16) {
                        int cur = cart.getOrDefault(entry.id(), 0);
                        if (cur > 1) cart.put(entry.id(), cur - 1);
                        else cart.remove(entry.id());
                        return true;
                    }
                    if (mouseX >= plusX && mouseX <= plusX + 16) {
                        int cur = cart.getOrDefault(entry.id(), 0);
                        if (cur < entry.remainingStock() && ClientSyncCache.reputation >= entry.minRep()) {
                            cart.put(entry.id(), cur + 1);
                        }
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;

        // Modern Japan x DHL Express sleek slate frame with yellow border & crimson accent rule
        g.fill(x, y, x + imageWidth, y + imageHeight, BG_DARK);
        g.renderOutline(x, y, imageWidth, imageHeight, BORDER);
        g.fill(x + 1, y + 25, x + imageWidth - 1, y + 27, TAB_RULE);
        g.fill(x + 6, y + 28, x + imageWidth - 6, y + imageHeight - 6, BG_PANEL);
        int tabX = x + TAB_STARTS[activeTab];
        g.fill(tabX, y + 25, tabX + TAB_WIDTHS[activeTab], y + 27, BORDER);

        // Balance header
        Component header = Component.translatable("parcelco.ui.balance", ClientSyncCache.credits, ClientSyncCache.reputation);
        g.drawString(font, header, x + imageWidth - font.width(header) - 10, y + 32, 0xFFFFCC00);

        // Draw active slot frames
        for (Slot s : menu.slots) {
            if (s.isActive()) {
                g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, SLOT_BG);
                g.renderOutline(x + s.x - 1, y + s.y - 1, 18, 18, 0xFF475569);
            }
        }

        if (activeTab == 0) {
            renderCatalogTab(g, x, y);
        } else if (activeTab == 1) {
            renderSellTab(g, x, y);
        } else if (activeTab == 2) {
            renderInboxTab(g, x, y);
        } else if (activeTab == 3) {
            renderStationTab(g, x, y);
        }
    }

    private void renderCatalogTab(GuiGraphics g, int x, int y) {
        List<ClientSyncCache.CatalogSnapshot> items = getFilteredCatalog();
        int maxScroll = Math.max(0, items.size() - 5);
        scrollOffset = Math.min(scrollOffset, maxScroll);

        for (int i = 0; i < 5 && scrollOffset + i < items.size(); i++) {
            var entry = items.get(scrollOffset + i);
            int rowY = y + 52 + i * 25;
            g.fill(x + 10, rowY, x + 310, rowY + 22, 0xFF1E242E);
            g.renderOutline(x + 10, rowY, 300, 22, 0xFF3A4454);

            ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(entry.itemId())), entry.count());
            g.renderItem(icon, x + 14, rowY + 3);

            boolean locked = ClientSyncCache.reputation < entry.minRep();
            String label = icon.getHoverName().getString() + " x" + entry.count();
            if (label.length() > 24) label = label.substring(0, 23) + "…";
            g.drawString(font, label, x + 34, rowY + 3, locked ? 0xFF996666 : 0xFFF2E6D8);

            String priceText = entry.discountPercent() > 0
                    ? ("⚡-" + entry.discountPercent() + "% " + entry.buyPrice() + " C")
                    : (entry.buyPrice() + " C");
            String sub = priceText + "  •  Lager: " + entry.remainingStock() + "  •  " + entry.deliveryDays() + "T"
                    + (locked ? " (Rep " + entry.minRep() + ")" : "");
            g.drawString(font, sub, x + 34, rowY + 12, entry.discountPercent() > 0 ? 0xFF4ADE80 : 0xFFB8A38E);

            // - qty +
            int qty = cart.getOrDefault(entry.id(), 0);
            g.fill(x + 250, rowY + 3, x + 266, rowY + 19, 0xFF543F30);
            g.drawCenteredString(font, "-", x + 258, rowY + 7, 0xFFFFFFFF);
            g.drawCenteredString(font, String.valueOf(qty), x + 279, rowY + 7, qty > 0 ? 0xFFE8C170 : 0xFFAAAAAA);
            g.fill(x + 292, rowY + 3, x + 308, rowY + 19, 0xFF543F30);
            g.drawCenteredString(font, "+", x + 300, rowY + 7, 0xFFFFFFFF);
        }

        int cartTotal = 0;
        for (var entry : ClientSyncCache.catalog) {
            int q = cart.getOrDefault(entry.id(), 0);
            if (q > 0) cartTotal += entry.buyPrice() * q;
        }
        g.drawString(font, Component.translatable("parcelco.ui.cart_total", cartTotal), x + 134, y + 190, 0xFFFFCC00);
    }

    private void renderSellTab(GuiGraphics g, int x, int y) {
        g.drawString(font, Component.translatable("parcelco.ui.sell_hint"), x + 16, y + 40, 0xFFF2E6D8);
        int est = 0;
        if (menu.getBlockEntity() != null) {
            String season = ClientSyncCache.seasonName;
            for (int i = 0; i < menu.getBlockEntity().getSellTray().getSlots(); i++) {
                ItemStack s = menu.getBlockEntity().getSellTray().getStackInSlot(i);
                if (!s.isEmpty()) {
                    est += CatalogManager.INSTANCE.getEffectiveSellPriceForStack(s, season, 1.0f);
                }
            }
        }
        g.drawString(font, Component.translatable("parcelco.ui.sell_estimate", est), x + 16, y + 90, 0xFF8BE28B);
    }

    private void renderInboxTab(GuiGraphics g, int x, int y) {
        g.drawString(font, Component.translatable("parcelco.ui.incoming_buffer"), x + 16, y + 34, 0xFFF2E6D8);
        g.drawString(font, Component.translatable("parcelco.ui.outgoing_slot"), x + 206, y + 42, 0xFFE8C170);

        // In-transit shipments
        int sy = y + 86;
        g.drawString(font, Component.translatable("parcelco.ui.in_transit", ClientSyncCache.shipments.size()), x + 16, sy, 0xFF8CC8FF);
        for (int i = 0; i < Math.min(2, ClientSyncCache.shipments.size()); i++) {
            var sh = ClientSyncCache.shipments.get(i);
            g.drawString(font, "• " + sh.summary() + " (" + sh.secondsRemaining() + "s)", x + 18, sy + 10 + i * 10, 0xFFD0DCE8);
        }

        // Contracts
        g.drawString(font, Component.translatable("parcelco.ui.contracts"), x + 192, y + 114, 0xFFE8C170);
        for (int i = 0; i < Math.min(3, ClientSyncCache.contracts.size()); i++) {
            var c = ClientSyncCache.contracts.get(i);
            int cy = y + 126 + i * 24;
            String itemName = BuiltInRegistries.ITEM.get(ResourceLocation.parse(c.itemId())).getDescription().getString();
            String line1 = c.household().length() > 15 ? c.household().substring(0, 14) + "…" : c.household();
            g.drawString(font, line1, x + 188, cy, 0xFFF2E6D8);
            String shortItem = itemName.length() > 7 ? itemName.substring(0, 6) + "…" : itemName;
            g.drawString(font, c.count() + "x " + shortItem + " +" + c.rewardCredits() + "C", x + 188, cy + 10, 0xFF8BE28B);
        }
    }

    private void renderStationTab(GuiGraphics g, int x, int y) {
        g.drawString(font, "[" + ClientSyncCache.stationId + "] " + ClientSyncCache.stationName, x + 16, y + 36, 0xFFE8C170);
        g.drawString(font, Component.translatable("parcelco.ui.rank", Component.translatable(ClientSyncCache.rankKey), ClientSyncCache.reputation), x + 16, y + 134, 0xFFF2E6D8);
        g.drawString(font, Component.translatable("parcelco.ui.network", ClientSyncCache.stations.size()), x + 16, y + 148, 0xFF8CC8FF);
        for (int i = 0; i < Math.min(4, ClientSyncCache.stations.size()); i++) {
            var st = ClientSyncCache.stations.get(i);
            g.drawString(font, "• [" + st.id() + "] " + st.name() + " @ " + st.posText(), x + 20, y + 160 + i * 11, 0xFFD0C4B8);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
