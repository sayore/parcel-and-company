package com.parcelco.economy;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.parcelco.ParcelCoMod;
import com.parcelco.integration.SoftIntegrations;
import com.parcelco.logistics.ParcelSize;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CatalogManager extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final CatalogManager INSTANCE = new CatalogManager();

    private final Map<String, CatalogEntry> entriesById = new LinkedHashMap<>();
    private final Map<ResourceLocation, CatalogEntry> entriesByItem = new LinkedHashMap<>();

    private CatalogManager() {
        super(GSON, "parcel_catalog");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
        entriesById.clear();
        entriesByItem.clear();

        List<Map.Entry<ResourceLocation, JsonElement>> sorted = new ArrayList<>(objects.entrySet());
        sorted.sort(Map.Entry.comparingByKey());

        for (Map.Entry<ResourceLocation, JsonElement> fileEntry : sorted) {
            JsonElement root = fileEntry.getValue();
            if (root.isJsonArray()) {
                parseArray(root.getAsJsonArray());
            } else if (root.isJsonObject()) {
                JsonObject obj = root.getAsJsonObject();
                if (obj.has("entries") && obj.get("entries").isJsonArray()) {
                    parseArray(obj.getAsJsonArray("entries"));
                } else {
                    parseSingle(obj);
                }
            }
        }
        ParcelCoMod.LOGGER.info("Loaded {} Parcel & Company catalog entries.", entriesById.size());
    }

    private void parseArray(JsonArray array) {
        for (JsonElement element : array) {
            if (element.isJsonObject()) {
                parseSingle(element.getAsJsonObject());
            }
        }
    }

    private void parseSingle(JsonObject obj) {
        try {
            String id = obj.get("id").getAsString();
            ResourceLocation itemId = ResourceLocation.parse(obj.get("item").getAsString());
            if (!BuiltInRegistries.ITEM.containsKey(itemId)) {
                return; // Gracefully skip optional modpack items if mod is absent
            }
            Item item = BuiltInRegistries.ITEM.get(itemId);
            if (item == Items.AIR) {
                return;
            }
            int count = obj.has("count") ? Math.max(1, obj.get("count").getAsInt()) : 1;
            int buyPrice = obj.has("buy_price") ? Math.max(1, obj.get("buy_price").getAsInt()) : 10;
            int sellPrice = obj.has("sell_price") ? Math.max(1, obj.get("sell_price").getAsInt()) : Math.max(1, buyPrice / 2);
            int dailyStock = obj.has("daily_stock") ? Math.max(1, obj.get("daily_stock").getAsInt()) : 16;
            int deliveryDays = obj.has("delivery_days") ? Math.max(1, obj.get("delivery_days").getAsInt()) : 1;
            String category = obj.has("category") ? obj.get("category").getAsString() : "basics";
            int minRep = obj.has("min_reputation") ? Math.max(0, obj.get("min_reputation").getAsInt()) : 0;
            String seasonTag = obj.has("season_tag") ? obj.get("season_tag").getAsString() : "NONE";
            ParcelSize size = obj.has("parcel_size") ? ParcelSize.byName(obj.get("parcel_size").getAsString()) : ParcelSize.SMALL;

            CatalogEntry entry = new CatalogEntry(id, itemId, count, buyPrice, sellPrice, dailyStock, deliveryDays, category, minRep, seasonTag, size);
            entriesById.put(id, entry);
            entriesByItem.putIfAbsent(itemId, entry);
        } catch (Exception e) {
            ParcelCoMod.LOGGER.warn("Skipping invalid catalog entry: {}", e.getMessage());
        }
    }

    public List<CatalogEntry> getAllEntries() {
        return Collections.unmodifiableList(new ArrayList<>(entriesById.values()));
    }

    public CatalogEntry getById(String id) {
        return entriesById.get(id);
    }

    public CatalogEntry getByItem(ResourceLocation itemId) {
        return entriesByItem.get(itemId);
    }

    public int getEffectiveBuyPrice(CatalogEntry entry, String season, float dailyMultiplier) {
        float seasonal = SoftIntegrations.getSeasonalMultiplier(season, entry.seasonTag());
        return Math.max(1, Math.round(entry.buyPrice() * seasonal * dailyMultiplier));
    }

    public int getEffectiveSellPriceForStack(ItemStack stack, String season, float dailyMultiplier) {
        if (stack.isEmpty()) {
            return 0;
        }
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        CatalogEntry entry = entriesByItem.get(itemId);
        if (entry != null) {
            float seasonal = SoftIntegrations.getSeasonalMultiplier(season, entry.seasonTag());
            float unitSell = ((float) entry.sellPrice() / Math.max(1, entry.count())) * seasonal * dailyMultiplier;
            return Math.max(1, Math.round(unitSell * stack.getCount()));
        }
        return evaluateFallbackSellValue(stack);
    }

    public static int evaluateFallbackSellValue(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        Rarity rarity = stack.getRarity();
        int perItem = switch (rarity) {
            case COMMON -> 1;
            case UNCOMMON -> 4;
            case RARE -> 10;
            case EPIC -> 25;
        };
        if (stack.getMaxStackSize() == 1) {
            perItem = Math.max(perItem * 3, 6);
        }
        return Math.max(1, perItem * stack.getCount());
    }
}
