package com.parcelco.gametest;

import com.parcelco.blockentity.ParcelPileBlockEntity;
import com.parcelco.entity.ParcelCartEntity;
import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("parcelco")
@PrefixGameTestTemplate(false)
public final class ParcelInteractionTests {
    private static final String TEMPLATE = "interaction_test";

    private ParcelInteractionTests() {
    }

    @GameTest(template = TEMPLATE)
    public static void pilePlacementPickupAndSupport(GameTestHelper test) {
        BlockPos support = new BlockPos(3, 1, 3);
        test.setBlock(support, Blocks.STONE);
        var player = survivalPlayer(test, support);
        var parcel = ParcelItem.of(ParcelData.EMPTY);
        var placed = use(test, player, support, parcel);
        test.assertTrue(placed.consumesAction() && parcel.isEmpty(),
                "Placing a parcel on solid ground must consume one item (result: " + placed + ")");

        BlockPos pilePos = support.above();
        var pile = (ParcelPileBlockEntity) test.getBlockEntity(pilePos);
        for (int count = 1; count < 4; count++) {
            var next = ParcelItem.of(ParcelData.EMPTY);
            test.assertTrue(use(test, player, pilePos, next).consumesAction() && next.isEmpty(),
                    "A parcel must fit in the unfilled pile");
        }

        var extra = ParcelItem.of(ParcelData.EMPTY);
        test.assertTrue(use(test, player, pilePos, extra) == InteractionResult.FAIL && !extra.isEmpty(),
                "A full pile must reject the parcel without consuming it");
        test.assertTrue(use(test, player, pilePos, ItemStack.EMPTY).consumesAction() && pile.getParcels().size() == 3,
                "Empty-hand interaction must pick up one parcel");

        test.setBlock(support, Blocks.AIR);
        test.assertBlockPresent(Blocks.AIR, pilePos);
        test.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void cartPlacementLoadAndUnload(GameTestHelper test) {
        BlockPos support = new BlockPos(3, 1, 3);
        test.setBlock(support, Blocks.STONE);
        var player = survivalPlayer(test, support);
        var item = new ItemStack(ModItems.PARCEL_CART.get());
        var placed = use(test, player, support, item);
        test.assertTrue(placed.consumesAction() && item.isEmpty(),
                "A cart must place on solid ground (result: " + placed + ")");

        var carts = test.getLevel().getEntitiesOfClass(ParcelCartEntity.class, new AABB(test.absolutePos(support.above())));
        test.assertTrue(carts.size() == 1, "Exactly one cart must be placed");
        var cart = carts.getFirst();

        var duplicate = new ItemStack(ModItems.PARCEL_CART.get());
        test.assertTrue(use(test, player, support, duplicate) == InteractionResult.FAIL && !duplicate.isEmpty(),
                "Cart placement must fail in an occupied space");

        var parcel = ParcelItem.of(ParcelData.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, parcel);
        test.assertTrue(cart.interact(player, InteractionHand.MAIN_HAND).consumesAction()
                        && parcel.isEmpty() && cart.getParcels().size() == 1,
                "Right-click with a parcel must load it");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        test.assertTrue(cart.interact(player, InteractionHand.MAIN_HAND).consumesAction() && cart.getParcels().isEmpty(),
                "Sneak-right-click with an empty hand must unload the parcel");
        player.setShiftKeyDown(false);
        test.succeed();
    }

    private static ServerPlayer survivalPlayer(GameTestHelper test, BlockPos support) {
        var player = test.makeMockServerPlayerInLevel();
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        var position = test.absolutePos(support).south(2);
        player.teleportTo(position.getX() + 0.5, position.getY() + 1, position.getZ() + 0.5);
        return player;
    }

    private static InteractionResult use(GameTestHelper test, ServerPlayer player, BlockPos relativePos, ItemStack stack) {
        BlockPos pos = test.absolutePos(relativePos);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
        return player.gameMode.useItemOn(player, test.getLevel(), stack, InteractionHand.MAIN_HAND, hit);
    }
}
