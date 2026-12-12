package com.parcelco.registry;

import com.parcelco.ParcelCoMod;
import com.parcelco.block.ParcelLabelDeskBlock;
import com.parcelco.block.ParcelPalletBlock;
import com.parcelco.block.ParcelPcBlock;
import com.parcelco.block.ParcelPileBlock;
import com.parcelco.block.ParcelScaleBlock;
import com.parcelco.block.ParcelShelterBlock;
import com.parcelco.block.ParcelStampPressBlock;
import com.parcelco.block.PostOfficeDeskBlock;
import com.parcelco.block.ParcelWorkstationBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ParcelCoMod.MOD_ID);

    public static final DeferredBlock<ParcelShelterBlock> PARCEL_SHELTER = BLOCKS.register("parcel_shelter",
            () -> new ParcelShelterBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.5f)
                    .sound(SoundType.WOOD)
                    .noOcclusion()
                    .lightLevel(state -> 7)));

    public static final DeferredBlock<PostOfficeDeskBlock> POST_OFFICE_DESK = BLOCKS.register("post_office_desk",
            () -> new PostOfficeDeskBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(3.0f)
                    .sound(SoundType.WOOD)
                    .noOcclusion()
                    .lightLevel(state -> 10)));

    public static final DeferredBlock<ParcelPileBlock> PARCEL_PILE = BLOCKS.register("parcel_pile",
            () -> new ParcelPileBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BROWN)
                    .strength(0.6f)
                    .sound(SoundType.WOOL)
                    .dynamicShape()
                    .noOcclusion()));

    public static final DeferredBlock<ParcelPalletBlock> PARCEL_PALLET = BLOCKS.register("parcel_pallet",
            () -> new ParcelPalletBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(1.5f)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));

    public static final DeferredBlock<ParcelScaleBlock> PARCEL_SCALE = BLOCKS.register("parcel_scale",
            () -> new ParcelScaleBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion()));

    public static final DeferredBlock<ParcelLabelDeskBlock> PARCEL_LABEL_DESK = BLOCKS.register("parcel_label_desk",
            () -> new ParcelLabelDeskBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0f)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));

    public static final DeferredBlock<ParcelStampPressBlock> PARCEL_STAMP_PRESS = BLOCKS.register("parcel_stamp_press",
            () -> new ParcelStampPressBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5f)
                    .sound(SoundType.METAL)
                    .noOcclusion()));

    public static final DeferredBlock<ParcelPcBlock> PARCEL_PC = BLOCKS.register("parcel_pc",
            () -> new ParcelPcBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(1.5f)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 4)));

    public static final DeferredBlock<ParcelWorkstationBlock> REPAIR_STATION = BLOCKS.register("repair_station",
            () -> new ParcelWorkstationBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .strength(2).sound(SoundType.WOOD).noOcclusion(), ParcelWorkstationBlock.Process.REPAIR));

    public static final DeferredBlock<ParcelWorkstationBlock> LABEL_MACHINE = BLOCKS.register("label_machine",
            () -> new ParcelWorkstationBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(2).sound(SoundType.METAL).noOcclusion(), ParcelWorkstationBlock.Process.LABEL));

    public static final DeferredBlock<Block> DISPATCH_FLOOR = BLOCKS.register("dispatch_floor",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2).sound(SoundType.WOOD)));

    private ModBlocks() {
    }
}
