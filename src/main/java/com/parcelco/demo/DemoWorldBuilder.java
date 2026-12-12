package com.parcelco.demo;

import com.parcelco.block.ParcelPcBlock;
import com.parcelco.block.ParcelShelterBlock;
import com.parcelco.blockentity.ParcelLabelDeskBlockEntity;
import com.parcelco.blockentity.ParcelPalletBlockEntity;
import com.parcelco.blockentity.ParcelPileBlockEntity;
import com.parcelco.blockentity.ParcelScaleBlockEntity;
import com.parcelco.blockentity.ParcelStampPressBlockEntity;
import com.parcelco.blockentity.ParcelStationBlockEntity;
import com.parcelco.economy.ParcelWorldData;
import com.parcelco.entity.ParcelCartEntity;
import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.logistics.ParcelSize;
import com.parcelco.logistics.ParcelStage;
import com.parcelco.logistics.ParcelZone;
import com.parcelco.registry.ModBlocks;
import com.parcelco.registry.ModEntities;
import com.parcelco.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.UUID;

/**
 * Deterministically builds a complete Flatworld showcase of Parcel & Company:
 * - Asian-inspired Parcel Shelter Plaza (ST-101)
 * - Full Post Office Building "Hauptpost Lindenbrook" (ST-102) with Reception Counter,
 *   Cat Mail Co. Processing Line (Scale, Labeling Desk, Stamp Press), and 4-Zone Sorting Bay
 * - Loaded Physical Parcel Carts on the courtyard loading lane
 * - Remote Outpost "Hafenpost Harborward" (ST-103) for station-to-station shipping
 */
public final class DemoWorldBuilder {
    private DemoWorldBuilder() {
    }

    public static int resolveGroundY(ServerLevel level) {
        int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 10);
        return (h > level.getMinBuildHeight() && h < level.getMaxBuildHeight() - 20) ? h : -60;
    }

    public static void buildDemo(ServerLevel level, UUID ownerUuid) {
        int y = resolveGroundY(level);
        var rules = level.getGameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, level.getServer());
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        level.setDayTime(6000L);
        level.setWeatherParameters(60000, 0, false, false);

        // Clear build area cleanly
        for (int x = -28; x <= 18; x++) {
            for (int z = -18; z <= 16; z++) {
                level.setBlock(new BlockPos(x, y - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                for (int dy = 0; dy <= 11; dy++) {
                    level.setBlock(new BlockPos(x, y + dy, z), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        // Remove any old carts in the demo area
        for (ParcelCartEntity old : level.getEntitiesOfClass(ParcelCartEntity.class, new AABB(-30, y - 2, -20, 22, y + 10, 20))) {
            old.discard();
        }

        // 1. Modern Japanese Asphalt Road, Crosswalk & DHL Yellow Loading Bay
        fill(level, -24, y - 1, 1, 12, y - 1, 5, Blocks.GRAY_CONCRETE.defaultBlockState());
        fill(level, 3, y - 1, 5, 7, y - 1, 12, Blocks.SMOOTH_STONE.defaultBlockState());
        // White crosswalk stripes across courtyard road
        for (int cx = 3; cx <= 7; cx += 2) {
            fill(level, cx, y - 1, 2, cx, y - 1, 4, Blocks.WHITE_CONCRETE.defaultBlockState());
        }
        // Bright DHL Yellow loading bay rectangle for the Parcel Carts
        fill(level, -4, y - 1, 1, 2, y - 1, 1, Blocks.YELLOW_CONCRETE.defaultBlockState());
        fill(level, -4, y - 1, 5, 2, y - 1, 5, Blocks.YELLOW_CONCRETE.defaultBlockState());
        fill(level, -4, y - 1, 1, -4, y - 1, 5, Blocks.YELLOW_CONCRETE.defaultBlockState());
        fill(level, 2, y - 1, 1, 2, y - 1, 5, Blocks.YELLOW_CONCRETE.defaultBlockState());

        // Concrete pads for Modern Japanese Parcel Shelters
        fill(level, -11, y - 1, -4, -7, y - 1, 1, Blocks.SMOOTH_STONE.defaultBlockState());
        fill(level, -11, y - 1, 1, -7, y - 1, 1, Blocks.YELLOW_CONCRETE.defaultBlockState());
        fill(level, -24, y - 1, -4, -20, y - 1, 1, Blocks.SMOOTH_STONE.defaultBlockState());
        fill(level, -24, y - 1, 1, -20, y - 1, 1, Blocks.YELLOW_CONCRETE.defaultBlockState());

        // Modern minimalist LED streetlamps & bamboo planters
        placeModernLampPost(level, 2, y, 6);
        placeModernLampPost(level, 8, y, 6);
        placeModernLampPost(level, -6, y, 5);
        placeModernLampPost(level, -15, y, 5);
        placeModernLampPost(level, -20, y, 1);
        placeBambooPlanter(level, -6, y, -4);
        placeBambooPlanter(level, 13, y, -2);

        // 2. Asian-inspired Parcel Shelter Plaza (ST-101)
        BlockPos shelterPos = new BlockPos(-9, y, -2);
        level.setBlock(shelterPos, ModBlocks.PARCEL_SHELTER.get().defaultBlockState()
                .setValue(ParcelShelterBlock.FACING, Direction.SOUTH), 3);
        ParcelWorldData worldData = ParcelWorldData.get(level.getServer());
        ParcelWorldData.StationRecord st1 = worldData.registerStation(ownerUuid, level.dimension(), shelterPos, ParcelWorldData.StationTier.SHELTER);
        st1.name = "Lindenbrook Unterstand";
        if (level.getBlockEntity(shelterPos) instanceof ParcelStationBlockEntity be) {
            be.setStationInfo(st1.stationId, st1.name);
            be.insertIncomingParcel(ParcelItem.of(new ParcelData("PC-101A", ParcelSize.SMALL, 850, true, false, false, false, true, "Hafenamt", "Elara – Bäckerin", "", ParcelZone.LINDENBROOK, 24, 15, ParcelStage.UNPROCESSED, List.of())));
            be.insertIncomingParcel(ParcelItem.of(new ParcelData("PC-102B", ParcelSize.MEDIUM, 3400, false, true, true, false, true, "Mühle Millvale", "Arthur – Schmied", "", ParcelZone.HARBORWARD, 44, 24, ParcelStage.UNPROCESSED, List.of())));
            be.insertIncomingParcel(ParcelItem.of(new ParcelData("PC-103C", ParcelSize.SMALL, 1100, false, false, false, false, false, "Parcel Market", "Spieler", st1.stationId, ParcelZone.LINDENBROOK, 40, 0, ParcelStage.READY_ORDER, List.of(new ItemStack(Items.GOLDEN_CARROT, 16)))));
        }
        // Mixed Parcel Pile beside shelter (1xM + 2xS)
        BlockPos shelterPile = new BlockPos(-11, y, 0);
        level.setBlock(shelterPile, ModBlocks.PARCEL_PILE.get().defaultBlockState(), 3);
        if (level.getBlockEntity(shelterPile) instanceof ParcelPileBlockEntity pile) {
            pile.tryAddParcel(ParcelItem.of(new ParcelData("PC-110M", ParcelSize.MEDIUM, 3200, false, false, true, false, true, "Postamt", "Familie Winter", "", ParcelZone.MILLVALE, 36, 20, ParcelStage.STAMPED, List.of())));
            pile.tryAddParcel(ParcelItem.of(new ParcelData("PC-111S", ParcelSize.SMALL, 720, true, false, false, false, true, "Postamt", "Elara", "", ParcelZone.LINDENBROOK, 18, 12, ParcelStage.WEIGHED, List.of())));
            pile.tryAddParcel(ParcelItem.of(new ParcelData("PC-112S", ParcelSize.SMALL, 650, false, true, false, false, true, "Postamt", "Mira", "", ParcelZone.HARBORWARD, 18, 12, ParcelStage.LABELED, List.of())));
        }

        // 3. Full Post Office Building "Hauptpost Lindenbrook" (x = -2..12, z = -14..-2)
        buildPostOfficeBuilding(level, y);

        // Reception Counter & Post Office Desk (ST-102) + Parazon Desktop PC
        for (int x = 1; x <= 9; x++) {
            level.setBlock(new BlockPos(x, y, -6), Blocks.WHITE_CONCRETE.defaultBlockState(), 3);
        }
        level.setBlock(new BlockPos(7, y + 1, -6), ModBlocks.PARCEL_PC.get().defaultBlockState()
                .setValue(ParcelPcBlock.FACING, Direction.SOUTH), 3);
        BlockPos postOfficePos = new BlockPos(5, y, -6);
        level.setBlock(postOfficePos, ModBlocks.POST_OFFICE_DESK.get().defaultBlockState()
                .setValue(ParcelShelterBlock.FACING, Direction.SOUTH), 3);
        ParcelWorldData.StationRecord st2 = worldData.registerStation(ownerUuid, level.dimension(), postOfficePos, ParcelWorldData.StationTier.POST_OFFICE);
        st2.name = "Hauptpost Lindenbrook";
        if (level.getBlockEntity(postOfficePos) instanceof ParcelStationBlockEntity poBe) {
            poBe.setStationInfo(st2.stationId, st2.name);
            poBe.insertIncomingParcel(ParcelItem.of(new ParcelData("PC-201A", ParcelSize.SMALL, 920, false, false, true, false, true, "Highpeak Werk", "Arthur – Schmied", "", ParcelZone.HIGHPEAK, 30, 18, ParcelStage.UNPROCESSED, List.of())));
            poBe.insertIncomingParcel(ParcelItem.of(new ParcelData("PC-202B", ParcelSize.SMALL, 1240, true, false, false, false, true, "Hafenamt", "Elara – Bäckerin", "", ParcelZone.LINDENBROOK, 28, 16, ParcelStage.UNPROCESSED, List.of())));
            poBe.insertIncomingParcel(ParcelItem.of(new ParcelData("PC-203C", ParcelSize.MEDIUM, 4100, false, false, false, false, false, "Parcel Market", "Spieler", st2.stationId, ParcelZone.LINDENBROOK, 80, 0, ParcelStage.READY_ORDER, List.of(new ItemStack(Items.IRON_INGOT, 32)))));
        }
        // Cozy office decor
        level.setBlock(new BlockPos(3, y, -8), Blocks.LECTERN.defaultBlockState(), 3);
        level.setBlock(new BlockPos(7, y, -13), Blocks.BOOKSHELF.defaultBlockState(), 3);
        level.setBlock(new BlockPos(8, y, -13), Blocks.BOOKSHELF.defaultBlockState(), 3);
        level.setBlock(new BlockPos(6, y, -13), Blocks.BARREL.defaultBlockState(), 3);

        // Cat Mail Co. Processing Line (East Wing: x = 10, z = -7, -9, -11)
        BlockPos scalePos = new BlockPos(10, y, -7);
        level.setBlock(scalePos, ModBlocks.PARCEL_SCALE.get().defaultBlockState(), 3);
        if (level.getBlockEntity(scalePos) instanceof ParcelScaleBlockEntity scaleBe) {
            scaleBe.tryPlaceParcel(ParcelItem.of(new ParcelData("PC-301W", ParcelSize.MEDIUM, 4250, true, false, false, false, true, "Millvale Hof", "Kapitän Sorin", "", ParcelZone.HARBORWARD, 40, 22, ParcelStage.UNPROCESSED, List.of())));
        }

        BlockPos labelPos = new BlockPos(10, y, -9);
        level.setBlock(labelPos, ModBlocks.PARCEL_LABEL_DESK.get().defaultBlockState(), 3);
        if (level.getBlockEntity(labelPos) instanceof ParcelLabelDeskBlockEntity deskBe) {
            deskBe.tryInsertWorkParcel(ParcelItem.of(new ParcelData("PC-302L", ParcelSize.SMALL, 1450, false, true, true, true, true, "Observatorium", "Meisterin Kael", "", ParcelZone.HIGHPEAK, 34, 18, ParcelStage.WEIGHED, List.of())));
            deskBe.getPackSlots().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 16));
            deskBe.getPackSlots().setStackInSlot(1, new ItemStack(Items.BREAD, 8));
        }

        BlockPos stampPos = new BlockPos(10, y, -11);
        level.setBlock(stampPos, ModBlocks.PARCEL_STAMP_PRESS.get().defaultBlockState(), 3);
        if (level.getBlockEntity(stampPos) instanceof ParcelStampPressBlockEntity stampBe) {
            stampBe.tryPlaceParcel(ParcelItem.of(new ParcelData("PC-303S", ParcelSize.SMALL, 980, false, false, true, false, true, "Lindenbrook", "Müller Hannes", "", ParcelZone.MILLVALE, 32, 20, ParcelStage.LABELED, List.of())));
        }

        BlockPos repairPos = new BlockPos(10, y, -8);
        level.setBlock(repairPos, ModBlocks.REPAIR_STATION.get().defaultBlockState(), 3);
        if (level.getBlockEntity(repairPos) instanceof com.parcelco.blockentity.ParcelWorkstationBlockEntity repair) {
            repair.insert(ParcelItem.of(new ParcelData("PC-304R", ParcelSize.SMALL, 690,
                    false, false, false, true, true, "Postamt", "Elara", "", ParcelZone.LINDENBROOK,
                    12, 9, ParcelStage.UNPROCESSED, List.of())));
        }
        level.setBlock(new BlockPos(10, y, -10), ModBlocks.LABEL_MACHINE.get().defaultBlockState(), 3);

        // Warehouse Sorting Bay (West Wing: 4 Zone-Filtered Pallets)
        setupPallet(level, new BlockPos(0, y, -8), ParcelZone.LINDENBROOK, List.of(
                new ParcelData("PC-401", ParcelSize.SMALL, 600, false, false, false, false, true, "A", "Elara", "", ParcelZone.LINDENBROOK, 16, 12, ParcelStage.STAMPED, List.of()),
                new ParcelData("PC-402", ParcelSize.SMALL, 900, true, false, false, false, true, "B", "Arthur", "", ParcelZone.LINDENBROOK, 20, 14, ParcelStage.STAMPED, List.of()),
                new ParcelData("PC-403", ParcelSize.SMALL, 750, false, true, false, false, true, "C", "Winter", "", ParcelZone.LINDENBROOK, 20, 14, ParcelStage.LABELED, List.of()),
                new ParcelData("PC-404", ParcelSize.SMALL, 1100, false, false, true, false, true, "D", "Elara", "", ParcelZone.LINDENBROOK, 26, 18, ParcelStage.STAMPED, List.of())
        ));
        setupPallet(level, new BlockPos(0, y, -10), ParcelZone.HARBORWARD, List.of(
                new ParcelData("PC-410", ParcelSize.MEDIUM, 3800, false, false, true, false, true, "Kai 1", "Sorin", "", ParcelZone.HARBORWARD, 44, 24, ParcelStage.STAMPED, List.of()),
                new ParcelData("PC-411", ParcelSize.MEDIUM, 4400, true, false, false, true, true, "Kai 2", "Lin", "", ParcelZone.HARBORWARD, 40, 20, ParcelStage.WEIGHED, List.of())
        ));
        setupPallet(level, new BlockPos(0, y, -12), ParcelZone.HIGHPEAK, List.of(
                new ParcelData("PC-420", ParcelSize.LARGE, 8600, true, true, true, false, true, "Gipfel", "Kael", "", ParcelZone.HIGHPEAK, 88, 36, ParcelStage.STAMPED, List.of())
        ));
        setupPallet(level, new BlockPos(2, y, -12), ParcelZone.MILLVALE, List.of(
                new ParcelData("PC-430", ParcelSize.MEDIUM, 3100, false, false, false, false, true, "Mühle", "Hannes", "", ParcelZone.MILLVALE, 36, 20, ParcelStage.STAMPED, List.of()),
                new ParcelData("PC-431", ParcelSize.SMALL, 820, false, true, false, false, true, "Hof", "Mira", "", ParcelZone.MILLVALE, 20, 14, ParcelStage.STAMPED, List.of()),
                new ParcelData("PC-432", ParcelSize.SMALL, 740, true, false, false, false, true, "Hof", "Hannes", "", ParcelZone.MILLVALE, 20, 14, ParcelStage.LABELED, List.of())
        ));

        // 4. Physical Parcel Carts on the Courtyard Loading Lane
        ParcelCartEntity cart1 = ModEntities.PARCEL_CART.get().create(level);
        if (cart1 != null) {
            cart1.setPos(-2.5, y + 0.05, 3.0);
            cart1.setYRot(-90f);
            cart1.setOwnerUuid(ownerUuid);
            cart1.tryAddParcel(ParcelItem.of(new ParcelData("PC-501", ParcelSize.MEDIUM, 3100, false, false, true, false, true, "Post", "Elara", "", ParcelZone.LINDENBROOK, 40, 24, ParcelStage.STAMPED, List.of())));
            cart1.tryAddParcel(ParcelItem.of(new ParcelData("PC-502", ParcelSize.MEDIUM, 3600, true, false, false, false, true, "Post", "Sorin", "", ParcelZone.HARBORWARD, 42, 22, ParcelStage.STAMPED, List.of())));
            cart1.tryAddParcel(ParcelItem.of(new ParcelData("PC-503", ParcelSize.SMALL, 800, false, true, false, false, true, "Post", "Mira", "", ParcelZone.MILLVALE, 22, 14, ParcelStage.STAMPED, List.of())));
            cart1.tryAddParcel(ParcelItem.of(new ParcelData("PC-504", ParcelSize.SMALL, 950, false, false, true, false, true, "Post", "Kael", "", ParcelZone.HIGHPEAK, 26, 16, ParcelStage.STAMPED, List.of())));
            cart1.tryAddParcel(ParcelItem.of(new ParcelData("PC-505", ParcelSize.SMALL, 700, false, false, false, false, true, "Post", "Arthur", "", ParcelZone.LINDENBROOK, 18, 12, ParcelStage.STAMPED, List.of())));
            cart1.tryAddParcel(ParcelItem.of(new ParcelData("PC-506", ParcelSize.SMALL, 880, true, false, false, false, true, "Post", "Winter", "", ParcelZone.LINDENBROOK, 22, 14, ParcelStage.STAMPED, List.of())));
            level.addFreshEntity(cart1);
        }

        ParcelCartEntity cart2 = ModEntities.PARCEL_CART.get().create(level);
        if (cart2 != null) {
            cart2.setPos(1.2, y + 0.05, 3.0);
            cart2.setYRot(180f);
            cart2.setOwnerUuid(ownerUuid);
            cart2.tryAddParcel(ParcelItem.of(new ParcelData("PC-510", ParcelSize.LARGE, 7800, true, false, true, false, true, "Hauptpost", "Hafenpost", "", ParcelZone.HARBORWARD, 80, 34, ParcelStage.STAMPED, List.of())));
            cart2.tryAddParcel(ParcelItem.of(new ParcelData("PC-511", ParcelSize.MEDIUM, 2900, false, true, false, false, true, "Hauptpost", "Hafenpost", "", ParcelZone.HARBORWARD, 38, 22, ParcelStage.STAMPED, List.of())));
            level.addFreshEntity(cart2);
        }

        // 5. Remote Outpost "Hafenpost Harborward" (ST-103)
        BlockPos outpostPos = new BlockPos(-22, y, -2);
        level.setBlock(outpostPos, ModBlocks.PARCEL_SHELTER.get().defaultBlockState()
                .setValue(ParcelShelterBlock.FACING, Direction.SOUTH), 3);
        ParcelWorldData.StationRecord st3 = worldData.registerStation(ownerUuid, level.dimension(), outpostPos, ParcelWorldData.StationTier.SHELTER);
        st3.name = "Hafenpost Harborward";
        if (level.getBlockEntity(outpostPos) instanceof ParcelStationBlockEntity outBe) {
            outBe.setStationInfo(st3.stationId, st3.name);
        }

        worldData.refreshDailyMarket(level, 0L);
        worldData.triggerFlashDeals(level.getServer(), false);
        worldData.setDemoWorld(true, y);
        level.setDefaultSpawnPos(new BlockPos(5, y, 10), 180.0f);
    }

    public static void equipDemoPlayer(ServerPlayer player) {
        ParcelWorldData data = ParcelWorldData.get(player.server);
        int y = data.getDemoGroundY();
        player.teleportTo(player.serverLevel(), 5.5, y, 10.5, 180.0f, 5.0f);

        ParcelWorldData.PlayerAccount acc = data.getAccount(player.getUUID());
        acc.credits = Math.max(acc.credits, 500);
        acc.reputation = Math.max(acc.reputation, 65);
        data.markDemoEquipped(player.getUUID());

        player.getInventory().setItem(0, new ItemStack(ModItems.PARCEL_PHONE.get()));
        player.getInventory().setItem(1, ParcelItem.of(new ParcelData("PC-901S", ParcelSize.SMALL, 840, true, false, false, false, true, "Dorfpost", "Elara – Bäckerin", "", ParcelZone.LINDENBROOK, 24, 15, ParcelStage.UNPROCESSED, List.of())));
        player.getInventory().setItem(2, ParcelItem.of(new ParcelData("PC-902M", ParcelSize.MEDIUM, 3400, false, false, true, false, true, "Dorfpost", "Arthur – Schmied", "", ParcelZone.HARBORWARD, 44, 24, ParcelStage.LABELED, List.of())));
        player.getInventory().setItem(3, ParcelItem.of(new ParcelData("PC-903L", ParcelSize.LARGE, 6200, false, false, false, false, false, "Parcel Market", player.getName().getString(), "", ParcelZone.LINDENBROOK, 180, 0, ParcelStage.READY_ORDER, List.of(
                new ItemStack(Items.DIAMOND, 4), new ItemStack(Items.GOLDEN_CARROT, 16), new ItemStack(Items.IRON_INGOT, 16)))));
        player.getInventory().setItem(4, new ItemStack(ModItems.PARCEL_CART.get()));
        player.getInventory().setItem(5, new ItemStack(ModItems.PARCEL_PC.get()));
        player.getInventory().setItem(6, new ItemStack(ModItems.PARCEL_SHELTER.get()));
        player.getInventory().setItem(7, new ItemStack(Items.IRON_INGOT, 32));
        player.getInventory().setItem(8, new ItemStack(ModItems.SHIPPING_MANIFEST.get()));
    }

    private static void buildPostOfficeBuilding(ServerLevel level, int y) {
        int x0 = -2, x1 = 12, z0 = -14, z1 = -2;

        // Bright polished modern concrete/quartz floor
        fill(level, x0, y - 1, z0, x1, y - 1, z1, Blocks.SMOOTH_STONE.defaultBlockState());

        // Modern Japanese architectural facade: white concrete, charcoal steel columns, pale birch louvers, full-height glass
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean borderX = (x == x0 || x == x1);
                boolean borderZ = (z == z0 || z == z1);
                if (!borderX && !borderZ) continue;
                boolean isCorner = borderX && borderZ;
                boolean isFrontDoor = (z == z1 && x >= 4 && x <= 6);

                for (int dy = 0; dy < 5; dy++) {
                    BlockPos p = new BlockPos(x, y + dy, z);
                    if (isFrontDoor && dy < 3) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                    } else if (isCorner) {
                        level.setBlock(p, Blocks.GRAY_CONCRETE.defaultBlockState(), 3);
                    } else if (dy == 4) {
                        // Bold DHL Yellow fascia band around top of building
                        level.setBlock(p, Blocks.YELLOW_CONCRETE.defaultBlockState(), 3);
                    } else if (dy == 3 && z == z1) {
                        // Crimson Red DHL Express accent stripe across front facade
                        level.setBlock(p, Blocks.RED_CONCRETE.defaultBlockState(), 3);
                    } else if ((dy == 0 || dy == 1 || dy == 2) && !isFrontDoor && ((borderZ && Math.abs(x - 5) >= 3 && Math.abs(x - 5) <= 5) || (borderX && z >= -11 && z <= -5 && z % 2 != 0))) {
                        level.setBlock(p, Blocks.LIGHT_GRAY_STAINED_GLASS_PANE.defaultBlockState(), 3);
                    } else if (borderZ && (x == 3 || x == 7) && dy < 3) {
                        // Iconic modern Japanese vertical pale wood louver framing the entrance
                        level.setBlock(p, Blocks.STRIPPED_BIRCH_LOG.defaultBlockState(), 3);
                    } else {
                        level.setBlock(p, Blocks.WHITE_CONCRETE.defaultBlockState(), 3);
                    }
                }
            }
        }

        // Flat cantilevered modern Japanese roof with clean overhang & recessed sea-lantern ceiling lights
        fill(level, x0 - 1, y + 5, z0 - 1, x1 + 1, y + 5, z1 + 1, Blocks.GRAY_CONCRETE.defaultBlockState());
        fill(level, x0 - 1, y + 6, z0 - 1, x1 + 1, y + 6, z1 + 1, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());

        // Recessed bright modern LED ceiling lights
        level.setBlock(new BlockPos(5, y + 5, -4), Blocks.SEA_LANTERN.defaultBlockState(), 3);
        level.setBlock(new BlockPos(5, y + 5, -9), Blocks.SEA_LANTERN.defaultBlockState(), 3);
        level.setBlock(new BlockPos(1, y + 5, -9), Blocks.SEA_LANTERN.defaultBlockState(), 3);
        level.setBlock(new BlockPos(9, y + 5, -9), Blocks.SEA_LANTERN.defaultBlockState(), 3);
        // Entrance soffit LEDs
        level.setBlock(new BlockPos(4, y + 5, z1 + 1), Blocks.SEA_LANTERN.defaultBlockState(), 3);
        level.setBlock(new BlockPos(6, y + 5, z1 + 1), Blocks.SEA_LANTERN.defaultBlockState(), 3);
    }

    private static void setupPallet(ServerLevel level, BlockPos pos, ParcelZone zone, List<ParcelData> parcels) {
        level.setBlock(pos, ModBlocks.PARCEL_PALLET.get().defaultBlockState(), 3);
        if (level.getBlockEntity(pos) instanceof ParcelPalletBlockEntity pallet) {
            while (pallet.getZoneFilter() != zone) {
                pallet.cycleZoneFilter();
            }
            for (ParcelData data : parcels) {
                pallet.tryAddParcel(ParcelItem.of(data));
            }
        }
    }

    private static void placeModernLampPost(ServerLevel level, int x, int y, int z) {
        level.setBlock(new BlockPos(x, y, z), Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState(), 3);
        level.setBlock(new BlockPos(x, y + 1, z), Blocks.IRON_BARS.defaultBlockState(), 3);
        level.setBlock(new BlockPos(x, y + 2, z), Blocks.IRON_BARS.defaultBlockState(), 3);
        level.setBlock(new BlockPos(x, y + 3, z), Blocks.SEA_LANTERN.defaultBlockState(), 3);
        level.setBlock(new BlockPos(x, y + 4, z), Blocks.SMOOTH_STONE_SLAB.defaultBlockState(), 3);
    }

    private static void placeBambooPlanter(ServerLevel level, int x, int y, int z) {
        level.setBlock(new BlockPos(x, y, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        level.setBlock(new BlockPos(x, y + 1, z), Blocks.BAMBOO.defaultBlockState(), 3);
        level.setBlock(new BlockPos(x, y + 2, z), Blocks.BAMBOO.defaultBlockState(), 3);
    }

    private static void fill(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    level.setBlock(new BlockPos(x, y, z), state, 3);
                }
            }
        }
    }
}
