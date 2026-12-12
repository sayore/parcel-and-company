package com.parcelco.integration;

import com.parcelco.logistics.ParcelZone;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Reflection-safe soft integrations for Serene Seasons and MCA Reborn.
 * Never introduces hard compile or runtime dependencies.
 */
public final class SoftIntegrations {
    private static boolean seasonChecked = false;
    private static Method seasonGetStateMethod = null;
    private static Method seasonGetSeasonMethod = null;

    public record HouseholdProfile(String displayName, ParcelZone zone) {
    }

    private static final List<HouseholdProfile> DEFAULT_HOUSEHOLDS = List.of(
            new HouseholdProfile("Elara – Bäckerin (Haushalt 014, Lindenbrook)", ParcelZone.LINDENBROOK),
            new HouseholdProfile("Arthur – Schmied (Haushalt 008, Lindenbrook)", ParcelZone.LINDENBROOK),
            new HouseholdProfile("Familie Winter (Haushalt 021, Lindenbrook)", ParcelZone.LINDENBROOK),
            new HouseholdProfile("Kapitän Sorin (Hafenamt, Harborward)", ParcelZone.HARBORWARD),
            new HouseholdProfile("Händlerin Lin (Kai 3, Harborward)", ParcelZone.HARBORWARD),
            new HouseholdProfile("Meisterin Kael (Werkstatt, Highpeak)", ParcelZone.HIGHPEAK),
            new HouseholdProfile("Archivar Bram (Observatorium, Highpeak)", ParcelZone.HIGHPEAK),
            new HouseholdProfile("Müller Hannes (Mühle, Millvale)", ParcelZone.MILLVALE),
            new HouseholdProfile("Kräuterfrau Mira (Hof 05, Millvale)", ParcelZone.MILLVALE)
    );

    private SoftIntegrations() {
    }

    public static String getCurrentSeason(Level level) {
        if (level == null) {
            return "NONE";
        }
        if (!seasonChecked) {
            seasonChecked = true;
            try {
                Class<?> helper = Class.forName("sereneseasons.api.season.SeasonHelper");
                seasonGetStateMethod = helper.getMethod("getSeasonState", Level.class);
                Class<?> stateClass = Class.forName("sereneseasons.api.season.ISeasonState");
                seasonGetSeasonMethod = stateClass.getMethod("getSeason");
            } catch (Throwable ignored) {
                seasonGetStateMethod = null;
                seasonGetSeasonMethod = null;
            }
        }
        if (seasonGetStateMethod == null || seasonGetSeasonMethod == null) {
            return "NONE";
        }
        try {
            Object state = seasonGetStateMethod.invoke(null, level);
            if (state != null) {
                Object season = seasonGetSeasonMethod.invoke(state);
                if (season != null) {
                    return season.toString().toUpperCase();
                }
            }
        } catch (Throwable ignored) {
        }
        return "NONE";
    }

    public static float getSeasonalMultiplier(String season, String seasonTag) {
        if (season == null || seasonTag == null || season.equals("NONE") || seasonTag.equals("NONE")) {
            return 1.0f;
        }
        return switch (seasonTag.toUpperCase()) {
            case "WINTER_FUEL" -> season.equals("WINTER") ? 1.25f : (season.equals("SUMMER") ? 0.90f : 1.0f);
            case "SPRING_CROP" -> season.equals("SPRING") ? 1.20f : 1.0f;
            case "SUMMER_CHILLED" -> season.equals("SUMMER") ? 1.20f : (season.equals("WINTER") ? 0.92f : 1.0f);
            case "AUTUMN_HARVEST" -> season.equals("AUTUMN") ? 1.15f : 1.0f;
            default -> 1.0f;
        };
    }

    public static boolean isMcaResidentAt(Entity entity, BlockPos station) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (!"mca".equals(id.getNamespace()) || !(entity instanceof net.minecraft.world.entity.npc.Villager)) return false;
        try {
            Object residency = entity.getClass().getMethod("getResidency").invoke(entity);
            Object result = residency.getClass().getMethod("getHomeVillage").invoke(residency);
            if (!(result instanceof java.util.Optional<?> village) || village.isEmpty()) return false;
            Object home = village.get();
            Class<?> villageType = home.getClass();
            var withinBorder = villageType.getMethod("isWithinBorder", BlockPos.class, int.class);
            int margin = villageType.getField("BORDER_MARGIN").getInt(null);
            return Boolean.TRUE.equals(villageType.getMethod("isVillage").invoke(home))
                    && Boolean.TRUE.equals(withinBorder.invoke(home, station, margin))
                    && Boolean.TRUE.equals(withinBorder.invoke(home, entity.blockPosition(), margin));
        } catch (ReflectiveOperationException | LinkageError incompatibleMcaVersion) {
            return false;
        }
    }

    public static HouseholdProfile pickHousehold(ServerLevel level, BlockPos nearPos, RandomSource random) {
        List<HouseholdProfile> pool = new ArrayList<>(DEFAULT_HOUSEHOLDS);
        if (level != null && nearPos != null) {
            try {
                AABB box = new AABB(nearPos).inflate(96.0);
                List<Entity> nearby = level.getEntities((Entity) null, box, e -> {
                    ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
                    return key != null && "mca".equals(key.getNamespace()) && key.getPath().contains("villager");
                });
                for (Entity villager : nearby) {
                    String name = villager.getDisplayName().getString();
                    if (name != null && !name.isBlank()) {
                        ParcelZone zone = ParcelZone.values()[Math.abs(villager.getUUID().hashCode()) % ParcelZone.values().length];
                        pool.add(new HouseholdProfile(name + " (Dorfbewohner)", zone));
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return pool.get(random.nextInt(pool.size()));
    }
}
