package com.parcelco.item;

import com.parcelco.economy.ParcelWorldData;
import com.parcelco.logistics.PostalAddress;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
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

    public static Optional<PostalAddress> address(ItemStack stack) {
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return PostalAddress.decode(tag.getString("PostalCity"), tag.getString("PostalRecipient"));
    }

    public static void setAddress(ItemStack stack, PostalAddress address) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (address == null) {
                tag.remove("PostalCity");
                tag.remove("PostalRecipient");
            } else {
                tag.putString("PostalCity", address.encodedCity());
                tag.putString("PostalRecipient", address.encodedRecipient());
            }
        });
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        var address = address(stack);
        tooltip.add(address.<Component>map(value -> Component.translatable("parcelco.post.address_set", value.city(), value.name()))
                .orElseGet(() -> Component.translatable("parcelco.post.address_hint")));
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
                            + " @ " + st.pos.toShortString() + " • " + st.city
                            + (incoming > 0 ? " (" + incoming + " unterwegs)" : "")).withStyle(style -> style
                            .withColor(ChatFormatting.AQUA)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                                    "/parcel address city " + st.city))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                    Component.translatable("parcelco.post.address_hint")))));
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
