package com.parcelco.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.parcelco.block.ParcelPcBlock;
import com.parcelco.blockentity.ParcelPcBlockEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

public class ParcelPcRenderer implements BlockEntityRenderer<ParcelPcBlockEntity> {
    public ParcelPcRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(ParcelPcBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        Direction facing = be.getBlockState().hasProperty(ParcelPcBlock.FACING)
                ? be.getBlockState().getValue(ParcelPcBlock.FACING)
                : Direction.NORTH;

        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        poseStack.translate(-0.5, 0.0, -0.5);

        VertexConsumer metal = buffer.getBuffer(RenderType.entitySolid(ParcelRenderHelper.TEX_BRUSHED_IRON));
        ParcelRenderHelper.drawBox(poseStack, metal, 0.24f, 0.00f, 0.24f, 0.64f, 0.04f, 0.44f, 0xFFDCE4DB, packedLight, packedOverlay);
        ParcelRenderHelper.drawBox(poseStack, metal, 0.40f, 0.04f, 0.28f, 0.48f, 0.28f, 0.34f, 0xFFDCE4DB, packedLight, packedOverlay);

        VertexConsumer enamel = buffer.getBuffer(RenderType.entitySolid(ParcelRenderHelper.TEX_ENAMEL));
        ParcelRenderHelper.drawBox(poseStack, enamel, 0.08f, 0.22f, 0.26f, 0.78f, 0.74f, 0.33f, 0xFFFFFFFF, packedLight, packedOverlay);
        ParcelRenderHelper.drawBox(poseStack, enamel, 0.14f, 0, 0.56f, 0.68f, 0.045f, 0.78f, 0xFFFFFFFF, packedLight, packedOverlay);
        ParcelRenderHelper.drawBox(poseStack, enamel, 0.74f, 0, 0.60f, 0.84f, 0.045f, 0.74f, 0xFFFFFFFF, packedLight, packedOverlay);
        ParcelRenderHelper.drawBox(poseStack, enamel, 0.80f, 0, 0.18f, 0.96f, 0.48f, 0.50f, 0xFFFFFFFF, packedLight, packedOverlay);

        ParcelRenderHelper.drawSouthFace(buffer, poseStack.last(), ParcelRenderHelper.SCREEN,
                0.11f, 0.25f, 0.331f, 0.75f, 0.71f, 0xFFFFFF, LightTexture.FULL_BRIGHT, packedOverlay);
        ParcelRenderHelper.drawTopFace(buffer, poseStack.last(), ParcelRenderHelper.KEYS,
                0.16f, 0.046f, 0.58f, 0.66f, 0.76f, 0xFFFFFF, packedLight, packedOverlay);

        poseStack.popPose();
    }
}
