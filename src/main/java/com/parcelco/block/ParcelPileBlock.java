package com.parcelco.block;

import com.parcelco.blockentity.ParcelPileBlockEntity;
import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelSize;
import com.parcelco.logistics.ParcelSlotLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;

public class ParcelPileBlock extends Block implements EntityBlock {
    public ParcelPileBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ParcelPileBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (level.getBlockEntity(pos) instanceof ParcelPileBlockEntity pile && !pile.isEmpty()) {
            var sizes = pile.getParcels().stream().map(stack -> ParcelItem.getData(stack).size()).toList();
            VoxelShape shape = Shapes.empty();
            for (var parcel : ParcelSlotLayout.layoutBlock(sizes, 0)) {
                shape = Shapes.or(shape, parcelShape(parcel.size(), parcel.centerX(), parcel.centerZ()));
            }
            return shape;
        }
        return singleParcelShape(ParcelSize.SMALL);
    }

    public static VoxelShape singleParcelShape(ParcelSize size) {
        return parcelShape(size, 0.5, 0.5);
    }

    private static VoxelShape parcelShape(ParcelSize size, double x, double z) {
        double halfWidth = size.width() / 2.0;
        double halfDepth = size.depth() / 2.0;
        return Shapes.box(x - halfWidth, 0, z - halfDepth, x + halfWidth, size.height(), z + halfDepth);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor,
                                   BlockPos neighborPos, boolean movedByPiston) {
        if (!level.isClientSide && neighborPos.equals(pos.below()) && !state.canSurvive(level, pos)) {
            level.destroyBlock(pos, true);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ParcelPileBlockEntity pile) {
            ItemStack popped = pile.popLastParcel();
            if (!popped.isEmpty()) {
                if (!player.getInventory().add(popped)) {
                    player.drop(popped, false);
                }
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7f, 1.1f);
                if (pile.isEmpty()) {
                    level.removeBlock(pos, false);
                }
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ParcelPileBlockEntity pile) {
            pile.dropAll();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
