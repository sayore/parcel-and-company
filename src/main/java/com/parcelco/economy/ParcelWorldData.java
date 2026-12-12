package com.parcelco.economy;

import com.parcelco.ParcelConfig;
import com.parcelco.blockentity.ParcelStationBlockEntity;
import com.parcelco.entity.ParcelCartEntity;
import com.parcelco.integration.SoftIntegrations;
import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.logistics.PostalAddress;
import com.parcelco.logistics.ParcelStage;
import com.parcelco.logistics.ParcelZone;
import com.parcelco.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ParcelWorldData extends SavedData {
    private static final long RESIDENT_MAIL_CHECK_INTERVAL = 100L;
    private static final int CITY_MAILBOX_CAPACITY = 128;
    private static final int BASE_POSTAGE = 5;
    private static final String DATA_NAME = "parcelco_world_data";

    public enum StationTier {
        SHELTER,
        POST_OFFICE
    }

    public static final class PlayerAccount {
        public int credits;
        public int reputation;
        public int parcelsProcessed;
        public int ordersCompleted;

        public PlayerAccount(int credits, int reputation, int parcelsProcessed, int ordersCompleted) {
            this.credits = credits;
            this.reputation = reputation;
            this.parcelsProcessed = parcelsProcessed;
            this.ordersCompleted = ordersCompleted;
        }

        public String rankKey() {
            if (reputation >= 500) return "parcelco.rank.master";
            if (reputation >= 200) return "parcelco.rank.manager";
            if (reputation >= 50) return "parcelco.rank.courier";
            return "parcelco.rank.apprentice";
        }
    }

    public static final class StationRecord {
        public String stationId;
        public String city;
        public String name;
        public UUID ownerUuid;
        public ResourceKey<Level> dimension;
        public BlockPos pos;
        public StationTier tier;
        public boolean autoBatches;
        public long lastMorningDay;
        public long lastEveningDay;
        public final List<ParcelData> pendingBuffer = new ArrayList<>();

        public StationRecord(String stationId, String name, UUID ownerUuid, ResourceKey<Level> dimension, BlockPos pos, StationTier tier) {
            this.stationId = stationId;
            this.city = PostalAddress.cityKey(stationId);
            this.name = name;
            this.ownerUuid = ownerUuid;
            this.dimension = dimension;
            this.pos = pos;
            this.tier = tier;
            this.autoBatches = true;
            this.lastMorningDay = -1;
            this.lastEveningDay = -1;
        }
    }

    public record PendingShipment(
            String targetStationId,
            UUID ownerUuid,
            long arrivalGameTime,
            List<ParcelData> parcels,
            String summary
    ) {
    }

    public record PendingDispatch(
            UUID ownerUuid,
            ResourceKey<Level> homeDim,
            BlockPos homePos,
            String targetStationId,
            boolean parkAtTarget,
            long arrivalGameTime,
            List<ParcelData> parcels,
            DispatchMode mode,
            boolean returnCart
    ) {
    }

    public enum DispatchMode { LEGACY, MARKET, CITY, RETURN }

    private record CityMail(UUID sender, ParcelData parcel) {
    }

    public enum DispatchResult {
        ACCEPTED("accepted"), BUSY("busy"), NOT_READY("not_ready"), MIXED("mixed"),
        UNKNOWN_CITY("unknown_city"), NO_POSTAGE("no_postage");

        public final String key;

        DispatchResult(String key) {
            this.key = "parcelco.post." + key;
        }
    }

    public static final class DeliveryContract {
        public String contractId;
        public String householdName;
        public ParcelZone zone;
        public ResourceLocation itemId;
        public int count;
        public int rewardCredits;
        public int rewardReputation;
        public long expiresDay;
        public boolean completed;

        public DeliveryContract(String contractId, String householdName, ParcelZone zone, ResourceLocation itemId,
                                int count, int rewardCredits, int rewardReputation, long expiresDay, boolean completed) {
            this.contractId = contractId;
            this.householdName = householdName;
            this.zone = zone;
            this.itemId = itemId;
            this.count = count;
            this.rewardCredits = rewardCredits;
            this.rewardReputation = rewardReputation;
            this.expiresDay = expiresDay;
            this.completed = completed;
        }
    }

    public record FlashDeal(String catalogId, int discountPercent, long expiresGameTime) {
    }

    private int nextStationNumber = 101;
    private long lastMarketDay = -1;
    private long nextFlashDealGameTime = 0;
    private boolean demoWorld = false;
    private int demoGroundY = -60;
    private final java.util.Set<UUID> demoEquippedPlayers = new java.util.HashSet<>();
    private final Map<UUID, PlayerAccount> accounts = new HashMap<>();
    private final Map<String, StationRecord> stations = new LinkedHashMap<>();
    private final Map<String, UUID> cityOwners = new LinkedHashMap<>();
    private final Map<String, List<CityMail>> cityMail = new HashMap<>();
    private long nextResidentMailCheck;
    private final List<PendingShipment> pendingShipments = new ArrayList<>();
    private final List<PendingDispatch> pendingDispatches = new ArrayList<>();
    private final List<DeliveryContract> contracts = new ArrayList<>();
    private final List<FlashDeal> activeFlashDeals = new ArrayList<>();
    private final Map<String, Integer> remainingStock = new HashMap<>();
    private final Map<String, Float> dailyMultipliers = new HashMap<>();

    public static ParcelWorldData get(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return overworld.getDataStorage().computeIfAbsent(
                new Factory<>(ParcelWorldData::new, ParcelWorldData::load),
                DATA_NAME
        );
    }

    public boolean isDemoWorld() {
        return demoWorld;
    }

    public int getDemoGroundY() {
        return demoGroundY;
    }

    public void setDemoWorld(boolean demoWorld, int groundY) {
        this.demoWorld = demoWorld;
        this.demoGroundY = groundY;
        setDirty();
    }

    public boolean isDemoEquipped(UUID playerId) {
        return demoEquippedPlayers.contains(playerId);
    }

    public void markDemoEquipped(UUID playerId) {
        demoEquippedPlayers.add(playerId);
        setDirty();
    }

    public PlayerAccount getAccount(UUID playerId) {
        return accounts.computeIfAbsent(playerId, id -> {
            setDirty();
            return new PlayerAccount(ParcelConfig.STARTER_CREDITS.get(), 0, 0, 0);
        });
    }

    public void addCredits(UUID playerId, int amount) {
        PlayerAccount acc = getAccount(playerId);
        acc.credits = Math.max(0, acc.credits + amount);
        setDirty();
    }

    public boolean spendCredits(UUID playerId, int amount) {
        PlayerAccount acc = getAccount(playerId);
        if (acc.credits < amount) {
            return false;
        }
        acc.credits -= amount;
        setDirty();
        return true;
    }

    public void addReputation(UUID playerId, int amount) {
        PlayerAccount acc = getAccount(playerId);
        acc.reputation = Math.max(0, acc.reputation + amount);
        setDirty();
    }

    public StationRecord registerStation(UUID ownerUuid, ResourceKey<Level> dim, BlockPos pos, StationTier tier) {
        for (StationRecord existing : stations.values()) {
            if (existing.dimension.equals(dim) && existing.pos.equals(pos)) {
                existing.tier = tier;
                setDirty();
                return existing;
            }
        }
        String id = "ST-" + (nextStationNumber++);
        String defaultName = tier == StationTier.POST_OFFICE ? "Postfiliale #" + (stations.size() + 1) : "Paketunterstand #" + (stations.size() + 1);
        StationRecord record = new StationRecord(id, defaultName, ownerUuid, dim, pos.immutable(), tier);
        stations.put(id, record);
        cityOwners.putIfAbsent(record.city, ownerUuid);
        setDirty();
        return record;
    }

    public void unregisterStation(ResourceKey<Level> dim, BlockPos pos) {
        stations.values().removeIf(r -> r.dimension.equals(dim) && r.pos.equals(pos));
        setDirty();
    }

    public StationRecord getStation(String stationId) {
        return stations.get(stationId);
    }

    public StationRecord findStationAt(ResourceKey<Level> dim, BlockPos pos) {
        for (StationRecord record : stations.values()) {
            if (record.dimension.equals(dim) && record.pos.equals(pos)) {
                return record;
            }
        }
        return null;
    }

    public Collection<StationRecord> getAllStations() {
        return Collections.unmodifiableCollection(stations.values());
    }

    public List<PendingShipment> getShipmentsForStation(String stationId) {
        List<PendingShipment> shipments = new ArrayList<>();
        for (PendingShipment shipment : pendingShipments) {
            if (shipment.targetStationId().equals(stationId)) shipments.add(shipment);
        }
        StationRecord station = stations.get(stationId);
        if (station != null) {
            for (PendingDispatch dispatch : pendingDispatches) {
                if (dispatch.mode() == DispatchMode.CITY && dispatch.targetStationId().equals(station.city)) {
                    shipments.add(new PendingShipment(stationId, dispatch.ownerUuid(), dispatch.arrivalGameTime(),
                            dispatch.parcels(), station.city));
                }
            }
        }
        return shipments;
    }

    public List<DeliveryContract> getActiveContracts() {
        List<DeliveryContract> active = new ArrayList<>();
        for (DeliveryContract c : contracts) {
            if (!c.completed) {
                active.add(c);
            }
        }
        return active;
    }

    public int getRemainingStock(CatalogEntry entry) {
        return remainingStock.getOrDefault(entry.id(), entry.dailyStock());
    }

    public float getDailyMultiplier(String catalogId) {
        return dailyMultipliers.getOrDefault(catalogId, 1.0f);
    }

    public boolean consumeStock(CatalogEntry entry, int qty) {
        int current = getRemainingStock(entry);
        if (current < qty) {
            return false;
        }
        remainingStock.put(entry.id(), current - qty);
        setDirty();
        return true;
    }

    public void queueShipment(PendingShipment shipment) {
        pendingShipments.add(shipment);
        setDirty();
    }

    public boolean hasCity(String city) {
        String key = PostalAddress.cityKey(city);
        return cityOwners.containsKey(key) && stations.values().stream().anyMatch(station -> station.city.equals(key));
    }

    public boolean assignCity(StationRecord station, ServerPlayer player, String name) {
        String city = PostalAddress.cityKey(name);
        UUID actor = player.getUUID();
        if (city.isEmpty() || (!station.ownerUuid.equals(actor) && !player.hasPermissions(2))) return false;
        UUID owner = cityOwners.get(city);
        if (owner != null && !owner.equals(actor) && !player.hasPermissions(2)) return false;
        cityOwners.putIfAbsent(city, actor);
        station.city = city;
        setDirty();
        return true;
    }

    public boolean residentBelongsToCity(net.minecraft.world.entity.Entity resident, String city) {
        return stations.values().stream().anyMatch(station -> station.city.equals(city)
                && station.dimension.equals(resident.level().dimension())
                && SoftIntegrations.isMcaResidentAt(resident, station.pos));
    }

    public int claimCityMail(ServerPlayer player, StationRecord station) {
        List<CityMail> mailbox = cityMail.get(station.city);
        if (mailbox == null) return 0;
        int claimed = 0;
        Iterator<CityMail> it = mailbox.iterator();
        while (it.hasNext()) {
            CityMail mail = it.next();
            var address = mail.parcel.postalAddress();
            UUID recipient = address.filter(a -> a.kind() == PostalAddress.Kind.PLAYER)
                    .map(PostalAddress::recipientId).orElse(mail.sender);
            if (!recipient.equals(player.getUUID())) continue;
            ItemStack parcel = ParcelItem.of(mail.parcel.received());
            if (!player.getInventory().add(parcel)) break;
            it.remove();
            claimed++;
        }
        if (mailbox.isEmpty()) cityMail.remove(station.city);
        if (claimed > 0) setDirty();
        return claimed;
    }

    public DispatchResult offerDispatch(ServerPlayer player, BlockPos origin, String destination, List<ParcelData> cargo,
                                        boolean returnCart, boolean parkAtTarget) {
        UUID sender = player.getUUID();
        if (pendingDispatches.stream().anyMatch(job -> job.ownerUuid().equals(sender) && job.mode() != DispatchMode.RETURN)) {
            return DispatchResult.BUSY;
        }
        if (cargo.isEmpty() || cargo.stream().anyMatch(parcel -> !parcel.isReadyForDispatch())) {
            return DispatchResult.NOT_READY;
        }

        String city = "";
        int paidUnits = 0;
        boolean market = false;
        for (ParcelData parcel : cargo) {
            var address = parcel.postalAddress();
            if (address.isEmpty()) {
                if (PostalAddress.isPostalDestination(parcel.destinationStationId())) return DispatchResult.UNKNOWN_CITY;
                String selected = parcel.destinationStationId().isEmpty() ? destination : parcel.destinationStationId();
                if (selected.isEmpty()) {
                    if (parcel.stage() == ParcelStage.STAMPED && !parcel.contents().isEmpty()) return DispatchResult.NOT_READY;
                    market = true;
                    continue;
                }
                StationRecord legacy = stations.get(selected);
                if (legacy == null) return DispatchResult.UNKNOWN_CITY;
                if (!city.isEmpty() && !city.equals(legacy.city)) return DispatchResult.MIXED;
                city = legacy.city;
                if (!parcel.contents().isEmpty()) paidUnits += parcel.size().capacityCost();
            } else {
                PostalAddress route = address.get();
                if (!city.isEmpty() && !city.equals(route.city())) return DispatchResult.MIXED;
                city = route.city();
                if (!parcel.contents().isEmpty() && route.kind() != PostalAddress.Kind.VILLAGER) {
                    paidUnits += parcel.size().capacityCost();
                }
            }
        }
        if (market && !city.isEmpty()) return DispatchResult.MIXED;
        if (!city.isEmpty() && !hasCity(city)) return DispatchResult.UNKNOWN_CITY;
        if (paidUnits > 0 && !spendCredits(sender, BASE_POSTAGE + paidUnits)) return DispatchResult.NO_POSTAGE;
        long eta = player.server.overworld().getGameTime() + ParcelConfig.CART_TRANSIT_SECONDS.get() * 20L;
        pendingDispatches.add(new PendingDispatch(sender, player.serverLevel().dimension(), origin.immutable(), city,
                parkAtTarget, eta, List.copyOf(cargo), market ? DispatchMode.MARKET : DispatchMode.CITY, returnCart));
        setDirty();
        return DispatchResult.ACCEPTED;
    }

    public void refreshDailyMarket(ServerLevel overworld, long day) {
        lastMarketDay = day;
        RandomSource random = overworld.random;
        remainingStock.clear();
        dailyMultipliers.clear();
        for (CatalogEntry entry : CatalogManager.INSTANCE.getAllEntries()) {
            remainingStock.put(entry.id(), entry.dailyStock());
            float mult = 0.88f + random.nextFloat() * 0.28f;
            dailyMultipliers.put(entry.id(), mult);
        }
        regenerateContracts(overworld, day);
        setDirty();
    }

    private void regenerateContracts(ServerLevel overworld, long day) {
        contracts.clear();
        List<CatalogEntry> entries = CatalogManager.INSTANCE.getAllEntries();
        if (entries.isEmpty()) {
            return;
        }
        RandomSource random = overworld.random;
        BlockPos refPos = stations.values().stream().findFirst().map(s -> s.pos).orElse(BlockPos.ZERO);
        int count = Math.min(5, entries.size());
        for (int i = 0; i < count; i++) {
            CatalogEntry entry = entries.get(random.nextInt(entries.size()));
            SoftIntegrations.HouseholdProfile household = SoftIntegrations.pickHousehold(overworld, refPos, random);
            int reqCount = Math.max(1, entry.count());
            int rewardCredits = Math.max(18, Math.round(entry.buyPrice() * 1.35f));
            int rewardRep = 6 + random.nextInt(7);
            contracts.add(new DeliveryContract(
                    "CT-" + (100 + random.nextInt(900)),
                    household.displayName(),
                    household.zone(),
                    entry.itemId(),
                    reqCount,
                    rewardCredits,
                    rewardRep,
                    day + 2,
                    false
            ));
        }
    }

    public int spawnCustomerBatch(MinecraftServer server, StationRecord station) {
        ServerLevel level = server.getLevel(station.dimension);
        if (level == null) {
            return 0;
        }
        int existingPending = station.pendingBuffer.size();
        if (existingPending >= 12) {
            return 0;
        }
        PlayerAccount acc = getAccount(station.ownerUuid);
        int batchCount = station.tier == StationTier.POST_OFFICE ? 5 : 3;
        List<ParcelData> generated = new ArrayList<>(batchCount);
        for (int i = 0; i < batchCount; i++) {
            SoftIntegrations.HouseholdProfile recipient = SoftIntegrations.pickHousehold(level, station.pos, level.random);
            SoftIntegrations.HouseholdProfile sender = SoftIntegrations.pickHousehold(level, station.pos, level.random);
            generated.add(ParcelData.createCustomerParcel(level.random, sender.displayName(), recipient.displayName(), recipient.zone(), acc.reputation));
        }
        deliverParcelsToStation(server, station, generated, true);
        return generated.size();
    }

    public void deliverParcelsToStation(MinecraftServer server, StationRecord station, List<ParcelData> parcels, boolean isCustomerBatch) {
        if (parcels.isEmpty()) {
            return;
        }
        ServerLevel level = server.getLevel(station.dimension);
        if (level != null && level.isLoaded(station.pos)) {
            BlockEntity be = level.getBlockEntity(station.pos);
            if (be instanceof ParcelStationBlockEntity stationBe) {
                for (ParcelData parcel : parcels) {
                    if (!stationBe.insertIncomingParcel(ParcelItem.of(parcel))) {
                        station.pendingBuffer.add(parcel);
                    }
                }
                level.playSound(null, station.pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.8f, 1.25f);
            } else {
                station.pendingBuffer.addAll(parcels);
            }
        } else {
            station.pendingBuffer.addAll(parcels);
        }
        setDirty();

        ServerPlayer owner = server.getPlayerList().getPlayer(station.ownerUuid);
        if (owner != null) {
            String key = isCustomerBatch ? "parcelco.msg.customer_batch_arrived" : "parcelco.msg.shipment_arrived";
            owner.sendSystemMessage(Component.translatable(key, parcels.size(), station.name).withStyle(ChatFormatting.GOLD));
        }
    }

    public int processOutgoingParcels(MinecraftServer server, UUID ownerUuid, List<ParcelData> parcels, boolean cartBonus) {
        int totalCredits = 0;
        int totalRep = 0;
        int processedCount = 0;
        for (ParcelData data : parcels) {
            int payout = data.calculateFinalPayout();
            if (payout > 0) {
                if (cartBonus) {
                    payout = Math.round(payout * (1.0f + ParcelConfig.CART_DISPATCH_BONUS_PERCENT.get() / 100.0f));
                }
                totalCredits += payout;
                if (data.stage() == ParcelStage.STAMPED) {
                    totalRep += data.priority() ? 6 : 4;
                    processedCount++;
                } else {
                    totalRep += 2;
                }
            }
        }
        if (totalCredits > 0) {
            PlayerAccount acc = getAccount(ownerUuid);
            acc.credits += totalCredits;
            acc.reputation += totalRep;
            acc.parcelsProcessed += processedCount;
            setDirty();
        }
        return totalCredits;
    }

    public List<FlashDeal> getActiveFlashDeals(long now) {
        activeFlashDeals.removeIf(d -> now >= d.expiresGameTime());
        return Collections.unmodifiableList(activeFlashDeals);
    }

    public int getActiveFlashDiscount(String catalogId, long now) {
        for (FlashDeal d : getActiveFlashDeals(now)) {
            if (d.catalogId().equals(catalogId)) {
                return d.discountPercent();
            }
        }
        return 0;
    }

    public int triggerFlashDeals(MinecraftServer server, boolean broadcast) {
        List<CatalogEntry> all = new ArrayList<>(CatalogManager.INSTANCE.getAllEntries());
        if (all.isEmpty()) return 0;
        ServerLevel overworld = server.overworld();
        long now = overworld.getGameTime();
        long expires = now + ParcelConfig.FLASH_DEAL_DURATION_SECONDS.get() * 20L;
        nextFlashDealGameTime = now + ParcelConfig.FLASH_DEAL_INTERVAL_SECONDS.get() * 20L;

        activeFlashDeals.clear();
        RandomSource rng = overworld.random;
        int dealCount = Math.min(3, all.size());
        String firstItemName = "";
        int firstDiscount = 0;

        for (int i = 0; i < dealCount; i++) {
            CatalogEntry pick = all.remove(rng.nextInt(all.size()));
            int discount = 20 + rng.nextInt(26); // 20%..45% off
            activeFlashDeals.add(new FlashDeal(pick.id(), discount, expires));
            if (i == 0) {
                Item item = BuiltInRegistries.ITEM.get(pick.itemId());
                firstItemName = item.getDescription().getString() + " x" + pick.count();
                firstDiscount = discount;
            }
        }
        setDirty();

        if (broadcast && !activeFlashDeals.isEmpty()) {
            int mins = Math.max(1, ParcelConfig.FLASH_DEAL_DURATION_SECONDS.get() / 60);
            Component msg = Component.translatable("parcelco.msg.flash_deal_started",
                    firstDiscount, firstItemName, activeFlashDeals.size() - 1, mins)
                    .withStyle(ChatFormatting.GOLD);
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                sp.sendSystemMessage(msg);
                sp.level().playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.5f, 1.4f);
            }
        }
        return activeFlashDeals.size();
    }

    public void tick(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        long gameTime = overworld.getGameTime();
        long dayTime = overworld.getDayTime();
        long day = dayTime / 24000L;
        long timeOfDay = dayTime % 24000L;

        if (lastMarketDay != day) {
            refreshDailyMarket(overworld, day);
        }

        // 0. Spontaneous Flash Deals (Blitzangebote)
        if (nextFlashDealGameTime == 0) {
            nextFlashDealGameTime = gameTime + 20L * 45L;
            setDirty();
        } else if (gameTime >= nextFlashDealGameTime) {
            triggerFlashDeals(server, !server.getPlayerList().getPlayers().isEmpty());
        }
        activeFlashDeals.removeIf(d -> gameTime >= d.expiresGameTime());

        // 1. Deliver due shipments
        Iterator<PendingShipment> shipIt = pendingShipments.iterator();
        while (shipIt.hasNext()) {
            PendingShipment shipment = shipIt.next();
            if (gameTime >= shipment.arrivalGameTime()) {
                StationRecord station = stations.get(shipment.targetStationId());
                if (station == null) {
                    String city = PostalAddress.cityKey(shipment.targetStationId());
                    if (city.isEmpty()) continue;
                    List<CityMail> mailbox = cityMail.computeIfAbsent(city, ignored -> new ArrayList<>());
                    if (mailbox.size() + shipment.parcels().size() > CITY_MAILBOX_CAPACITY) continue;
                    for (ParcelData parcel : shipment.parcels()) mailbox.add(new CityMail(shipment.ownerUuid(), parcel));
                } else {
                    deliverParcelsToStation(server, station, shipment.parcels(), false);
                }
                shipIt.remove();
                setDirty();
            }
        }

        // A completed shipment and a cart waiting for a loaded return position are separate phases.
        var cartIt = pendingDispatches.listIterator();
        while (cartIt.hasNext()) {
            PendingDispatch dispatch = cartIt.next();
            if (gameTime < dispatch.arrivalGameTime()) continue;
            if (dispatch.mode() == DispatchMode.RETURN) {
                if (!returnCart(server, dispatch)) continue;
                cartIt.remove();
            } else {
                if (!completeDispatch(server, dispatch)) continue;
                if (dispatch.returnCart() && !returnCart(server, dispatch)) {
                    cartIt.set(new PendingDispatch(dispatch.ownerUuid(), dispatch.homeDim(), dispatch.homePos(),
                            dispatch.targetStationId(), dispatch.parkAtTarget(), gameTime, List.of(),
                            DispatchMode.RETURN, true));
                } else {
                    cartIt.remove();
                }
            }
            setDirty();
        }
        if (!cityMail.isEmpty() && gameTime >= nextResidentMailCheck) {
            nextResidentMailCheck = gameTime + RESIDENT_MAIL_CHECK_INTERVAL;
            deliverResidentMail(server);
        }

        // 3. Morning / evening automatic customer parcel drops
        if (ParcelConfig.ENABLE_AUTO_CUSTOMER_BATCHES.get()) {
            int morningTick = ParcelConfig.MORNING_DELIVERY_TICK.get();
            int eveningTick = ParcelConfig.EVENING_DELIVERY_TICK.get();
            for (StationRecord station : stations.values()) {
                if (!station.autoBatches) continue;
                if (timeOfDay >= morningTick && timeOfDay < morningTick + 200 && station.lastMorningDay != day) {
                    station.lastMorningDay = day;
                    spawnCustomerBatch(server, station);
                    setDirty();
                } else if (timeOfDay >= eveningTick && timeOfDay < eveningTick + 200 && station.lastEveningDay != day) {
                    station.lastEveningDay = day;
                    spawnCustomerBatch(server, station);
                    setDirty();
                }
            }
        }
    }

    private boolean completeDispatch(MinecraftServer server, PendingDispatch dispatch) {
        ServerPlayer owner = server.getPlayerList().getPlayer(dispatch.ownerUuid());
        if (dispatch.mode() == DispatchMode.MARKET
                || (dispatch.mode() == DispatchMode.LEGACY && dispatch.targetStationId().isEmpty())) {
            int earned = processOutgoingParcels(server, dispatch.ownerUuid(), dispatch.parcels(),
                    dispatch.mode() == DispatchMode.LEGACY);
            if (owner != null) owner.sendSystemMessage(Component.translatable(
                    "parcelco.post.market_paid", dispatch.parcels().size(), earned));
            return true;
        }

        String city = dispatch.targetStationId();
        if (dispatch.mode() == DispatchMode.LEGACY) {
            StationRecord target = stations.get(city);
            if (target != null) {
                deliverParcelsToStation(server, target, dispatch.parcels(), false);
                return true;
            }
            // Legacy carts whose station disappeared can still be recovered from their old city key.
            city = PostalAddress.cityKey(city);
            cityOwners.putIfAbsent(city, dispatch.ownerUuid());
        }
        List<CityMail> mailbox = cityMail.computeIfAbsent(city, ignored -> new ArrayList<>());
        if (mailbox.size() + dispatch.parcels().size() > CITY_MAILBOX_CAPACITY) return false;
        for (ParcelData parcel : dispatch.parcels()) mailbox.add(new CityMail(dispatch.ownerUuid(), parcel));
        if (owner != null) owner.sendSystemMessage(Component.translatable("parcelco.post.arrived", city));
        return true;
    }

    private boolean returnCart(MinecraftServer server, PendingDispatch dispatch) {
        StationRecord target = dispatch.parkAtTarget()
                ? stations.values().stream().filter(station -> station.city.equals(dispatch.targetStationId())
                        || station.stationId.equals(dispatch.targetStationId())).findFirst().orElse(null)
                : null;
        ServerLevel level = server.getLevel(target == null ? dispatch.homeDim() : target.dimension);
        BlockPos pos = target == null ? dispatch.homePos() : target.pos.above();
        if (level == null || !level.isLoaded(pos)) return false;
        ParcelCartEntity cart = ModEntities.PARCEL_CART.get().create(level);
        if (cart == null) return false;
        cart.setPos(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5);
        cart.setOwnerUuid(dispatch.ownerUuid());
        if (!level.noCollision(cart) || !level.addFreshEntity(cart)) return false;
        level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 0.7f, 1.3f);
        return true;
    }

    private void deliverResidentMail(MinecraftServer server) {
        for (var entry : cityMail.entrySet()) {
            Iterator<CityMail> mail = entry.getValue().iterator();
            while (mail.hasNext()) {
                CityMail delivery = mail.next();
                var address = delivery.parcel.postalAddress().filter(a -> a.kind() == PostalAddress.Kind.VILLAGER);
                if (address.isEmpty()) continue;
                for (ServerLevel level : server.getAllLevels()) {
                    if (!(level.getEntity(address.get().recipientId()) instanceof Villager resident)
                            || !resident.isAlive() || !residentBelongsToCity(resident, entry.getKey())) continue;
                    if (!delivery.parcel.contents().isEmpty()) {
                        ItemStack parcel = ParcelItem.of(delivery.parcel.received());
                        if (!resident.getInventory().canAddItem(parcel)) break;
                        resident.getInventory().addItem(parcel);
                    } else {
                        processOutgoingParcels(server, delivery.sender(), List.of(delivery.parcel), false);
                    }
                    mail.remove();
                    setDirty();
                    break;
                }
            }
        }
        cityMail.values().removeIf(List::isEmpty);
    }

    public boolean fulfillContract(ServerPlayer player, String contractId) {
        DeliveryContract target = null;
        for (DeliveryContract c : contracts) {
            if (c.contractId.equals(contractId) && !c.completed) {
                target = c;
                break;
            }
        }
        if (target == null) {
            return false;
        }
        Item item = BuiltInRegistries.ITEM.get(target.itemId);
        if (item == Items.AIR) {
            return false;
        }
        int available = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(item)) {
                available += s.getCount();
            }
        }
        if (available < target.count) {
            return false;
        }
        int remaining = target.count;
        for (int i = 0; i < player.getInventory().getContainerSize() && remaining > 0; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(item)) {
                int take = Math.min(remaining, s.getCount());
                s.shrink(take);
                remaining -= take;
            }
        }
        target.completed = true;
        PlayerAccount acc = getAccount(player.getUUID());
        acc.credits += target.rewardCredits;
        acc.reputation += target.rewardReputation;
        acc.ordersCompleted++;
        setDirty();
        player.sendSystemMessage(Component.translatable("parcelco.msg.contract_completed", target.householdName, target.rewardCredits, target.rewardReputation)
                .withStyle(ChatFormatting.GOLD));
        return true;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("NextStationNum", nextStationNumber);
        tag.putLong("LastMarketDay", lastMarketDay);
        tag.putLong("NextFlashDeal", nextFlashDealGameTime);
        ListTag dealList = new ListTag();
        for (FlashDeal d : activeFlashDeals) {
            CompoundTag dt = new CompoundTag();
            dt.putString("Id", d.catalogId());
            dt.putInt("Disc", d.discountPercent());
            dt.putLong("Exp", d.expiresGameTime());
            dealList.add(dt);
        }
        tag.put("FlashDeals", dealList);
        tag.putBoolean("DemoWorld", demoWorld);
        tag.putInt("DemoGroundY", demoGroundY);
        ListTag equippedList = new ListTag();
        for (UUID uid : demoEquippedPlayers) {
            CompoundTag u = new CompoundTag();
            u.putUUID("U", uid);
            equippedList.add(u);
        }
        tag.put("DemoEquipped", equippedList);

        ListTag accList = new ListTag();
        for (Map.Entry<UUID, PlayerAccount> e : accounts.entrySet()) {
            CompoundTag a = new CompoundTag();
            a.putUUID("Uuid", e.getKey());
            a.putInt("Credits", e.getValue().credits);
            a.putInt("Reputation", e.getValue().reputation);
            a.putInt("Processed", e.getValue().parcelsProcessed);
            a.putInt("Orders", e.getValue().ordersCompleted);
            accList.add(a);
        }
        tag.put("Accounts", accList);

        ListTag stationList = new ListTag();
        for (StationRecord s : stations.values()) {
            CompoundTag st = new CompoundTag();
            st.putString("Id", s.stationId);
            st.putString("City", s.city);
            st.putString("Name", s.name);
            st.putUUID("Owner", s.ownerUuid);
            st.putString("Dim", s.dimension.location().toString());
            st.putLong("Pos", s.pos.asLong());
            st.putString("Tier", s.tier.name());
            st.putBoolean("Auto", s.autoBatches);
            st.putLong("LastM", s.lastMorningDay);
            st.putLong("LastE", s.lastEveningDay);
            st.put("Buffer", encodeParcelList(s.pendingBuffer, registries));
            stationList.add(st);
        }
        tag.put("Stations", stationList);

        CompoundTag cities = new CompoundTag();
        cityOwners.forEach(cities::putUUID);
        tag.put("Cities", cities);

        ListTag mailbox = new ListTag();
        cityMail.forEach((city, items) -> {
            for (CityMail item : items) {
                CompoundTag entry = new CompoundTag();
                entry.putString("City", city);
                entry.putUUID("Sender", item.sender());
                entry.put("Parcel", encodeParcelList(List.of(item.parcel()), registries));
                mailbox.add(entry);
            }
        });
        tag.put("CityMail", mailbox);

        ListTag shipList = new ListTag();
        for (PendingShipment sh : pendingShipments) {
            CompoundTag t = new CompoundTag();
            t.putString("Target", sh.targetStationId());
            t.putUUID("Owner", sh.ownerUuid());
            t.putLong("Eta", sh.arrivalGameTime());
            t.putString("Summary", sh.summary());
            t.put("Parcels", encodeParcelList(sh.parcels(), registries));
            shipList.add(t);
        }
        tag.put("Shipments", shipList);

        ListTag cartList = new ListTag();
        for (PendingDispatch c : pendingDispatches) {
            CompoundTag t = new CompoundTag();
            t.putUUID("Owner", c.ownerUuid());
            t.putString("Dim", c.homeDim().location().toString());
            t.putLong("Pos", c.homePos().asLong());
            t.putString("Target", c.targetStationId());
            t.putBoolean("Park", c.parkAtTarget());
            t.putString("DispatchMode", c.mode().name());
            t.putBoolean("ReturnCart", c.returnCart());
            t.putLong("Eta", c.arrivalGameTime());
            t.put("Parcels", encodeParcelList(c.parcels(), registries));
            cartList.add(t);
        }
        tag.put("Carts", cartList);

        ListTag contractList = new ListTag();
        for (DeliveryContract c : contracts) {
            CompoundTag t = new CompoundTag();
            t.putString("Id", c.contractId);
            t.putString("Household", c.householdName);
            t.putString("Zone", c.zone.getSerializedName());
            t.putString("Item", c.itemId.toString());
            t.putInt("Count", c.count);
            t.putInt("Credits", c.rewardCredits);
            t.putInt("Rep", c.rewardReputation);
            t.putLong("Expires", c.expiresDay);
            t.putBoolean("Done", c.completed);
            contractList.add(t);
        }
        tag.put("Contracts", contractList);

        CompoundTag stockTag = new CompoundTag();
        for (Map.Entry<String, Integer> e : remainingStock.entrySet()) {
            stockTag.putInt(e.getKey(), e.getValue());
        }
        tag.put("Stock", stockTag);

        CompoundTag multTag = new CompoundTag();
        for (Map.Entry<String, Float> e : dailyMultipliers.entrySet()) {
            multTag.putFloat(e.getKey(), e.getValue());
        }
        tag.put("Mults", multTag);

        return tag;
    }

    public static ParcelWorldData load(CompoundTag tag, HolderLookup.Provider registries) {
        ParcelWorldData data = new ParcelWorldData();
        data.nextStationNumber = Math.max(101, tag.getInt("NextStationNum"));
        data.lastMarketDay = tag.contains("LastMarketDay") ? tag.getLong("LastMarketDay") : -1;
        data.nextFlashDealGameTime = tag.getLong("NextFlashDeal");
        ListTag dealList = tag.getList("FlashDeals", Tag.TAG_COMPOUND);
        for (int i = 0; i < dealList.size(); i++) {
            CompoundTag dt = dealList.getCompound(i);
            data.activeFlashDeals.add(new FlashDeal(dt.getString("Id"), dt.getInt("Disc"), dt.getLong("Exp")));
        }
        data.demoWorld = tag.getBoolean("DemoWorld");
        data.demoGroundY = tag.contains("DemoGroundY") ? tag.getInt("DemoGroundY") : -60;
        ListTag eqList = tag.getList("DemoEquipped", Tag.TAG_COMPOUND);
        for (int i = 0; i < eqList.size(); i++) {
            data.demoEquippedPlayers.add(eqList.getCompound(i).getUUID("U"));
        }

        ListTag accList = tag.getList("Accounts", Tag.TAG_COMPOUND);
        for (int i = 0; i < accList.size(); i++) {
            CompoundTag a = accList.getCompound(i);
            data.accounts.put(a.getUUID("Uuid"), new PlayerAccount(
                    a.getInt("Credits"), a.getInt("Reputation"), a.getInt("Processed"), a.getInt("Orders")
            ));
        }

        CompoundTag cities = tag.getCompound("Cities");
        for (String city : cities.getAllKeys()) {
            if (cities.hasUUID(city)) data.cityOwners.put(city, cities.getUUID(city));
        }
        ListTag mailbox = tag.getList("CityMail", Tag.TAG_COMPOUND);
        for (int i = 0; i < mailbox.size(); i++) {
            var entry = mailbox.getCompound(i);
            var contents = decodeParcelList(entry.getList("Parcel", Tag.TAG_COMPOUND), registries);
            if (!contents.isEmpty() && entry.hasUUID("Sender")) {
                data.cityMail.computeIfAbsent(entry.getString("City"), ignored -> new ArrayList<>())
                        .add(new CityMail(entry.getUUID("Sender"), contents.getFirst()));
            }
        }

        ListTag stationList = tag.getList("Stations", Tag.TAG_COMPOUND);
        for (int i = 0; i < stationList.size(); i++) {
            CompoundTag st = stationList.getCompound(i);
            ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(st.getString("Dim")));
            StationTier tier = StationTier.POST_OFFICE.name().equals(st.getString("Tier")) ? StationTier.POST_OFFICE : StationTier.SHELTER;
            StationRecord r = new StationRecord(
                    st.getString("Id"), st.getString("Name"), st.getUUID("Owner"),
                    dim, BlockPos.of(st.getLong("Pos")), tier
            );
            r.autoBatches = st.getBoolean("Auto");
            r.lastMorningDay = st.getLong("LastM");
            r.lastEveningDay = st.getLong("LastE");
            r.pendingBuffer.addAll(decodeParcelList(st.getList("Buffer", Tag.TAG_COMPOUND), registries));
            if (st.contains("City")) r.city = st.getString("City");
            data.cityOwners.putIfAbsent(r.city, r.ownerUuid);
            data.stations.put(r.stationId, r);
        }

        ListTag shipList = tag.getList("Shipments", Tag.TAG_COMPOUND);
        for (int i = 0; i < shipList.size(); i++) {
            CompoundTag t = shipList.getCompound(i);
            data.pendingShipments.add(new PendingShipment(
                    t.getString("Target"), t.getUUID("Owner"), t.getLong("Eta"),
                    decodeParcelList(t.getList("Parcels", Tag.TAG_COMPOUND), registries),
                    t.getString("Summary")
            ));
        }

        ListTag cartList = tag.getList("Carts", Tag.TAG_COMPOUND);
        for (int i = 0; i < cartList.size(); i++) {
            CompoundTag t = cartList.getCompound(i);
            ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString("Dim")));
            data.pendingDispatches.add(new PendingDispatch(
                    t.getUUID("Owner"), dim, BlockPos.of(t.getLong("Pos")),
                    t.getString("Target"), t.getBoolean("Park"), t.getLong("Eta"),
                    decodeParcelList(t.getList("Parcels", Tag.TAG_COMPOUND), registries),
                    t.contains("DispatchMode") ? DispatchMode.valueOf(t.getString("DispatchMode")) : DispatchMode.LEGACY,
                    !t.contains("ReturnCart") || t.getBoolean("ReturnCart")
            ));
        }

        ListTag contractList = tag.getList("Contracts", Tag.TAG_COMPOUND);
        for (int i = 0; i < contractList.size(); i++) {
            CompoundTag t = contractList.getCompound(i);
            data.contracts.add(new DeliveryContract(
                    t.getString("Id"), t.getString("Household"), ParcelZone.byName(t.getString("Zone")),
                    ResourceLocation.parse(t.getString("Item")), t.getInt("Count"),
                    t.getInt("Credits"), t.getInt("Rep"), t.getLong("Expires"), t.getBoolean("Done")
            ));
        }

        CompoundTag stockTag = tag.getCompound("Stock");
        for (String key : stockTag.getAllKeys()) {
            data.remainingStock.put(key, stockTag.getInt(key));
        }
        CompoundTag multTag = tag.getCompound("Mults");
        for (String key : multTag.getAllKeys()) {
            data.dailyMultipliers.put(key, multTag.getFloat(key));
        }
        return data;
    }

    private static ListTag encodeParcelList(List<ParcelData> parcels, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        for (ParcelData p : parcels) {
            ParcelData.CODEC.encodeStart(ops, p).result().ifPresent(list::add);
        }
        return list;
    }

    private static List<ParcelData> decodeParcelList(ListTag list, HolderLookup.Provider registries) {
        List<ParcelData> out = new ArrayList<>();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        for (int i = 0; i < list.size(); i++) {
            ParcelData.CODEC.parse(ops, list.get(i)).result().ifPresent(out::add);
        }
        return out;
    }
}
