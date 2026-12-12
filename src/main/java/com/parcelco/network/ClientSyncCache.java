package com.parcelco.network;

import java.util.ArrayList;
import java.util.List;

/**
 * Holds the latest server-synced snapshot for the currently open Parcel Station, Parazon App, or Parcel Cart screen.
 */
public final class ClientSyncCache {
    public record CatalogSnapshot(
            String id, String itemId, int count, int buyPrice, int originalBuyPrice, int discountPercent,
            int sellPrice, int remainingStock, int deliveryDays, String category, int minRep, String seasonTag
    ) {}

    public record FlashDealSnapshot(
            String catalogId, String itemId, int count, int originalPrice, int dealPrice, int discountPercent, int secondsRemaining
    ) {}

    public record ShipmentSnapshot(String summary, int secondsRemaining, int parcelCount) {}

    public record ContractSnapshot(String id, String household, String zoneName, String itemId, int count, int rewardCredits, int rewardRep) {}

    public record StationSummary(String id, String name, String tier, String posText) {}

    public static int credits = 0;
    public static int reputation = 0;
    public static String rankKey = "parcelco.rank.apprentice";
    public static String seasonName = "NONE";
    public static String stationId = "";
    public static String stationName = "";
    public static boolean isPostOffice = false;
    public static boolean autoBatches = true;
    public static List<CatalogSnapshot> catalog = new ArrayList<>();
    public static List<FlashDealSnapshot> flashDeals = new ArrayList<>();
    public static List<ShipmentSnapshot> shipments = new ArrayList<>();
    public static List<ContractSnapshot> contracts = new ArrayList<>();
    public static List<StationSummary> stations = new ArrayList<>();

    public static int cartEntityId = -1;
    public static boolean cartFollowing = false;
    public static int cartTransitSeconds = 0;

    private ClientSyncCache() {
    }
}
