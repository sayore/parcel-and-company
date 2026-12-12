package com.parcelco;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ParcelConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue STARTER_CREDITS;
    public static final ModConfigSpec.IntValue DELIVERY_SECONDS_PER_DAY;
    public static final ModConfigSpec.IntValue MORNING_DELIVERY_TICK;
    public static final ModConfigSpec.IntValue EVENING_DELIVERY_TICK;
    public static final ModConfigSpec.IntValue CART_DISPATCH_BONUS_PERCENT;
    public static final ModConfigSpec.BooleanValue ENABLE_AUTO_CUSTOMER_BATCHES;
    public static final ModConfigSpec.IntValue CART_TRANSIT_SECONDS;
    public static final ModConfigSpec.IntValue FLASH_DEAL_INTERVAL_SECONDS;
    public static final ModConfigSpec.IntValue FLASH_DEAL_DURATION_SECONDS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("economy");
        STARTER_CREDITS = builder
                .comment("Starting Credits granted to each new player.")
                .defineInRange("starterCredits", 100, 0, 100000);
        CART_DISPATCH_BONUS_PERCENT = builder
                .comment("Percentage bonus applied when dispatching parcels via a physical Parcel Cart.")
                .defineInRange("cartDispatchBonusPercent", 15, 0, 200);
        builder.pop();

        builder.push("logistics");
        DELIVERY_SECONDS_PER_DAY = builder
                .comment("Real-time seconds per 1 catalog delivery day unit.")
                .defineInRange("deliverySecondsPerDay", 30, 5, 1200);
        CART_TRANSIT_SECONDS = builder
                .comment("Real-time seconds for a dispatched Parcel Cart to complete its trip.")
                .defineInRange("cartTransitSeconds", 20, 5, 600);
        MORNING_DELIVERY_TICK = builder
                .comment("Daytime tick (0-23999) when morning customer parcel batches arrive.")
                .defineInRange("morningDeliveryTick", 1000, 0, 23999);
        EVENING_DELIVERY_TICK = builder
                .comment("Daytime tick (0-23999) when evening customer parcel batches arrive.")
                .defineInRange("eveningDeliveryTick", 13000, 0, 23999);
        ENABLE_AUTO_CUSTOMER_BATCHES = builder
                .comment("Whether stations automatically receive morning and evening customer parcel batches.")
                .define("enableAutoCustomerBatches", true);
        FLASH_DEAL_INTERVAL_SECONDS = builder
                .comment("Seconds between spontaneous Parazon Flash Deals (Blitzangebote).")
                .defineInRange("flashDealIntervalSeconds", 300, 30, 7200);
        FLASH_DEAL_DURATION_SECONDS = builder
                .comment("How long each spontaneous Flash Deal stays active in seconds.")
                .defineInRange("flashDealDurationSeconds", 240, 30, 3600);
        builder.pop();

        SPEC = builder.build();
    }

    private ParcelConfig() {
    }
}
