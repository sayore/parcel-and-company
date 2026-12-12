package com.parcelco.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.parcelco.blockentity.ParcelStationBlockEntity;
import com.parcelco.economy.ParcelWorldData;
import com.parcelco.item.ShippingManifestItem;
import com.parcelco.logistics.PostalAddress;
import com.parcelco.logistics.StationDispatch;
import com.parcelco.registry.ModItems;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.BlockHitResult;

final class PostalCommands {
    private static final double REACH = 5;

    private PostalCommands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("parcel")
                .then(Commands.literal("city")
                        .then(Commands.argument("city", StringArgumentType.word()).executes(ctx ->
                                assignCity(ctx.getSource().getPlayerOrException(),
                                        StringArgumentType.getString(ctx, "city")))))
                .then(Commands.literal("address")
                        .then(Commands.literal("clear").executes(ctx ->
                                address(ctx.getSource().getPlayerOrException(), null)))
                        .then(Commands.literal("city").then(Commands.argument("city", StringArgumentType.word()).executes(ctx -> {
                            var player = ctx.getSource().getPlayerOrException();
                            String city = StringArgumentType.getString(ctx, "city");
                            return knownCity(player, city) ? address(player,
                                    new PostalAddress(city, PostalAddress.Kind.CITY, null, "")) : 0;
                        })))
                        .then(Commands.literal("player").then(Commands.argument("city", StringArgumentType.word())
                                .then(Commands.argument("recipient", GameProfileArgument.gameProfile()).executes(ctx -> {
                                    var player = ctx.getSource().getPlayerOrException();
                                    String city = StringArgumentType.getString(ctx, "city");
                                    if (!knownCity(player, city)) return 0;
                                    var players = GameProfileArgument.getGameProfiles(ctx, "recipient");
                                    if (players.size() != 1) return fail(player, "parcelco.post.one_recipient");
                                    var target = players.iterator().next();
                                    return address(player, new PostalAddress(city, PostalAddress.Kind.PLAYER,
                                            target.getId(), target.getName()));
                                }))))
                        .then(Commands.literal("villager").then(Commands.argument("city", StringArgumentType.word()).executes(ctx -> {
                            var player = ctx.getSource().getPlayerOrException();
                            String city = PostalAddress.cityKey(StringArgumentType.getString(ctx, "city"));
                            return knownCity(player, city) ? residentAddress(player, city) : 0;
                        }))))
                .then(Commands.literal("send")
                        .then(Commands.argument("city", StringArgumentType.word()).executes(ctx -> {
                            var player = ctx.getSource().getPlayerOrException();
                            var station = stationAtCrosshair(player);
                            if (station == null) return fail(player, "parcelco.post.look_at_station");
                            var record = ParcelWorldData.get(player.server).findStationAt(player.level().dimension(), station.getBlockPos());
                            if (record == null) return fail(player, "parcelco.post.look_at_station");
                            return StationDispatch.send(player, station, record, StringArgumentType.getString(ctx, "city")) ? 1 : 0;
                        }))));
    }

    private static boolean knownCity(ServerPlayer player, String city) {
        if (ParcelWorldData.get(player.server).hasCity(city)) return true;
        fail(player, "parcelco.post.unknown_city");
        return false;
    }

    private static int assignCity(ServerPlayer player, String key) {
        var station = stationAtCrosshair(player);
        if (station == null) return fail(player, "parcelco.post.look_at_station");
        var data = ParcelWorldData.get(player.server);
        var record = data.findStationAt(player.level().dimension(), station.getBlockPos());
        if (record == null || !data.assignCity(record, player, key)) return fail(player, "parcelco.post.city_denied");
        player.sendSystemMessage(Component.translatable("parcelco.post.city_assigned", record.city));
        return 1;
    }

    private static ParcelStationBlockEntity stationAtCrosshair(ServerPlayer player) {
        if (player.pick(REACH, 1, false) instanceof BlockHitResult hit
                && player.serverLevel().getBlockEntity(hit.getBlockPos()) instanceof ParcelStationBlockEntity station) {
            return station;
        }
        return null;
    }

    private static int residentAddress(ServerPlayer player, String city) {
        var start = player.getEyePosition();
        var view = player.getLookAngle().scale(REACH);
        var end = player.pick(REACH, 1, false).getLocation();
        var target = ProjectileUtil.getEntityHitResult(player, start, end,
                player.getBoundingBox().expandTowards(view).inflate(1.0), entity -> entity.isAlive() && entity.isPickable(),
                start.distanceToSqr(end));
        if (target == null || !ParcelWorldData.get(player.server).residentBelongsToCity(target.getEntity(), city)) {
            return fail(player, "parcelco.post.look_at_resident");
        }
        var resident = target.getEntity();
        return address(player, new PostalAddress(city, PostalAddress.Kind.VILLAGER, resident.getUUID(),
                resident.getDisplayName().getString()));
    }

    private static int address(ServerPlayer player, PostalAddress address) {
        var manifest = player.getMainHandItem();
        if (!manifest.is(ModItems.SHIPPING_MANIFEST.get())) return fail(player, "parcelco.post.hold_manifest");
        ShippingManifestItem.setAddress(manifest, address);
        player.sendSystemMessage(address == null ? Component.translatable("parcelco.post.address_cleared")
                : Component.translatable("parcelco.post.address_set", address.city(), address.name()));
        return 1;
    }

    private static int fail(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.translatable(message));
        return 0;
    }
}
