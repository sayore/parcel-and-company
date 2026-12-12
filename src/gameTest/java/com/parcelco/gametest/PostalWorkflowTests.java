package com.parcelco.gametest;

import com.parcelco.ParcelConfig;
import com.parcelco.blockentity.ParcelPileBlockEntity;
import com.parcelco.blockentity.ParcelStationBlockEntity;
import com.parcelco.blockentity.ParcelWorkstationBlockEntity;
import com.parcelco.economy.ParcelWorldData;
import com.parcelco.item.ParcelItem;
import com.parcelco.item.ShippingManifestItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.logistics.ParcelStage;
import com.parcelco.logistics.ParcelZone;
import com.parcelco.logistics.PostalAddress;
import com.parcelco.logistics.StationDispatch;
import com.parcelco.registry.ModBlocks;
import com.parcelco.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder("parcelco")
@PrefixGameTestTemplate(false)
public final class PostalWorkflowTests {
    private static final String TEMPLATE = "interaction_test";

    private PostalWorkflowTests() {
    }

    @GameTest(template = TEMPLATE)
    public static void workstationsRepairAndLabel(GameTestHelper test) {
        BlockPos repair = new BlockPos(2, 1, 2);
        BlockPos printer = repair.east(2);
        test.setBlock(repair, ModBlocks.REPAIR_STATION.get());
        test.setBlock(printer, ModBlocks.LABEL_MACHINE.get());
        var player = survivalPlayer(test);

        var broken = new ParcelData("QA-REPAIR", ParcelData.EMPTY.size(), 500, true, false, false, true, true,
                "QA", "", "", ParcelZone.LINDENBROOK, 0, 0, ParcelStage.WEIGHED, List.of());
        test.assertTrue(use(test, player, repair, ParcelItem.of(broken), 0.5, 0.5), "Put damaged parcel on repair bench");
        var tape = new ItemStack(ModItems.PACKING_TAPE.get(), 2);
        test.assertTrue(use(test, player, repair, tape, 0.5, 0.5), "Apply packing tape");
        var bench = (ParcelWorkstationBlockEntity) test.getBlockEntity(repair);
        var repaired = bench.take();
        test.assertTrue(tape.getCount() == 1 && !ParcelItem.getData(repaired).damaged(), "One tape repairs the parcel");

        test.assertTrue(use(test, player, printer, repaired, 0.5, 0.5), "Put parcel on label machine");
        var manifest = new ItemStack(ModItems.SHIPPING_MANIFEST.get());
        test.assertTrue(use(test, player, printer, manifest, 0.5, 0.5), "Blank manifest labels customer parcels");
        var machine = (ParcelWorkstationBlockEntity) test.getBlockEntity(printer);
        test.assertTrue(ParcelItem.getData(machine.parcel()).stage() == ParcelStage.LABELED, "Label must advance the stage");
        test.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 13000)
    public static void cityDeliveryChargesOnceAndUsesSharedPrivateMailbox(GameTestHelper test) {
        var sender = survivalPlayer(test);
        var recipient = survivalPlayer(test);
        var world = test.getLevel();
        var data = ParcelWorldData.get(world.getServer());
        BlockPos origin = new BlockPos(1, 2, 2);
        BlockPos floor = origin.east().below();
        var source = station(test, sender, origin);
        var destination = station(test, recipient, new BlockPos(5, 2, 4));
        var secondCounter = station(test, recipient, new BlockPos(5, 2, 6));
        String city = "qa-" + PostalAddress.cityKey(destination.stationId);
        test.assertTrue(data.assignCity(destination, recipient, city), "Define a city");
        test.assertTrue(data.assignCity(secondCounter, recipient, city), "Join the same city");
        test.setBlock(floor, ModBlocks.DISPATCH_FLOOR.get());

        ParcelData packageData = ParcelData.createOutgoingParcel(world.random, "QA", "", "", ParcelZone.LINDENBROOK,
                10, List.of(new ItemStack(Items.PAPER, 2))).packedForMail()
                .labeledFor(new PostalAddress(city, PostalAddress.Kind.PLAYER, recipient.getUUID(), "Recipient"))
                .withStage(ParcelStage.STAMPED);
        test.assertTrue(use(test, sender, floor, ParcelItem.of(packageData), 0.21, 0.23), "Stage parcel on loading tiles");
        var pile = (ParcelPileBlockEntity) test.getBlockEntity(floor.above());
        float firstX = pile.getPositions().getFirst().x();
        test.assertTrue(use(test, sender, floor, ParcelItem.of(packageData), 0.8, 0.8), "Another corner can be filled");
        test.assertTrue(pile.getPositions().getFirst().x() == firstX
                && pile.getPositions().get(1).x() > firstX, "First parcel stays put when adding a neighboring parcel");

        var station = (ParcelStationBlockEntity) test.getBlockEntity(origin);
        int startBalance = data.getAccount(sender.getUUID()).credits;
        test.assertTrue(StationDispatch.send(sender, station, source, city), "Accept the whole addressed batch");
        test.assertTrue(data.getAccount(sender.getUUID()).credits == startBalance - 7, "Charge one base fee plus two units");
        test.assertTrue(data.offerDispatch(sender, test.absolutePos(origin), "", List.of(packageData), true, false)
                == ParcelWorldData.DispatchResult.BUSY, "Cart and station share the in-flight limit");
        test.assertBlockPresent(net.minecraft.world.level.block.Blocks.AIR, floor.above());
        test.assertTrue(data.claimCityMail(recipient, secondCounter) == 0, "Cargo cannot be retrieved before arrival");

        var restored = ParcelWorldData.load(data.save(new net.minecraft.nbt.CompoundTag(), world.registryAccess()),
                world.registryAccess());
        var savedCargo = restored.getShipmentsForStation(secondCounter.stationId).getFirst().parcels();
        test.assertTrue(savedCargo.size() == 2 && savedCargo.getFirst().postalAddress().orElseThrow().recipientId()
                .equals(recipient.getUUID()), "A reload preserves the destination and named recipient");

        int wait = 20 * ParcelConfig.CART_TRANSIT_SECONDS.get() + 10;
        test.runAfterDelay(wait, () -> {
            test.assertTrue(data.claimCityMail(sender, destination) == 0, "Only the named recipient may collect");
            test.assertTrue(data.claimCityMail(recipient, secondCounter) == 2, "A second counter can collect the same city's mail");
            test.assertTrue(data.claimCityMail(recipient, destination) == 0, "A different counter cannot hand out the same packages twice");
            var delivered = recipient.getInventory().getItem(0);
            test.assertTrue(delivered.getItem() instanceof ParcelItem && ParcelItem.getData(delivered).canUnpack(),
                    "Delivered package can be opened by the recipient");
            test.succeed();
        });
    }

    private static ParcelWorldData.StationRecord station(GameTestHelper test, ServerPlayer owner, BlockPos pos) {
        test.setBlock(pos, ModBlocks.POST_OFFICE_DESK.get());
        var data = ParcelWorldData.get(test.getLevel().getServer());
        return data.registerStation(owner.getUUID(), test.getLevel().dimension(), test.absolutePos(pos),
                ParcelWorldData.StationTier.POST_OFFICE);
    }

    private static ServerPlayer survivalPlayer(GameTestHelper test) {
        var player = test.makeMockServerPlayerInLevel();
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(4, 1, 1));
        player.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        return player;
    }

    private static boolean use(GameTestHelper test, ServerPlayer player, BlockPos pos, ItemStack stack, double x, double z) {
        BlockPos absolute = test.absolutePos(pos);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(new Vec3(absolute.getX() + x, absolute.getY() + 1, absolute.getZ() + z),
                Direction.UP, absolute, false);
        return player.gameMode.useItemOn(player, test.getLevel(), stack, InteractionHand.MAIN_HAND, hit).consumesAction();
    }
}
