package com.parcelco.network;

import com.parcelco.ParcelCoMod;
import com.parcelco.ParcelConfig;
import com.parcelco.block.ParcelShelterBlock;
import com.parcelco.blockentity.ParcelLabelDeskBlockEntity;
import com.parcelco.blockentity.ParcelStationBlockEntity;
import com.parcelco.economy.CatalogEntry;
import com.parcelco.economy.CatalogManager;
import com.parcelco.economy.ParcelWorldData;
import com.parcelco.entity.ParcelCartEntity;
import com.parcelco.integration.SoftIntegrations;
import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.logistics.ParcelStage;
import com.parcelco.logistics.ParcelZone;
import com.parcelco.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ModNetworking {
    private ModNetworking() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar reg = event.registrar("1");
        reg.playToServer(C2SPlaceOrderPayload.TYPE, C2SPlaceOrderPayload.STREAM_CODEC, ModNetworking::handlePlaceOrder);
        reg.playToServer(C2SRemoteOrderPayload.TYPE, C2SRemoteOrderPayload.STREAM_CODEC, ModNetworking::handleRemoteOrder);
        reg.playToServer(C2SSellItemsPayload.TYPE, C2SSellItemsPayload.STREAM_CODEC, ModNetworking::handleSellItems);
        reg.playToServer(C2SStationActionPayload.TYPE, C2SStationActionPayload.STREAM_CODEC, ModNetworking::handleStationAction);
        reg.playToServer(C2SLabelDeskActionPayload.TYPE, C2SLabelDeskActionPayload.STREAM_CODEC, ModNetworking::handleLabelDeskAction);
        reg.playToServer(C2SCartActionPayload.TYPE, C2SCartActionPayload.STREAM_CODEC, ModNetworking::handleCartAction);
        reg.playToClient(S2CStationSyncPayload.TYPE, S2CStationSyncPayload.STREAM_CODEC, ModNetworking::handleStationSync);
        reg.playToClient(S2COpenShopAppPayload.TYPE, S2COpenShopAppPayload.STREAM_CODEC, ModNetworking::handleOpenShopApp);
        reg.playToClient(S2CCartSyncPayload.TYPE, S2CCartSyncPayload.STREAM_CODEC, ModNetworking::handleCartSync);
    }

    // --- Payloads ---

    public record C2SPlaceOrderPayload(BlockPos stationPos, Map<String, Integer> cart) implements CustomPacketPayload {
        public static final Type<C2SPlaceOrderPayload> TYPE = new Type<>(ParcelCoMod.id("place_order"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SPlaceOrderPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public C2SPlaceOrderPayload decode(RegistryFriendlyByteBuf buf) {
                BlockPos pos = buf.readBlockPos();
                int size = buf.readVarInt();
                Map<String, Integer> map = new LinkedHashMap<>();
                for (int i = 0; i < size; i++) {
                    map.put(buf.readUtf(64), buf.readVarInt());
                }
                return new C2SPlaceOrderPayload(pos, map);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, C2SPlaceOrderPayload p) {
                buf.writeBlockPos(p.stationPos);
                buf.writeVarInt(p.cart.size());
                for (Map.Entry<String, Integer> e : p.cart.entrySet()) {
                    buf.writeUtf(e.getKey(), 64);
                    buf.writeVarInt(e.getValue());
                }
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record C2SRemoteOrderPayload(String targetStationId, Map<String, Integer> cart) implements CustomPacketPayload {
        public static final Type<C2SRemoteOrderPayload> TYPE = new Type<>(ParcelCoMod.id("remote_order"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SRemoteOrderPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public C2SRemoteOrderPayload decode(RegistryFriendlyByteBuf buf) {
                String stId = buf.readUtf(32);
                int size = buf.readVarInt();
                Map<String, Integer> map = new LinkedHashMap<>();
                for (int i = 0; i < size; i++) {
                    map.put(buf.readUtf(64), buf.readVarInt());
                }
                return new C2SRemoteOrderPayload(stId, map);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, C2SRemoteOrderPayload p) {
                buf.writeUtf(p.targetStationId, 32);
                buf.writeVarInt(p.cart.size());
                for (Map.Entry<String, Integer> e : p.cart.entrySet()) {
                    buf.writeUtf(e.getKey(), 64);
                    buf.writeVarInt(e.getValue());
                }
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record S2COpenShopAppPayload(boolean openScreen) implements CustomPacketPayload {
        public static final Type<S2COpenShopAppPayload> TYPE = new Type<>(ParcelCoMod.id("open_shop_app"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2COpenShopAppPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public S2COpenShopAppPayload decode(RegistryFriendlyByteBuf buf) {
                return new S2COpenShopAppPayload(buf.readBoolean());
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, S2COpenShopAppPayload p) {
                buf.writeBoolean(p.openScreen);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record C2SSellItemsPayload(BlockPos stationPos, boolean packAsParcel) implements CustomPacketPayload {
        public static final Type<C2SSellItemsPayload> TYPE = new Type<>(ParcelCoMod.id("sell_items"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SSellItemsPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public C2SSellItemsPayload decode(RegistryFriendlyByteBuf buf) {
                return new C2SSellItemsPayload(buf.readBlockPos(), buf.readBoolean());
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, C2SSellItemsPayload p) {
                buf.writeBlockPos(p.stationPos);
                buf.writeBoolean(p.packAsParcel);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record C2SStationActionPayload(BlockPos stationPos, String action, String arg) implements CustomPacketPayload {
        public static final Type<C2SStationActionPayload> TYPE = new Type<>(ParcelCoMod.id("station_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SStationActionPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public C2SStationActionPayload decode(RegistryFriendlyByteBuf buf) {
                return new C2SStationActionPayload(buf.readBlockPos(), buf.readUtf(32), buf.readUtf(64));
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, C2SStationActionPayload p) {
                buf.writeBlockPos(p.stationPos);
                buf.writeUtf(p.action, 32);
                buf.writeUtf(p.arg, 64);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record C2SLabelDeskActionPayload(BlockPos pos, String action, String targetStationId) implements CustomPacketPayload {
        public static final Type<C2SLabelDeskActionPayload> TYPE = new Type<>(ParcelCoMod.id("label_desk_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SLabelDeskActionPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public C2SLabelDeskActionPayload decode(RegistryFriendlyByteBuf buf) {
                return new C2SLabelDeskActionPayload(buf.readBlockPos(), buf.readUtf(32), buf.readUtf(32));
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, C2SLabelDeskActionPayload p) {
                buf.writeBlockPos(p.pos);
                buf.writeUtf(p.action, 32);
                buf.writeUtf(p.targetStationId, 32);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record C2SCartActionPayload(int entityId, String action, String targetStationId, boolean parkAtTarget) implements CustomPacketPayload {
        public static final Type<C2SCartActionPayload> TYPE = new Type<>(ParcelCoMod.id("cart_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SCartActionPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public C2SCartActionPayload decode(RegistryFriendlyByteBuf buf) {
                return new C2SCartActionPayload(buf.readVarInt(), buf.readUtf(32), buf.readUtf(32), buf.readBoolean());
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, C2SCartActionPayload p) {
                buf.writeVarInt(p.entityId);
                buf.writeUtf(p.action, 32);
                buf.writeUtf(p.targetStationId, 32);
                buf.writeBoolean(p.parkAtTarget);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record S2CStationSyncPayload(
            int credits, int reputation, String rankKey, String seasonName,
            String stationId, String stationName, boolean isPostOffice, boolean autoBatches,
            List<ClientSyncCache.CatalogSnapshot> catalog,
            List<ClientSyncCache.FlashDealSnapshot> flashDeals,
            List<ClientSyncCache.ShipmentSnapshot> shipments,
            List<ClientSyncCache.ContractSnapshot> contracts,
            List<ClientSyncCache.StationSummary> stations
    ) implements CustomPacketPayload {
        public static final Type<S2CStationSyncPayload> TYPE = new Type<>(ParcelCoMod.id("station_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CStationSyncPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public S2CStationSyncPayload decode(RegistryFriendlyByteBuf buf) {
                int credits = buf.readVarInt();
                int rep = buf.readVarInt();
                String rank = buf.readUtf(64);
                String season = buf.readUtf(32);
                String stId = buf.readUtf(32);
                String stName = buf.readUtf(64);
                boolean po = buf.readBoolean();
                boolean auto = buf.readBoolean();

                int cLen = buf.readVarInt();
                List<ClientSyncCache.CatalogSnapshot> cat = new ArrayList<>(cLen);
                for (int i = 0; i < cLen; i++) {
                    cat.add(new ClientSyncCache.CatalogSnapshot(
                            buf.readUtf(64), buf.readUtf(128), buf.readVarInt(),
                            buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                            buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                            buf.readUtf(32), buf.readVarInt(), buf.readUtf(32)
                    ));
                }
                int fdLen = buf.readVarInt();
                List<ClientSyncCache.FlashDealSnapshot> deals = new ArrayList<>(fdLen);
                for (int i = 0; i < fdLen; i++) {
                    deals.add(new ClientSyncCache.FlashDealSnapshot(
                            buf.readUtf(64), buf.readUtf(128), buf.readVarInt(),
                            buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()
                    ));
                }
                int shLen = buf.readVarInt();
                List<ClientSyncCache.ShipmentSnapshot> ships = new ArrayList<>(shLen);
                for (int i = 0; i < shLen; i++) {
                    ships.add(new ClientSyncCache.ShipmentSnapshot(buf.readUtf(96), buf.readVarInt(), buf.readVarInt()));
                }
                int ctLen = buf.readVarInt();
                List<ClientSyncCache.ContractSnapshot> cts = new ArrayList<>(ctLen);
                for (int i = 0; i < ctLen; i++) {
                    cts.add(new ClientSyncCache.ContractSnapshot(
                            buf.readUtf(32), buf.readUtf(96), buf.readUtf(32), buf.readUtf(128),
                            buf.readVarInt(), buf.readVarInt(), buf.readVarInt()
                    ));
                }
                int stLen = buf.readVarInt();
                List<ClientSyncCache.StationSummary> sts = new ArrayList<>(stLen);
                for (int i = 0; i < stLen; i++) {
                    sts.add(new ClientSyncCache.StationSummary(buf.readUtf(32), buf.readUtf(64), buf.readUtf(32), buf.readUtf(32)));
                }
                return new S2CStationSyncPayload(credits, rep, rank, season, stId, stName, po, auto, cat, deals, ships, cts, sts);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, S2CStationSyncPayload p) {
                buf.writeVarInt(p.credits);
                buf.writeVarInt(p.reputation);
                buf.writeUtf(p.rankKey, 64);
                buf.writeUtf(p.seasonName, 32);
                buf.writeUtf(p.stationId, 32);
                buf.writeUtf(p.stationName, 64);
                buf.writeBoolean(p.isPostOffice);
                buf.writeBoolean(p.autoBatches);

                buf.writeVarInt(p.catalog.size());
                for (var c : p.catalog) {
                    buf.writeUtf(c.id(), 64);
                    buf.writeUtf(c.itemId(), 128);
                    buf.writeVarInt(c.count());
                    buf.writeVarInt(c.buyPrice());
                    buf.writeVarInt(c.originalBuyPrice());
                    buf.writeVarInt(c.discountPercent());
                    buf.writeVarInt(c.sellPrice());
                    buf.writeVarInt(c.remainingStock());
                    buf.writeVarInt(c.deliveryDays());
                    buf.writeUtf(c.category(), 32);
                    buf.writeVarInt(c.minRep());
                    buf.writeUtf(c.seasonTag(), 32);
                }
                buf.writeVarInt(p.flashDeals.size());
                for (var d : p.flashDeals) {
                    buf.writeUtf(d.catalogId(), 64);
                    buf.writeUtf(d.itemId(), 128);
                    buf.writeVarInt(d.count());
                    buf.writeVarInt(d.originalPrice());
                    buf.writeVarInt(d.dealPrice());
                    buf.writeVarInt(d.discountPercent());
                    buf.writeVarInt(d.secondsRemaining());
                }
                buf.writeVarInt(p.shipments.size());
                for (var s : p.shipments) {
                    buf.writeUtf(s.summary(), 96);
                    buf.writeVarInt(s.secondsRemaining());
                    buf.writeVarInt(s.parcelCount());
                }
                buf.writeVarInt(p.contracts.size());
                for (var c : p.contracts) {
                    buf.writeUtf(c.id(), 32);
                    buf.writeUtf(c.household(), 96);
                    buf.writeUtf(c.zoneName(), 32);
                    buf.writeUtf(c.itemId(), 128);
                    buf.writeVarInt(c.count());
                    buf.writeVarInt(c.rewardCredits());
                    buf.writeVarInt(c.rewardRep());
                }
                buf.writeVarInt(p.stations.size());
                for (var s : p.stations) {
                    buf.writeUtf(s.id(), 32);
                    buf.writeUtf(s.name(), 64);
                    buf.writeUtf(s.tier(), 32);
                    buf.writeUtf(s.posText(), 32);
                }
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record S2CCartSyncPayload(
            int entityId, boolean following, int payoutPreview, List<ClientSyncCache.StationSummary> stations
    ) implements CustomPacketPayload {
        public static final Type<S2CCartSyncPayload> TYPE = new Type<>(ParcelCoMod.id("cart_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CCartSyncPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public S2CCartSyncPayload decode(RegistryFriendlyByteBuf buf) {
                int id = buf.readVarInt();
                boolean following = buf.readBoolean();
                int payout = buf.readVarInt();
                int len = buf.readVarInt();
                List<ClientSyncCache.StationSummary> sts = new ArrayList<>(len);
                for (int i = 0; i < len; i++) {
                    sts.add(new ClientSyncCache.StationSummary(buf.readUtf(32), buf.readUtf(64), buf.readUtf(32), buf.readUtf(32)));
                }
                return new S2CCartSyncPayload(id, following, payout, sts);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, S2CCartSyncPayload p) {
                buf.writeVarInt(p.entityId);
                buf.writeBoolean(p.following);
                buf.writeVarInt(p.payoutPreview);
                buf.writeVarInt(p.stations.size());
                for (var s : p.stations) {
                    buf.writeUtf(s.id(), 32);
                    buf.writeUtf(s.name(), 64);
                    buf.writeUtf(s.tier(), 32);
                    buf.writeUtf(s.posText(), 32);
                }
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // --- Sync Senders ---

    public static void sendOpenShopApp(ServerPlayer player) {
        ParcelWorldData data = ParcelWorldData.get(player.server);
        ParcelWorldData.StationRecord first = data.getAllStations().stream().findFirst().orElse(null);
        sendStationSync(player, null, first);
        PacketDistributor.sendToPlayer(player, new S2COpenShopAppPayload(true));
    }

    public static void sendStationSync(ServerPlayer player, ParcelStationBlockEntity be, ParcelWorldData.StationRecord record) {
        ParcelWorldData data = ParcelWorldData.get(player.server);
        ParcelWorldData.PlayerAccount acc = data.getAccount(player.getUUID());
        String season = SoftIntegrations.getCurrentSeason(player.level());
        long now = player.server.overworld().getGameTime();

        List<ClientSyncCache.CatalogSnapshot> cat = new ArrayList<>();
        List<ClientSyncCache.FlashDealSnapshot> deals = new ArrayList<>();
        for (CatalogEntry e : CatalogManager.INSTANCE.getAllEntries()) {
            float mult = data.getDailyMultiplier(e.id());
            int baseBuy = CatalogManager.INSTANCE.getEffectiveBuyPrice(e, season, mult);
            int disc = data.getActiveFlashDiscount(e.id(), now);
            int finalBuy = disc > 0 ? Math.max(1, Math.round(baseBuy * (100 - disc) / 100.0f)) : baseBuy;
            cat.add(new ClientSyncCache.CatalogSnapshot(
                    e.id(), e.itemId().toString(), e.count(),
                    finalBuy, baseBuy, disc,
                    Math.max(1, Math.round(e.sellPrice() * SoftIntegrations.getSeasonalMultiplier(season, e.seasonTag()) * mult)),
                    data.getRemainingStock(e), e.deliveryDays(), e.category(), e.minReputation(), e.seasonTag()
            ));
        }
        for (ParcelWorldData.FlashDeal fd : data.getActiveFlashDeals(now)) {
            CatalogEntry e = CatalogManager.INSTANCE.getById(fd.catalogId());
            if (e != null) {
                int baseBuy = CatalogManager.INSTANCE.getEffectiveBuyPrice(e, season, data.getDailyMultiplier(e.id()));
                int dealBuy = Math.max(1, Math.round(baseBuy * (100 - fd.discountPercent()) / 100.0f));
                int secs = (int) Math.max(0, (fd.expiresGameTime() - now) / 20L);
                deals.add(new ClientSyncCache.FlashDealSnapshot(e.id(), e.itemId().toString(), e.count(), baseBuy, dealBuy, fd.discountPercent(), secs));
            }
        }
        List<ClientSyncCache.ShipmentSnapshot> ships = new ArrayList<>();
        if (record != null) {
            for (ParcelWorldData.PendingShipment s : data.getShipmentsForStation(record.stationId)) {
                int secs = (int) Math.max(0, (s.arrivalGameTime() - now) / 20L);
                ships.add(new ClientSyncCache.ShipmentSnapshot(s.summary(), secs, s.parcels().size()));
            }
        }
        List<ClientSyncCache.ContractSnapshot> cts = new ArrayList<>();
        for (ParcelWorldData.DeliveryContract c : data.getActiveContracts()) {
            cts.add(new ClientSyncCache.ContractSnapshot(c.contractId, c.householdName, c.zone.getSerializedName(),
                    c.itemId.toString(), c.count, c.rewardCredits, c.rewardReputation));
        }
        List<ClientSyncCache.StationSummary> sts = new ArrayList<>();
        for (ParcelWorldData.StationRecord r : data.getAllStations()) {
            sts.add(new ClientSyncCache.StationSummary(r.stationId, r.name, r.tier.name(), r.pos.toShortString()));
        }

        PacketDistributor.sendToPlayer(player, new S2CStationSyncPayload(
                acc.credits, acc.reputation, acc.rankKey(), season,
                record != null ? record.stationId : "",
                record != null ? record.name : "",
                record != null && record.tier == ParcelWorldData.StationTier.POST_OFFICE,
                record == null || record.autoBatches,
                cat, deals, ships, cts, sts
        ));
    }

    public static void sendCartSync(ServerPlayer player, ParcelCartEntity cart) {
        ParcelWorldData data = ParcelWorldData.get(player.server);
        List<ClientSyncCache.StationSummary> sts = new ArrayList<>();
        for (ParcelWorldData.StationRecord r : data.getAllStations()) {
            sts.add(new ClientSyncCache.StationSummary(r.stationId, r.name, r.tier.name(), r.pos.toShortString()));
        }
        PacketDistributor.sendToPlayer(player, new S2CCartSyncPayload(
                cart.getId(), cart.isFollowingOwner(), cart.getEstimatedPayoutWithBonus(), sts
        ));
    }

    // --- Handlers ---

    private static void handlePlaceOrder(C2SPlaceOrderPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            if (!(sp.level().getBlockEntity(payload.stationPos()) instanceof ParcelStationBlockEntity be)) return;
            ParcelWorldData data = ParcelWorldData.get(sp.server);
            ParcelWorldData.StationRecord record = data.findStationAt(sp.level().dimension(), payload.stationPos());
            if (record == null) return;
            executeOrder(sp, data, record, payload.cart());
            sendStationSync(sp, be, record);
        });
    }

    private static void handleRemoteOrder(C2SRemoteOrderPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            ParcelWorldData data = ParcelWorldData.get(sp.server);
            ParcelWorldData.StationRecord record = data.getStation(payload.targetStationId());
            if (record == null) {
                record = data.getAllStations().stream().findFirst().orElse(null);
            }
            if (record == null) {
                sp.sendSystemMessage(Component.translatable("parcelco.cmd.no_stations").withStyle(ChatFormatting.RED));
                return;
            }
            executeOrder(sp, data, record, payload.cart());
            sendStationSync(sp, null, record);
        });
    }

    private static void executeOrder(ServerPlayer sp, ParcelWorldData data, ParcelWorldData.StationRecord record, Map<String, Integer> cart) {
        String season = SoftIntegrations.getCurrentSeason(sp.level());
        long now = sp.server.overworld().getGameTime();
        ParcelWorldData.PlayerAccount acc = data.getAccount(sp.getUUID());
        int totalCost = 0;
        int maxDays = 1;
        List<ParcelData> orderParcels = new ArrayList<>();

        for (Map.Entry<String, Integer> entryReq : cart.entrySet()) {
            int qty = entryReq.getValue();
            if (qty <= 0) continue;
            CatalogEntry entry = CatalogManager.INSTANCE.getById(entryReq.getKey());
            if (entry == null || acc.reputation < entry.minReputation()) continue;
            if (data.getRemainingStock(entry) < qty) continue;
            int basePrice = CatalogManager.INSTANCE.getEffectiveBuyPrice(entry, season, data.getDailyMultiplier(entry.id()));
            int disc = data.getActiveFlashDiscount(entry.id(), now);
            int unitPrice = disc > 0 ? Math.max(1, Math.round(basePrice * (100 - disc) / 100.0f)) : basePrice;
            totalCost += unitPrice * qty;
            maxDays = Math.max(maxDays, entry.deliveryDays());
        }

        if (totalCost <= 0 || !data.spendCredits(sp.getUUID(), totalCost)) {
            sp.sendSystemMessage(Component.translatable("parcelco.msg.not_enough_credits").withStyle(ChatFormatting.RED));
            return;
        }

        for (Map.Entry<String, Integer> entryReq : cart.entrySet()) {
            int qty = entryReq.getValue();
            if (qty <= 0) continue;
            CatalogEntry entry = CatalogManager.INSTANCE.getById(entryReq.getKey());
            if (entry == null || !data.consumeStock(entry, qty)) continue;
            Item item = BuiltInRegistries.ITEM.get(entry.itemId());
            if (item == Items.AIR) continue;
            int totalItems = entry.count() * qty;
            List<ItemStack> stacks = new ArrayList<>();
            while (totalItems > 0) {
                int stackSize = Math.min(totalItems, item.getDefaultMaxStackSize());
                stacks.add(new ItemStack(item, stackSize));
                totalItems -= stackSize;
            }
            orderParcels.add(ParcelData.createOrderParcel(
                    sp.level().random, entry.parcelSize(),
                    "Parazon Express", sp.getName().getString(),
                    record.stationId, entry.buyPrice() * qty, stacks
            ));
        }

        if (!orderParcels.isEmpty()) {
            int secs = maxDays * ParcelConfig.DELIVERY_SECONDS_PER_DAY.get();
            if (record.tier == ParcelWorldData.StationTier.POST_OFFICE) {
                secs = Math.max(5, Math.round(secs * 0.7f));
            }
            long eta = now + secs * 20L;
            data.queueShipment(new ParcelWorldData.PendingShipment(
                    record.stationId, sp.getUUID(), eta, orderParcels,
                    orderParcels.size() + " Paket(e) (" + totalCost + " C)"
            ));
            sp.sendSystemMessage(Component.translatable("parcelco.msg.order_placed", totalCost, secs).withStyle(ChatFormatting.GREEN));
        }
    }

    private static void handleSellItems(C2SSellItemsPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            if (!(sp.level().getBlockEntity(payload.stationPos()) instanceof ParcelStationBlockEntity be)) return;
            ParcelWorldData data = ParcelWorldData.get(sp.server);
            ParcelWorldData.StationRecord record = data.findStationAt(sp.level().dimension(), payload.stationPos());
            if (record == null) return;

            String season = SoftIntegrations.getCurrentSeason(sp.level());
            int totalValue = 0;
            List<ItemStack> items = new ArrayList<>();
            for (int i = 0; i < be.getSellTray().getSlots(); i++) {
                ItemStack s = be.getSellTray().getStackInSlot(i);
                if (!s.isEmpty() && !(s.getItem() instanceof ParcelItem)) {
                    totalValue += CatalogManager.INSTANCE.getEffectiveSellPriceForStack(s, season, 1.0f);
                    items.add(s.copy());
                    be.getSellTray().setStackInSlot(i, ItemStack.EMPTY);
                }
            }
            if (items.isEmpty() || totalValue <= 0) return;

            if (payload.packAsParcel()) {
                ParcelData pData = ParcelData.createOutgoingParcel(
                        sp.level().random, sp.getName().getString(), "Parcel Market Ankauf",
                        "", ParcelZone.LINDENBROOK, totalValue, items
                );
                ItemStack parcelStack = ParcelItem.of(pData);
                if (!sp.getInventory().add(parcelStack)) {
                    sp.drop(parcelStack, false);
                }
                sp.sendSystemMessage(Component.translatable("parcelco.msg.packed_for_sale", totalValue).withStyle(ChatFormatting.GOLD));
            } else {
                data.addCredits(sp.getUUID(), totalValue);
                data.addReputation(sp.getUUID(), Math.max(1, totalValue / 25));
                sp.level().playSound(null, payload.stationPos(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.7f, 1.2f);
                sp.sendSystemMessage(Component.translatable("parcelco.msg.sold_items", totalValue).withStyle(ChatFormatting.GREEN));
            }
            sendStationSync(sp, be, record);
        });
    }

    private static void handleStationAction(C2SStationActionPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            if (!(sp.level().getBlockEntity(payload.stationPos()) instanceof ParcelStationBlockEntity be)) return;
            ParcelWorldData data = ParcelWorldData.get(sp.server);
            ParcelWorldData.StationRecord record = data.findStationAt(sp.level().dimension(), payload.stationPos());
            if (record == null) return;

            switch (payload.action()) {
                case "RENAME" -> {
                    String trimmed = payload.arg().trim();
                    if (!trimmed.isEmpty()) {
                        record.name = trimmed.substring(0, Math.min(32, trimmed.length()));
                        be.setStationInfo(record.stationId, record.name);
                        data.setDirty();
                    }
                }
                case "TOGGLE_AUTO" -> {
                    record.autoBatches = !record.autoBatches;
                    data.setDirty();
                }
                case "REQUEST_BATCH" -> {
                    int count = data.spawnCustomerBatch(sp.server, record);
                    if (count == 0) {
                        sp.sendSystemMessage(Component.translatable("parcelco.msg.buffer_full").withStyle(ChatFormatting.YELLOW));
                    }
                }
                case "DISPATCH_OUTGOING" -> {
                    ItemStack out = be.getOutgoing().getStackInSlot(0);
                    if (!out.isEmpty() && out.getItem() instanceof ParcelItem) {
                        ParcelData pData = ParcelItem.getData(out);
                        if (pData.isReadyForDispatch()) {
                            be.getOutgoing().setStackInSlot(0, ItemStack.EMPTY);
                            if (!pData.destinationStationId().isEmpty()) {
                                ParcelWorldData.StationRecord target = data.getStation(pData.destinationStationId());
                                if (target != null) {
                                    long eta = sp.server.overworld().getGameTime() + 20L * 15L;
                                    data.queueShipment(new ParcelWorldData.PendingShipment(
                                            target.stationId, sp.getUUID(), eta, List.of(pData), "Weiterleitung -> " + target.name
                                    ));
                                    sp.sendSystemMessage(Component.translatable("parcelco.msg.forwarded_parcel", target.name).withStyle(ChatFormatting.AQUA));
                                }
                            } else {
                                int earned = data.processOutgoingParcels(sp.server, sp.getUUID(), List.of(pData), false);
                                sp.sendSystemMessage(Component.translatable("parcelco.msg.dispatched_single", earned).withStyle(ChatFormatting.GREEN));
                            }
                        }
                    }
                }
                case "FULFILL_CONTRACT" -> data.fulfillContract(sp, payload.arg());
                case "UPGRADE_POST_OFFICE" -> {
                    if (record.tier == ParcelWorldData.StationTier.SHELTER) {
                        ParcelWorldData.PlayerAccount acc = data.getAccount(sp.getUUID());
                        if (acc.credits >= 350 && acc.reputation >= 40 && data.spendCredits(sp.getUUID(), 350)) {
                            record.tier = ParcelWorldData.StationTier.POST_OFFICE;
                            if (record.name.startsWith("Paketunterstand")) {
                                record.name = record.name.replace("Paketunterstand", "Postfiliale");
                            }
                            data.setDirty();
                            BlockState oldState = sp.level().getBlockState(payload.stationPos());
                            BlockState newState = ModBlocks.POST_OFFICE_DESK.get().defaultBlockState()
                                    .setValue(ParcelShelterBlock.FACING, oldState.getValue(ParcelShelterBlock.FACING));
                            sp.level().setBlock(payload.stationPos(), newState, 3);
                            if (sp.level().getBlockEntity(payload.stationPos()) instanceof ParcelStationBlockEntity newBe) {
                                newBe.setStationInfo(record.stationId, record.name);
                            }
                            sp.level().playSound(null, payload.stationPos(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 0.8f, 1.0f);
                            sp.sendSystemMessage(Component.translatable("parcelco.msg.upgraded_post_office").withStyle(ChatFormatting.GOLD));
                        } else {
                            sp.sendSystemMessage(Component.translatable("parcelco.msg.upgrade_requirements").withStyle(ChatFormatting.RED));
                        }
                    }
                }
            }
            if (sp.level().getBlockEntity(payload.stationPos()) instanceof ParcelStationBlockEntity refreshed) {
                sendStationSync(sp, refreshed, record);
            }
        });
    }

    private static void handleLabelDeskAction(C2SLabelDeskActionPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            if (!(sp.level().getBlockEntity(payload.pos()) instanceof ParcelLabelDeskBlockEntity desk)) return;
            ParcelWorldData data = ParcelWorldData.get(sp.server);

            switch (payload.action()) {
                case "APPLY_LABEL" -> {
                    ItemStack work = desk.getWorkSlot().getStackInSlot(0);
                    if (!work.isEmpty() && work.getItem() instanceof ParcelItem) {
                        ParcelData pData = ParcelItem.getData(work);
                        if (pData.stage() == ParcelStage.WEIGHED || pData.stage() == ParcelStage.UNPROCESSED) {
                            ParcelItem.setData(work, pData.withStage(ParcelStage.LABELED));
                            desk.sync();
                            sp.level().playSound(null, payload.pos(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 0.7f, 1.15f);
                        }
                    }
                }
                case "REPAIR_PARCEL" -> {
                    ItemStack work = desk.getWorkSlot().getStackInSlot(0);
                    if (!work.isEmpty() && work.getItem() instanceof ParcelItem) {
                        ParcelData pData = ParcelItem.getData(work);
                        if (pData.damaged() && data.spendCredits(sp.getUUID(), 5)) {
                            ParcelItem.setData(work, pData.repaired());
                            desk.sync();
                            sp.level().playSound(null, payload.pos(), SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.7f, 1.2f);
                        }
                    }
                }
                case "PACK_CUSTOM" -> {
                    if (!desk.getOutputSlot().getStackInSlot(0).isEmpty()) return;
                    List<ItemStack> items = new ArrayList<>();
                    int totalValue = 0;
                    String season = SoftIntegrations.getCurrentSeason(sp.level());
                    for (int i = 0; i < desk.getPackSlots().getSlots(); i++) {
                        ItemStack s = desk.getPackSlots().getStackInSlot(i);
                        if (!s.isEmpty() && !(s.getItem() instanceof ParcelItem)) {
                            items.add(s.copy());
                            totalValue += CatalogManager.INSTANCE.getEffectiveSellPriceForStack(s, season, 1.0f);
                            desk.getPackSlots().setStackInSlot(i, ItemStack.EMPTY);
                        }
                    }
                    if (!items.isEmpty()) {
                        String destId = payload.targetStationId() == null ? "" : payload.targetStationId();
                        String recipient = destId.isEmpty() ? "Parcel Market Ankauf" : ("Station " + destId);
                        ParcelData pData = ParcelData.createOutgoingParcel(
                                sp.level().random, sp.getName().getString(), recipient,
                                destId, ParcelZone.LINDENBROOK, totalValue, items
                        );
                        desk.getOutputSlot().setStackInSlot(0, ParcelItem.of(pData));
                        desk.sync();
                        sp.level().playSound(null, payload.pos(), SoundEvents.BUNDLE_INSERT, SoundSource.BLOCKS, 0.8f, 1.05f);
                    }
                }
            }
        });
    }

    private static void handleCartAction(C2SCartActionPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            Entity entity = sp.level().getEntity(payload.entityId());
            if (!(entity instanceof ParcelCartEntity cart)) return;
            if (cart.distanceToSqr(sp) > 64.0) return;

            switch (payload.action()) {
                case "TOGGLE_FOLLOW" -> {
                    cart.setFollowingOwner(!cart.isFollowingOwner());
                    sendCartSync(sp, cart);
                }
                case "DISPATCH" -> {
                    if (cart.getParcels().isEmpty()) {
                        sp.sendSystemMessage(Component.translatable("parcelco.msg.cart_empty").withStyle(ChatFormatting.YELLOW));
                    } else {
                        cart.dispatch(sp, payload.targetStationId(), payload.parkAtTarget());
                        sp.closeContainer();
                    }
                }
            }
        });
    }

    private static void handleStationSync(S2CStationSyncPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            ClientSyncCache.credits = payload.credits();
            ClientSyncCache.reputation = payload.reputation();
            ClientSyncCache.rankKey = payload.rankKey();
            ClientSyncCache.seasonName = payload.seasonName();
            ClientSyncCache.stationId = payload.stationId();
            ClientSyncCache.stationName = payload.stationName();
            ClientSyncCache.isPostOffice = payload.isPostOffice();
            ClientSyncCache.autoBatches = payload.autoBatches();
            ClientSyncCache.catalog = new ArrayList<>(payload.catalog());
            ClientSyncCache.flashDeals = new ArrayList<>(payload.flashDeals());
            ClientSyncCache.shipments = new ArrayList<>(payload.shipments());
            ClientSyncCache.contracts = new ArrayList<>(payload.contracts());
            ClientSyncCache.stations = new ArrayList<>(payload.stations());
        });
    }

    private static void handleOpenShopApp(S2COpenShopAppPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (payload.openScreen()) {
                com.parcelco.client.ParcelCoClient.openParazonAppScreen();
            }
        });
    }

    private static void handleCartSync(S2CCartSyncPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            ClientSyncCache.cartEntityId = payload.entityId();
            ClientSyncCache.cartFollowing = payload.following();
            ClientSyncCache.cartPayoutPreview = payload.payoutPreview();
            ClientSyncCache.stations = new ArrayList<>(payload.stations());
        });
    }
}
