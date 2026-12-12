package com.parcelco.client.screen;

import com.parcelco.client.JeiEmiSearchBridge;
import com.parcelco.network.ClientSyncCache;
import com.parcelco.network.ModNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Amazon-inspired "parazon PRIME EXPRESS" shopping app opened via Parazon Smartphone or Desktop PC.
 * Features live search, JEI/EMI two-way search sync, spontaneous Flash Deal banner,
 * Create / Farmer's Delight / Pam's HarvestCraft 2 catalog, and destination station checkout.
 */
public class ParazonAppScreen extends Screen {
    private static final int PANEL_W = 356;
    private static final int PANEL_H = 228;

    private int leftPos;
    private int topPos;
    private String selectedCategory = "all";
    private int scrollOffset = 0;
    private int selectedStationIdx = 0;
    private final Map<String, Integer> cart = new LinkedHashMap<>();
    private EditBox searchBox;
    private String lastExternalSearch = "";

    public ParazonAppScreen() {
        super(Component.translatable("parcelco.app.title"));
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - PANEL_W) / 2;
        this.topPos = (this.height - PANEL_H) / 2;

        // Amazon-style search bar in navy header
        searchBox = new EditBox(font, leftPos + 92, topPos + 6, 134, 16, Component.literal("Suche"));
        searchBox.setMaxLength(48);
        searchBox.setHint(Component.translatable("parcelco.app.search_hint"));
        String ext = JeiEmiSearchBridge.getExternalSearch();
        if (!ext.isEmpty()) {
            searchBox.setValue(ext);
            lastExternalSearch = ext;
        }
        searchBox.setResponder(text -> {
            scrollOffset = 0;
            if (!text.equals(lastExternalSearch)) {
                lastExternalSearch = text;
                JeiEmiSearchBridge.setExternalSearch(text);
            }
        });
        addRenderableWidget(searchBox);

        // JEI/EMI sync toggle button
        addRenderableWidget(Button.builder(
                Component.literal(JeiEmiSearchBridge.syncEnabled ? "JEI/EMI: AN" : "JEI/EMI: AUS"),
                b -> {
                    JeiEmiSearchBridge.syncEnabled = !JeiEmiSearchBridge.syncEnabled;
                    b.setMessage(Component.literal(JeiEmiSearchBridge.syncEnabled ? "JEI/EMI: AN" : "JEI/EMI: AUS"));
                }).bounds(leftPos + 230, topPos + 6, 62, 16).build());

        // Category pills in Amazon sub-nav bar
        String[] cats = {"all", "deals", "basics", "create", "food", "tech"};
        int cx = leftPos + 8;
        for (String cat : cats) {
            String c = cat;
            int w = "deals".equals(c) ? 58 : 48;
            addRenderableWidget(Button.builder(Component.translatable("parcelco.cat." + c), b -> {
                selectedCategory = c;
                scrollOffset = 0;
            }).bounds(cx, topPos + 29, w, 15).build());
            cx += w + 3;
        }

        // Flash deal quick-add button
        addRenderableWidget(Button.builder(Component.literal("+ Deal"), b -> {
            if (!ClientSyncCache.flashDeals.isEmpty()) {
                String dealId = ClientSyncCache.flashDeals.get(0).catalogId();
                cart.merge(dealId, 1, Integer::sum);
            }
        }).bounds(leftPos + 296, topPos + 50, 50, 16).build());

        // Scroll arrows
        addRenderableWidget(Button.builder(Component.literal("▲"), b -> scrollOffset = Math.max(0, scrollOffset - 1))
                .bounds(leftPos + 332, topPos + 72, 16, 16).build());
        addRenderableWidget(Button.builder(Component.literal("▼"), b -> scrollOffset++)
                .bounds(leftPos + 332, topPos + 178, 16, 16).build());

        // Destination station cycler
        addRenderableWidget(Button.builder(Component.translatable("parcelco.btn.cycle_dest"), b -> {
            if (!ClientSyncCache.stations.isEmpty()) {
                selectedStationIdx = (selectedStationIdx + 1) % ClientSyncCache.stations.size();
            }
        }).bounds(leftPos + 8, topPos + 202, 78, 18).build());

        // Amazon-orange order checkout button
        addRenderableWidget(Button.builder(Component.translatable("parcelco.app.buy_now"), b -> placeRemoteOrder())
                .bounds(leftPos + 258, topPos + 202, 90, 18).build());
    }

    @Override
    public void tick() {
        super.tick();
        if (JeiEmiSearchBridge.syncEnabled && searchBox != null && !searchBox.isFocused()) {
            String ext = JeiEmiSearchBridge.getExternalSearch();
            if (!ext.equals(lastExternalSearch)) {
                lastExternalSearch = ext;
                searchBox.setValue(ext);
                scrollOffset = 0;
            }
        }
    }

    private void placeRemoteOrder() {
        if (cart.isEmpty() || ClientSyncCache.stations.isEmpty()) return;
        int idx = Math.min(selectedStationIdx, ClientSyncCache.stations.size() - 1);
        String targetId = ClientSyncCache.stations.get(idx).id();
        PacketDistributor.sendToServer(new ModNetworking.C2SRemoteOrderPayload(targetId, new LinkedHashMap<>(cart)));
        cart.clear();
    }

    private List<ClientSyncCache.CatalogSnapshot> getFilteredCatalog() {
        String query = searchBox != null ? searchBox.getValue().trim().toLowerCase(Locale.ROOT) : "";
        List<ClientSyncCache.CatalogSnapshot> out = new ArrayList<>();
        for (var c : ClientSyncCache.catalog) {
            if ("deals".equals(selectedCategory)) {
                if (c.discountPercent() <= 0) continue;
            } else if (!"all".equals(selectedCategory) && !c.category().equalsIgnoreCase(selectedCategory)) {
                continue;
            }
            if (!query.isEmpty()) {
                ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(c.itemId())));
                String name = icon.getHoverName().getString().toLowerCase(Locale.ROOT);
                if (!name.contains(query) && !c.itemId().toLowerCase(Locale.ROOT).contains(query) && !c.category().toLowerCase(Locale.ROOT).contains(query)) {
                    continue;
                }
            }
            out.add(c);
        }
        return out;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int maxScroll = Math.max(0, getFilteredCatalog().size() - 5);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) Math.signum(scrollY)));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        List<ClientSyncCache.CatalogSnapshot> items = getFilteredCatalog();
        int maxScroll = Math.max(0, items.size() - 5);
        scrollOffset = Math.min(scrollOffset, maxScroll);
        for (int i = 0; i < 5 && scrollOffset + i < items.size(); i++) {
            var entry = items.get(scrollOffset + i);
            int rowY = topPos + 72 + i * 24;
            int minusX = leftPos + 270;
            int plusX = leftPos + 310;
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
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        int x = leftPos;
        int y = topPos;

        // Outer Amazon-navy + DHL-yellow accent frame
        g.fill(x, y, x + PANEL_W, y + PANEL_H, 0xFF1B2028);
        g.renderOutline(x, y, PANEL_W, PANEL_H, 0xFFFF9900);

        // Top Amazon Navy Header Bar (#131921)
        g.fill(x + 1, y + 1, x + PANEL_W - 1, y + 26, 0xFF131921);
        g.drawString(font, "parazon", x + 10, y + 6, 0xFFFFFFFF);
        // Iconic Amazon-orange smile bar under "parazon"
        g.fill(x + 12, y + 16, x + 52, y + 18, 0xFFFF9900);
        g.fill(x + 48, y + 15, x + 54, y + 19, 0xFFFF9900);
        g.drawString(font, "PRIME", x + 58, y + 9, 0xFF00A8E1);

        // Credits in header right
        String bal = ClientSyncCache.credits + " C";
        g.drawString(font, bal, x + PANEL_W - font.width(bal) - 8, y + 10, 0xFFFFCC00);

        // Sub-Nav bar (#232F3E)
        g.fill(x + 1, y + 26, x + PANEL_W - 1, y + 46, 0xFF232F3E);

        // Flash Deal Banner (⚡ BLITZANGEBOT)
        g.fill(x + 8, y + 48, x + PANEL_W - 8, y + 68, 0xFF3B1A1E);
        g.renderOutline(x + 8, y + 48, PANEL_W - 16, 20, 0xFFFF9900);
        if (!ClientSyncCache.flashDeals.isEmpty()) {
            var deal = ClientSyncCache.flashDeals.get(0);
            ItemStack dIcon = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(deal.itemId())), deal.count());
            g.renderItem(dIcon, x + 11, y + 50);
            String dName = dIcon.getHoverName().getString();
            if (dName.length() > 16) dName = dName.substring(0, 15) + "…";
            String mins = String.format(Locale.ROOT, "%d:%02d", deal.secondsRemaining() / 60, deal.secondsRemaining() % 60);
            g.drawString(font, "⚡ -" + deal.discountPercent() + "% " + dName + " x" + deal.count()
                    + " • " + deal.dealPrice() + "C (statt " + deal.originalPrice() + "C) " + mins, x + 30, y + 54, 0xFFFFCC00);
        } else {
            g.drawString(font, "⚡ Parazon Express — Kostenlose Prime-Lieferung an deine Station!", x + 14, y + 54, 0xFFFFCC00);
        }

        // Product cards
        List<ClientSyncCache.CatalogSnapshot> items = getFilteredCatalog();
        int maxScroll = Math.max(0, items.size() - 5);
        scrollOffset = Math.min(scrollOffset, maxScroll);
        for (int i = 0; i < 5 && scrollOffset + i < items.size(); i++) {
            var entry = items.get(scrollOffset + i);
            int rowY = y + 72 + i * 24;
            g.fill(x + 8, rowY, x + 328, rowY + 22, 0xFF232B36);
            g.renderOutline(x + 8, rowY, 320, 22, entry.discountPercent() > 0 ? 0xFFFF9900 : 0xFF3A4454);

            ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(entry.itemId())), entry.count());
            g.renderItem(icon, x + 12, rowY + 3);

            boolean locked = ClientSyncCache.reputation < entry.minRep();
            String label = icon.getHoverName().getString() + " x" + entry.count();
            if (label.length() > 24) label = label.substring(0, 23) + "…";
            g.drawString(font, label, x + 32, rowY + 3, locked ? 0xFF996666 : 0xFFF4F6F9);

            String pricePart = entry.discountPercent() > 0
                    ? ("-" + entry.discountPercent() + "% " + entry.buyPrice() + " C (statt " + entry.originalBuyPrice() + "C)")
                    : (entry.buyPrice() + " C  •  ✓ Prime");
            String sub = pricePart + "  •  Lager: " + entry.remainingStock();
            g.drawString(font, sub, x + 32, rowY + 12, entry.discountPercent() > 0 ? 0xFF4ADE80 : 0xFFB8C4D4);

            // - qty +
            int qty = cart.getOrDefault(entry.id(), 0);
            g.fill(x + 270, rowY + 3, x + 286, rowY + 19, 0xFF374151);
            g.drawCenteredString(font, "-", x + 278, rowY + 7, 0xFFFFFFFF);
            g.drawCenteredString(font, String.valueOf(qty), x + 298, rowY + 7, qty > 0 ? 0xFFFFCC00 : 0xFFAAAAAA);
            g.fill(x + 310, rowY + 3, x + 326, rowY + 19, 0xFF374151);
            g.drawCenteredString(font, "+", x + 318, rowY + 7, 0xFFFFFFFF);
        }

        // Bottom checkout bar
        g.fill(x + 1, y + 196, x + PANEL_W - 1, y + PANEL_H - 1, 0xFF131921);
        String destLabel = ClientSyncCache.stations.isEmpty()
                ? "Keine Station!"
                : ClientSyncCache.stations.get(Math.min(selectedStationIdx, ClientSyncCache.stations.size() - 1)).name();
        if (destLabel.length() > 16) destLabel = destLabel.substring(0, 15) + "…";
        int cartTotal = 0;
        for (var entry : ClientSyncCache.catalog) {
            int q = cart.getOrDefault(entry.id(), 0);
            if (q > 0) cartTotal += entry.buyPrice() * q;
        }
        g.drawString(font, "→ " + destLabel + " | " + cartTotal + " C", x + 92, y + 207, 0xFFFFCC00);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
