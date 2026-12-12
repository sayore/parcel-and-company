package com.parcelco.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.parcelco.blockentity.ParcelPileBlockEntity;
import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelSize;
import com.parcelco.logistics.ParcelSlotLayout;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class ParcelPileRenderer implements BlockEntityRenderer<ParcelPileBlockEntity> {
    public ParcelPileRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(ParcelPileBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        List<ItemStack> parcels = be.getParcels();
        if (parcels.isEmpty()) return;
        List<ParcelSize> sizes = parcels.stream().map(s -> ParcelItem.getData(s).size()).toList();
        for (ParcelSlotLayout.PlacedParcel placed : ParcelSlotLayout.layoutBlock(sizes, 0.005f)) {
            ParcelRenderHelper.renderParcel(poseStack, buffer, parcels.get(placed.index()),
                    placed.centerX(), placed.baseY(), placed.centerZ(), packedLight, packedOverlay);
        }
    }
}
