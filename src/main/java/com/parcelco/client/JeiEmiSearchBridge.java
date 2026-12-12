package com.parcelco.client;

import net.neoforged.fml.ModList;

import java.lang.reflect.Method;

/**
 * Reflection-safe two-way search bridge between our Parazon UI search bars and EMI / JEI.
 * Zero hard runtime dependency on either mod.
 */
public final class JeiEmiSearchBridge {
    public static boolean syncEnabled = true;

    private static boolean emiResolved = false;
    private static Method emiGetSearch = null;
    private static Method emiSetSearch = null;
    private static Method emiIsFocused = null;

    private JeiEmiSearchBridge() {
    }

    public static boolean isAvailable() {
        return ModList.get().isLoaded("emi") || ModList.get().isLoaded("jei");
    }

    private static void ensureEmi() {
        if (emiResolved) return;
        emiResolved = true;
        if (!ModList.get().isLoaded("emi")) return;
        try {
            Class<?> api = Class.forName("dev.emi.emi.api.EmiApi");
            emiGetSearch = api.getMethod("getSearchText");
            emiSetSearch = api.getMethod("setSearchText", String.class);
            emiIsFocused = api.getMethod("isSearchFocused");
        } catch (Throwable ignored) {
        }
    }

    public static String getExternalSearch() {
        if (!syncEnabled) return "";
        ensureEmi();
        if (emiGetSearch != null) {
            try {
                Object val = emiGetSearch.invoke(null);
                if (val instanceof String s && !s.isEmpty()) return s;
            } catch (Throwable ignored) {
            }
        }
        if (ModList.get().isLoaded("jei")) {
            try {
                Class<?> plugin = Class.forName("com.parcelco.integration.jei.ParcelJeiPlugin");
                Method m = plugin.getMethod("getFilterText");
                Object val = m.invoke(null);
                if (val instanceof String s) return s;
            } catch (Throwable ignored) {
            }
        }
        return "";
    }

    public static boolean isExternalFocused() {
        ensureEmi();
        if (emiIsFocused != null) {
            try {
                Object val = emiIsFocused.invoke(null);
                if (val instanceof Boolean b && b) return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    public static void setExternalSearch(String query) {
        if (!syncEnabled) return;
        String safe = query == null ? "" : query;
        ensureEmi();
        if (emiSetSearch != null) {
            try {
                emiSetSearch.invoke(null, safe);
            } catch (Throwable ignored) {
            }
        }
        if (ModList.get().isLoaded("jei")) {
            try {
                Class<?> plugin = Class.forName("com.parcelco.integration.jei.ParcelJeiPlugin");
                Method m = plugin.getMethod("setFilterText", String.class);
                m.invoke(null, safe);
            } catch (Throwable ignored) {
            }
        }
    }
}
