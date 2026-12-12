package com.parcelco.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.parcelco.blockentity.ParcelStampPressBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemStack;

public class ParcelStampPressRenderer implements BlockEntityRenderer<ParcelStampPressBlockEntity> {
    public ParcelStampPressRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(ParcelStampPressBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        VertexConsumer accent = buffer.getBuffer(RenderType.entitySolid(ParcelRenderHelper.TEX_BRUSHED_IRON));

        // Brushed iron frame with a painted crossbar.
        int uprightTint = 0xFFAFB7B6;
        int paintedIron = 0xFFBA7061;
        ParcelRenderHelper.drawBox(poseStack, accent, 0.08f, 0.25f, 0.44f, 0.16f, 0.96f, 0.56f, uprightTint, packedLight, packedOverlay);
        ParcelRenderHelper.drawBox(poseStack, accent, 0.84f, 0.25f, 0.44f, 0.92f, 0.96f, 0.56f, uprightTint, packedLight, packedOverlay);
        ParcelRenderHelper.drawBox(poseStack, accent, 0.08f, 0.90f, 0.42f, 0.92f, 0.99f, 0.58f, paintedIron, packedLight, packedOverlay);

        for (int side : new int[]{-1, 1}) {
            float x = side < 0 ? 0.16f : 0.84f;
            poseStack.pushPose();
            poseStack.rotateAround(Axis.ZP.rotationDegrees(side * 28), x, 0.77f, 0.5f);
            ParcelRenderHelper.drawBox(poseStack, accent, x - 0.038f, 0.77f, 0.462f,
                    x + 0.038f, 0.96f, 0.538f, uprightTint, packedLight, packedOverlay);
            poseStack.popPose();
        }

        // Moving iron piston and red stamp face.
        float drop = be.getStampAnimTicks() > 0 ? (float) Math.sin((be.getStampAnimTicks() / 12.0) * Math.PI) * 0.26f : 0.0f;
        ParcelRenderHelper.drawBox(poseStack, accent, 0.44f, 0.72f - drop, 0.44f, 0.56f, 0.92f - drop, 0.56f, 0xFFFFFFFF, packedLight, packedOverlay);
        ParcelRenderHelper.drawBox(poseStack, accent, 0.36f, 0.64f - drop, 0.36f, 0.64f, 0.72f - drop, 0.64f, 0xFFBA7061, packedLight, packedOverlay);

        ItemStack parcel = be.getParcel();
        if (!parcel.isEmpty()) {
            ParcelRenderHelper.renderParcel(poseStack, buffer, parcel, 0.5f, 0.255f, 0.5f, packedLight, packedOverlay);
        }
    }
}
