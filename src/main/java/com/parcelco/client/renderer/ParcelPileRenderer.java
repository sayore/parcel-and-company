package com.parcelco.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.parcelco.blockentity.ParcelPileBlockEntity;
import com.mojang.math.Axis;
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
        for (var placed : be.getPositions()) {
            poseStack.pushPose();
            poseStack.translate(placed.x(), 0.005f, placed.z());
            if (placed.turned()) poseStack.mulPose(Axis.YP.rotationDegrees(90));
            ParcelRenderHelper.renderParcel(poseStack, buffer, parcels.get(placed.index()),
                    0, 0, 0, packedLight, packedOverlay);
            poseStack.popPose();
        }
    }
}
