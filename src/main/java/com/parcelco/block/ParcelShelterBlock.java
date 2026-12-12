package com.parcelco.block;

import com.parcelco.blockentity.ParcelStationBlockEntity;
import com.parcelco.economy.ParcelWorldData;
import com.parcelco.network.ModNetworking;
import com.parcelco.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ParcelShelterBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 8, 16);

    public ParcelShelterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    protected ParcelWorldData.StationTier getStationTier() {
        return ParcelWorldData.StationTier.SHELTER;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ParcelStationBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return type == ModBlockEntities.PARCEL_STATION.get()
                ? (lvl, pos, st, be) -> ParcelStationBlockEntity.serverTick(lvl, pos, st, (ParcelStationBlockEntity) be)
                : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel sl && placer instanceof Player player) {
            ParcelWorldData data = ParcelWorldData.get(sl.getServer());
            ParcelWorldData.StationRecord record = data.registerStation(player.getUUID(), sl.dimension(), pos, getStationTier());
            if (sl.getBlockEntity(pos) instanceof ParcelStationBlockEntity be) {
                be.setStationInfo(record.stationId, record.name);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof ParcelStationBlockEntity be) {
            ParcelWorldData data = ParcelWorldData.get(sp.server);
            ParcelWorldData.StationRecord record = data.findStationAt(level.dimension(), pos);
            if (record == null) {
                record = data.registerStation(sp.getUUID(), level.dimension(), pos, getStationTier());
                be.setStationInfo(record.stationId, record.name);
            }
            sp.openMenu(be, pos);
            ModNetworking.sendStationSync(sp, be, record);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !(newState.getBlock() instanceof ParcelShelterBlock)) {
            if (level.getBlockEntity(pos) instanceof ParcelStationBlockEntity be) {
                be.dropAllContents();
            }
            if (level instanceof ServerLevel sl) {
                ParcelWorldData.get(sl.getServer()).unregisterStation(sl.dimension(), pos);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
