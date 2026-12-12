package com.parcelco.item;

import com.parcelco.economy.ParcelWorldData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class ShippingManifestItem extends Item {
    public ShippingManifestItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
        ItemStack stack = player.getItemInHand(usedHand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ParcelWorldData data = ParcelWorldData.get(sp.server);
            ParcelWorldData.PlayerAccount acc = data.getAccount(sp.getUUID());
            sp.sendSystemMessage(Component.translatable(
                    "parcelco.cmd.balance", acc.credits, acc.reputation, Component.translatable(acc.rankKey())
            ).withStyle(ChatFormatting.GOLD));
            if (data.getAllStations().isEmpty()) {
                sp.sendSystemMessage(Component.translatable("parcelco.cmd.no_stations").withStyle(ChatFormatting.GRAY));
            } else {
                for (ParcelWorldData.StationRecord st : data.getAllStations()) {
                    int incoming = data.getShipmentsForStation(st.stationId).size();
                    sp.sendSystemMessage(Component.literal(" • [" + st.stationId + "] " + st.name
                            + " @ " + st.pos.toShortString()
                            + (incoming > 0 ? " (" + incoming + " unterwegs)" : "")).withStyle(ChatFormatting.AQUA));
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
