package com.parcelco.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.parcelco.blockentity.ParcelLabelDeskBlockEntity;
import com.parcelco.blockentity.ParcelStationBlockEntity;
import com.parcelco.demo.DemoWorldBuilder;
import com.parcelco.economy.ParcelWorldData;
import com.parcelco.entity.ParcelCartEntity;
import com.parcelco.network.ModNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

public final class ParcelCommands {
    private ParcelCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        PostalCommands.register(dispatcher);
        dispatcher.register(Commands.literal("parcel")
                .then(Commands.literal("balance").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    ParcelWorldData.PlayerAccount acc = ParcelWorldData.get(player.server).getAccount(player.getUUID());
                    ctx.getSource().sendSuccess(() -> Component.translatable(
                            "parcelco.cmd.balance",
                            acc.credits, acc.reputation, Component.translatable(acc.rankKey())
                    ).withStyle(ChatFormatting.GOLD), false);
                    return 1;
                }))
                .then(Commands.literal("stations").executes(ctx -> {
                    ParcelWorldData data = ParcelWorldData.get(ctx.getSource().getServer());
                    if (data.getAllStations().isEmpty()) {
                        ctx.getSource().sendSuccess(() -> Component.translatable("parcelco.cmd.no_stations"), false);
                        return 0;
                    }
                    for (ParcelWorldData.StationRecord s : data.getAllStations()) {
                        ctx.getSource().sendSuccess(() -> Component.literal(
                                "[" + s.stationId + "] " + s.name + " (" + s.tier + ") @ " + s.pos.toShortString()
                        ).withStyle(ChatFormatting.AQUA), false);
                    }
                    return 1;
                }))
                .then(Commands.literal("spawn_batch").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    ParcelWorldData data = ParcelWorldData.get(player.server);
                    ParcelWorldData.StationRecord nearest = null;
                    double bestDist = Double.MAX_VALUE;
                    for (ParcelWorldData.StationRecord s : data.getAllStations()) {
                        if (s.dimension.equals(player.level().dimension())) {
                            double d = s.pos.distSqr(player.blockPosition());
                            if (d < bestDist) {
                                bestDist = d;
                                nearest = s;
                            }
                        }
                    }
                    if (nearest == null) {
                        ctx.getSource().sendFailure(Component.translatable("parcelco.cmd.no_stations"));
                        return 0;
                    }
                    int count = data.spawnCustomerBatch(player.server, nearest);
                    ParcelWorldData.StationRecord finalNearest = nearest;
                    ctx.getSource().sendSuccess(() -> Component.translatable(
                            "parcelco.cmd.batch_spawned", count, finalNearest.name
                    ).withStyle(ChatFormatting.GREEN), false);
                    return 1;
                }))
                .then(Commands.literal("demo")
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            DemoWorldBuilder.buildDemo(sp.serverLevel(), sp.getUUID());
                            DemoWorldBuilder.equipDemoPlayer(sp);
                            ctx.getSource().sendSuccess(() -> Component.literal("Parcel & Company Demo aufgebaut!").withStyle(ChatFormatting.GREEN), true);
                            return 1;
                        }))
                .then(Commands.literal("audit_tp")
                        .then(Commands.argument("x", DoubleArgumentType.doubleArg())
                                .then(Commands.argument("y", DoubleArgumentType.doubleArg())
                                        .then(Commands.argument("z", DoubleArgumentType.doubleArg())
                                                .then(Commands.argument("yaw", FloatArgumentType.floatArg())
                                                        .then(Commands.argument("pitch", FloatArgumentType.floatArg())
                                                                .executes(ctx -> {
                                                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                                                    sp.teleportTo(sp.serverLevel(),
                                                                            DoubleArgumentType.getDouble(ctx, "x"),
                                                                            DoubleArgumentType.getDouble(ctx, "y"),
                                                                            DoubleArgumentType.getDouble(ctx, "z"),
                                                                            FloatArgumentType.getFloat(ctx, "yaw"),
                                                                            FloatArgumentType.getFloat(ctx, "pitch"));
                                                                    return 1;
                                                                })))))))
                .then(Commands.literal("audit_open")
                        .then(Commands.argument("target", StringArgumentType.word())
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    String target = StringArgumentType.getString(ctx, "target");
                                    ParcelWorldData data = ParcelWorldData.get(sp.server);
                                    int y = data.getDemoGroundY();
                                    if ("station".equals(target)) {
                                        BlockPos pos = new BlockPos(5, y, -6);
                                        if (sp.level().getBlockEntity(pos) instanceof ParcelStationBlockEntity be) {
                                            ParcelWorldData.StationRecord rec = data.findStationAt(sp.level().dimension(), pos);
                                            sp.openMenu(be, pos);
                                            if (rec != null) ModNetworking.sendStationSync(sp, be, rec);
                                        }
                                    } else if ("label_desk".equals(target)) {
                                        BlockPos pos = new BlockPos(10, y, -9);
                                        if (sp.level().getBlockEntity(pos) instanceof ParcelLabelDeskBlockEntity be) {
                                            sp.openMenu(be, pos);
                                        }
                                    } else if ("app".equals(target)) {
                                        ModNetworking.sendOpenShopApp(sp);
                                    } else if ("cart".equals(target)) {
                                        var carts = sp.level().getEntitiesOfClass(ParcelCartEntity.class, new AABB(-10, y - 2, -2, 10, y + 6, 10));
                                        if (!carts.isEmpty()) {
                                            ParcelCartEntity cart = carts.get(0);
                                            sp.openMenu(cart, buf -> buf.writeVarInt(cart.getId()));
                                            ModNetworking.sendCartSync(sp, cart);
                                        }
                                    }
                                    return 1;
                                })))
                .then(Commands.literal("flash_deal")
                        .executes(ctx -> {
                            int n = ParcelWorldData.get(ctx.getSource().getServer()).triggerFlashDeals(ctx.getSource().getServer(), true);
                            ctx.getSource().sendSuccess(() -> Component.literal("⚡ " + n + " Blitzangebote gestartet!").withStyle(ChatFormatting.GOLD), true);
                            return n;
                        }))
                .then(Commands.literal("restock")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> {
                            ParcelWorldData data = ParcelWorldData.get(ctx.getSource().getServer());
                            long day = ctx.getSource().getServer().overworld().getDayTime() / 24000L;
                            data.refreshDailyMarket(ctx.getSource().getServer().overworld(), day);
                            ctx.getSource().sendSuccess(() -> Component.translatable("parcelco.cmd.restocked").withStyle(ChatFormatting.GREEN), true);
                            return 1;
                        }))
                .then(Commands.literal("credits")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("add")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(-100000, 100000))
                                                .executes(ctx -> {
                                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                                    int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                                    ParcelWorldData.get(ctx.getSource().getServer()).addCredits(target.getUUID(), amount);
                                                    ctx.getSource().sendSuccess(() -> Component.literal("Added " + amount + " C to " + target.getName().getString()), true);
                                                    return 1;
                                                })))))
                .then(Commands.literal("reputation")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("add")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(-10000, 10000))
                                                .executes(ctx -> {
                                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                                    int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                                    ParcelWorldData.get(ctx.getSource().getServer()).addReputation(target.getUUID(), amount);
                                                    ctx.getSource().sendSuccess(() -> Component.literal("Added " + amount + " Rep to " + target.getName().getString()), true);
                                                    return 1;
                                                }))))));
    }
}
