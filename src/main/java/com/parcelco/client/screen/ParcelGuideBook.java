package com.parcelco.client.screen;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class ParcelGuideBook {
    private ParcelGuideBook() {
    }

    public static void open() {
        var pages = List.of(page("start"), page("orders"), page("handle"), page("dispatch"), page("storage"), page("cities"), page("address"));
        Minecraft.getInstance().setScreen(new BookViewScreen(new BookViewScreen.BookAccess(pages)));
    }

    private static Component page(String topic) {
        String key = "parcelco.guide." + topic;
        return Component.empty()
                .append(Component.translatable(key + ".title").withStyle(ChatFormatting.BOLD, ChatFormatting.DARK_RED))
                .append("\n\n")
                .append(Component.translatable(key + ".body"));
    }
}
