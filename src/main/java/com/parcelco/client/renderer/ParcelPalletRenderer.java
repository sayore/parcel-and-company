package com.parcelco.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.parcelco.blockentity.ParcelPalletBlockEntity;
import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelSize;
import com.parcelco.logistics.ParcelSlotLayout;
import com.parcelco.logistics.ParcelZone;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class ParcelPalletRenderer implements BlockEntityRenderer<ParcelPalletBlockEntity> {
    public ParcelPalletRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(ParcelPalletBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        ParcelZone filter = be.getZoneFilter();
        if (filter != null) {
            ParcelRenderHelper.drawTopFace(buffer, poseStack.last(), ParcelRenderHelper.ZONE_LABEL,
                    0.025f, 0.251f, 0.025f, 0.16f, 0.16f, filter.colorRgb(), packedLight, packedOverlay);
            ParcelRenderHelper.drawTopFace(buffer, poseStack.last(), ParcelRenderHelper.ZONE_LABEL,
                    0.84f, 0.251f, 0.84f, 0.975f, 0.975f, filter.colorRgb(), packedLight, packedOverlay);
        }

        List<ItemStack> parcels = be.getParcels();
        if (parcels.isEmpty()) return;
        List<ParcelSize> sizes = parcels.stream().map(s -> ParcelItem.getData(s).size()).toList();
        for (ParcelSlotLayout.PlacedParcel placed : ParcelSlotLayout.layoutBlock(sizes, 0.255f)) {
            ParcelRenderHelper.renderParcel(poseStack, buffer, parcels.get(placed.index()),
                    placed.centerX(), placed.baseY(), placed.centerZ(), packedLight, packedOverlay);
        }
    }
}
