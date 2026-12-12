package com.parcelco.block;

import com.parcelco.economy.ParcelWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class PostOfficeDeskBlock extends ParcelShelterBlock {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14, 16);

    public PostOfficeDeskBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected ParcelWorldData.StationTier getStationTier() {
        return ParcelWorldData.StationTier.POST_OFFICE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
