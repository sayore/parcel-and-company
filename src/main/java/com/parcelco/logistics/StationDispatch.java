package com.parcelco.logistics;

import com.parcelco.block.ParcelShelterBlock;
import com.parcelco.blockentity.ParcelPileBlockEntity;
import com.parcelco.blockentity.ParcelStationBlockEntity;
import com.parcelco.economy.ParcelWorldData;
import com.parcelco.item.ParcelItem;
import com.parcelco.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class StationDispatch {
    public static final int MAX_FLOOR_TILES = 24;

    private StationDispatch() {
    }

    public static boolean send(ServerPlayer player, ParcelStationBlockEntity station,
                               ParcelWorldData.StationRecord record, String destination) {
        if (!record.ownerUuid.equals(player.getUUID()) && !player.hasPermissions(2)) {
            return reject(player, "parcelco.post.station_owner");
        }
        var world = player.serverLevel();
        var data = ParcelWorldData.get(player.server);
        String city = destination.isBlank() ? "" : PostalAddress.cityKey(destination);
        if (!destination.isBlank() && !data.hasCity(city)) return reject(player, "parcelco.post.unknown_city");

        List<ParcelData> cargo = new ArrayList<>();
        ItemStack output = station.getOutgoing().getStackInSlot(0);
        boolean sendOutput = include(output, data, city, cargo);
        Set<BlockPos> floor = connectedFloor(world, record.pos);
        if (floor == null) return reject(player, "parcelco.post.invalid_floor");

        Map<ParcelPileBlockEntity, List<Integer>> staged = new LinkedHashMap<>();
        for (BlockPos tile : floor) {
            if (!(world.getBlockEntity(tile.above()) instanceof ParcelPileBlockEntity pile)) continue;
            List<ItemStack> parcels = pile.getParcels();
            for (int i = 0; i < parcels.size(); i++) {
                if (include(parcels.get(i), data, city, cargo)) {
                    staged.computeIfAbsent(pile, ignored -> new ArrayList<>()).add(i);
                }
            }
        }

        var result = data.offerDispatch(player, record.pos, "", cargo, false, false);
        player.displayClientMessage(Component.translatable(result.key), true);
        if (result != ParcelWorldData.DispatchResult.ACCEPTED) return false;

        if (sendOutput) station.getOutgoing().setStackInSlot(0, ItemStack.EMPTY);
        for (var entry : staged.entrySet()) {
            for (int index : entry.getValue().reversed()) entry.getKey().removeForDispatch(index);
        }
        return true;
    }

    private static boolean include(ItemStack stack, ParcelWorldData worldData, String city, List<ParcelData> cargo) {
        if (!(stack.getItem() instanceof ParcelItem)) return false;
        ParcelData parcel = ParcelItem.getData(stack);
        if (!parcel.isReadyForDispatch()) return false;
        if (!city.isEmpty()) {
            String parcelCity = parcel.postalAddress().map(PostalAddress::city).orElseGet(() -> {
                var oldTarget = worldData.getStation(parcel.destinationStationId());
                return oldTarget == null ? "" : oldTarget.city;
            });
            if (!city.equals(parcelCity)) return false;
        }
        cargo.add(parcel);
        return true;
    }

    private static Set<BlockPos> connectedFloor(ServerLevel level, BlockPos station) {
        BlockPos atFloor = station.below();
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        Set<BlockPos> floor = new LinkedHashSet<>();
        frontier.add(atFloor);
        for (Direction side : Direction.Plane.HORIZONTAL) frontier.add(atFloor.relative(side));
        while (!frontier.isEmpty()) {
            BlockPos tile = frontier.removeFirst();
            if (!level.isLoaded(tile) || floor.contains(tile)
                    || !level.getBlockState(tile).is(ModBlocks.DISPATCH_FLOOR.get())) continue;
            floor.add(tile);
            if (floor.size() > MAX_FLOOR_TILES || otherAnchor(level, station, tile.above())) return null;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                if (otherAnchor(level, station, tile.above().relative(direction))) return null;
                frontier.add(tile.relative(direction));
            }
        }
        return floor;
    }

    private static boolean otherAnchor(ServerLevel level, BlockPos owner, BlockPos pos) {
        return !pos.equals(owner) && level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof ParcelShelterBlock;
    }

    private static boolean reject(ServerPlayer player, String message) {
        player.displayClientMessage(Component.translatable(message), true);
        return false;
    }
}
