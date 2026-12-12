package com.parcelco.block;

import com.parcelco.blockentity.ParcelWorkstationBlockEntity;
import com.parcelco.economy.ParcelWorldData;
import com.parcelco.item.ParcelItem;
import com.parcelco.item.ShippingManifestItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.logistics.ParcelStage;
import com.parcelco.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;

public final class ParcelWorkstationBlock extends Block implements EntityBlock {
    private static final VoxelShape BASE = Block.box(0, 0, 0, 16, 8, 16);
    private static final VoxelShape TAPE_REEL = Shapes.or(BASE, Block.box(0, 8, 6, 1.1, 12.5, 13.5));
    private static final VoxelShape PRINTER = Shapes.or(BASE, Block.box(14.85, 8, 2, 16, 13, 14));

    public enum Process {
        REPAIR, LABEL
    }

    private final Process process;

    public ParcelWorkstationBlock(Properties properties, Process process) {
        super(properties);
        this.process = process;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ParcelWorkstationBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return process == Process.REPAIR ? TAPE_REEL : PRINTER;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        boolean validTool = switch (process) {
            case REPAIR -> stack.is(ModItems.PACKING_TAPE.get());
            case LABEL -> stack.is(ModItems.SHIPPING_MANIFEST.get());
        };
        if (!validTool) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;

        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof ParcelWorkstationBlockEntity station) {
            if (station.parcel().isEmpty()) {
                return fail(player, "parcelco.workstation.empty");
            }
            ParcelData data = ParcelItem.getData(station.parcel());
            if (process == Process.REPAIR) {
                if (!data.damaged()) return fail(player, "parcelco.workstation.undamaged");
                ParcelItem.setData(station.parcel(), data.repaired());
                if (!player.getAbilities().instabuild) stack.shrink(1);
            } else {
                if (data.stage() != ParcelStage.WEIGHED && data.stage() != ParcelStage.LABELED) {
                    return fail(player, "parcelco.workstation.weigh_first");
                }
                var address = ShippingManifestItem.address(stack);
                if (address.isPresent()) {
                    if (!ParcelWorldData.get(serverPlayer.server).hasCity(address.get().city())) {
                        return fail(player, "parcelco.post.unknown_city");
                    }
                    ParcelItem.setData(station.parcel(), data.labeledFor(address.get()));
                } else if (data.isServiceParcel() && data.contents().isEmpty()) {
                    ParcelItem.setData(station.parcel(), data.withStage(ParcelStage.LABELED));
                } else {
                    return fail(player, "parcelco.workstation.address_first");
                }
            }
            station.sync();
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8f, 1.05f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static ItemInteractionResult fail(Player player, String message) {
        player.displayClientMessage(Component.translatable(message), true);
        return ItemInteractionResult.FAIL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (level.getBlockEntity(pos) instanceof ParcelWorkstationBlockEntity station && !station.parcel().isEmpty()) {
            if (!level.isClientSide) {
                ItemStack parcel = station.take();
                if (!player.getInventory().add(parcel)) player.drop(parcel, false);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (!level.isClientSide && !state.is(replacement.getBlock())
                && level.getBlockEntity(pos) instanceof ParcelWorkstationBlockEntity station && !station.parcel().isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), station.take());
        }
        super.onRemove(state, level, pos, replacement, moved);
    }
}
