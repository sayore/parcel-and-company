package com.parcelco.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.parcelco.blockentity.ParcelScaleBlockEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemStack;

public class ParcelScaleRenderer implements BlockEntityRenderer<ParcelScaleBlockEntity> {
    public ParcelScaleRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(ParcelScaleBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        ItemStack parcel = be.getParcel();
        float sink = parcel.isEmpty() ? 0.0f : 0.04f;

        // Modern stainless-steel weighing pan + digital LCD column
        VertexConsumer iron = buffer.getBuffer(RenderType.entitySolid(ParcelRenderHelper.TEX_BRUSHED_IRON));
        ParcelRenderHelper.drawBox(poseStack, iron, 0.10f, 0.34f - sink, 0.12f, 0.90f, 0.40f - sink, 0.90f, 0xFFFFFFFF, packedLight, packedOverlay);
        // Digital readout mast at rear
        VertexConsumer accent = buffer.getBuffer(RenderType.entitySolid(ParcelRenderHelper.TEX_ENAMEL));
        ParcelRenderHelper.drawBox(poseStack, accent, 0.45f, 0.36f, 0.04f, 0.55f, 0.86f, 0.10f, 0xFFFFFFFF, packedLight, packedOverlay);
        poseStack.pushPose();
        poseStack.rotateAround(Axis.XP.rotationDegrees(18), 0.5f, 0.84f, 0.10f);
        ParcelRenderHelper.drawBox(poseStack, accent, 0.26f, 0.80f, 0.02f, 0.74f, 1.00f, 0.12f, 0xFFFFFFFF, packedLight, packedOverlay);
        ParcelRenderHelper.drawBox(poseStack, accent, 0.26f, 0.98f, 0.02f, 0.74f, 1.02f, 0.12f, 0xFFD7BB87, packedLight, packedOverlay);
        int readoutColor = parcel.isEmpty() ? 0x637E79
                : be.getProgress() >= ParcelScaleBlockEntity.WEIGH_TICKS ? 0xFFFFFF : 0xABD0B8;
        ParcelRenderHelper.drawSouthFace(buffer, poseStack.last(), ParcelRenderHelper.GAUGE,
                0.30f, 0.84f, 0.121f, 0.70f, 0.95f, readoutColor, LightTexture.FULL_BRIGHT, packedOverlay);

        poseStack.popPose();

        if (!parcel.isEmpty()) {
            ParcelRenderHelper.renderParcel(poseStack, buffer, parcel, 0.5f, 0.405f - sink, 0.5f, packedLight, packedOverlay);
        }
    }
}
