package com.parcelco.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.parcelco.block.ParcelShelterBlock;
import com.parcelco.blockentity.ParcelStationBlockEntity;
import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelSize;
import com.parcelco.logistics.ParcelSlotLayout;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.List;

public class ParcelStationRenderer implements BlockEntityRenderer<ParcelStationBlockEntity> {
    public ParcelStationRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public AABB getRenderBoundingBox(ParcelStationBlockEntity be) {
        return be.isPostOffice()
                ? new AABB(be.getBlockPos()).inflate(0.5, 1.2, 0.5)
                : new AABB(be.getBlockPos()).inflate(2.0, 2.5, 2.0);
    }

    @Override
    public void render(ParcelStationBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        Direction facing = be.getBlockState().hasProperty(ParcelShelterBlock.FACING)
                ? be.getBlockState().getValue(ParcelShelterBlock.FACING)
                : Direction.NORTH;

        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        poseStack.translate(-0.5, 0.0, -0.5);

        boolean postOffice = be.isPostOffice();
        if (postOffice) {
            renderPostOfficeCounter(poseStack, buffer, packedLight, packedOverlay);
        } else {
            renderShelter(poseStack, buffer, packedLight, packedOverlay);
        }

        // Render up to 4 waiting physical parcels on the counter/deck
        List<ItemStack> deckParcels = be.getVisibleDeckParcels();
        if (!deckParcels.isEmpty()) {
            List<ParcelSize> sizes = deckParcels.stream().map(s -> ParcelItem.getData(s).size()).toList();
            float deckY = postOffice ? 0.88f : 0.505f;
            poseStack.pushPose();
            if (postOffice) {
                // Keep the entire layout between the cubbies and the terminal.
                poseStack.translate(0.25f, 0, 0.27f);
                poseStack.scale(0.73f, 1, 0.72f);
            }
            for (ParcelSlotLayout.PlacedParcel placed : ParcelSlotLayout.layoutBlock(sizes, deckY)) {
                ParcelRenderHelper.renderParcel(poseStack, buffer, deckParcels.get(placed.index()),
                        placed.centerX(), placed.baseY(), placed.centerZ(), packedLight, packedOverlay);
            }
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private void renderShelter(PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        float min = -0.36f;
        float max = 1.36f;
        float postWidth = 0.12f;
        float roofY = 2.08f;
        VertexConsumer timber = buffer.getBuffer(RenderType.entitySolid(ParcelRenderHelper.TEX_TIMBER));
        for (float x : new float[]{min, max - postWidth}) {
            for (float z : new float[]{min, max - postWidth}) {
                ParcelRenderHelper.drawBox(poseStack, timber, x, 0, z, x + postWidth, roofY, z + postWidth,
                        0xFFFFFFFF, light, overlay);
            }
        }

        VertexConsumer boards = buffer.getBuffer(RenderType.entitySolid(ParcelRenderHelper.TEX_DECK));
        ParcelRenderHelper.drawBox(poseStack, boards, -0.56f, roofY, -0.56f, 1.56f, roofY + 0.09f, 1.56f,
                0xFFFFFFFF, light, overlay);

        VertexConsumer wool = buffer.getBuffer(RenderType.entitySolid(ParcelRenderHelper.TEX_ROOF));
        ParcelRenderHelper.drawBox(poseStack, wool, -0.61f, roofY + 0.075f, -0.61f, 1.61f, roofY + 0.24f, 1.61f,
                0xFFFFFFFF, light, overlay);

        VertexConsumer brass = buffer.getBuffer(RenderType.entitySolid(ParcelRenderHelper.TEX_BRASS));
        ParcelRenderHelper.drawBox(poseStack, brass, -0.23f, roofY + 0.075f, 1.611f, 1.23f, roofY + 0.20f, 1.635f,
                0xFFFFFFFF, light, overlay);
        ParcelRenderHelper.drawBox(poseStack, brass, 0.33f, roofY - 0.07f, 0.42f, 0.67f, roofY, 0.58f,
                0xFFE6D9AF, LightTexture.pack(13, 0), overlay);

        VertexConsumer enamel = buffer.getBuffer(RenderType.entitySolid(ParcelRenderHelper.TEX_ENAMEL));
        ParcelRenderHelper.drawBox(poseStack, enamel, -0.34f, 0.16f, -0.18f, -0.06f, 1.47f, 0.16f,
                0xFFFFFFFF, light, overlay);
        poseStack.pushPose();
        poseStack.translate(-0.059, 0.94, 0.12);
        poseStack.mulPose(Axis.YP.rotationDegrees(90));
        ParcelRenderHelper.drawSouthFace(buffer, poseStack.last(), ParcelRenderHelper.SCREEN,
                0, 0, 0.001f, 0.24f, 0.36f, 0xFFFFFF, LightTexture.FULL_BRIGHT, overlay);
        poseStack.popPose();
        ParcelRenderHelper.drawSouthFace(buffer, poseStack.last(), ParcelRenderHelper.STATION_BADGE,
                0.35f, roofY + 0.085f, 1.636f, 0.65f, roofY + 0.195f, 0xFFFFFF, light, overlay);
    }

    private void renderPostOfficeCounter(PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        VertexConsumer timber = buffer.getBuffer(RenderType.entitySolid(ParcelRenderHelper.TEX_TIMBER));
        ParcelRenderHelper.drawBox(poseStack, timber, 0.04f, 0.875f, 0.04f, 0.96f, 1.48f, 0.24f,
                0xFFBDAA93, light, overlay);
        ParcelRenderHelper.drawBox(poseStack, timber, 0.08f, 1.16f, 0.24f, 0.92f, 1.19f, 0.27f,
                0xFFFFFFFF, light, overlay);
        for (float x : new float[]{0.09f, 0.36f, 0.63f, 0.88f}) {
            ParcelRenderHelper.drawBox(poseStack, timber, x, 0.90f, 0.24f, x + 0.035f, 1.44f, 0.27f,
                    0xFFFFFFFF, light, overlay);
        }

        VertexConsumer brass = buffer.getBuffer(RenderType.entitySolid(ParcelRenderHelper.TEX_BRASS));
        ParcelRenderHelper.drawBox(poseStack, brass, 0.02f, 1.48f, 0.02f, 0.98f, 1.62f, 0.28f,
                0xFFFFFFFF, light, overlay);
        for (float x : new float[]{0.15f, 0.42f, 0.69f}) {
            ParcelRenderHelper.drawBox(poseStack, brass, x, 1.15f, 0.27f, x + 0.10f, 1.19f, 0.277f,
                    0xFFFFFFFF, light, overlay);
        }

        VertexConsumer enamel = buffer.getBuffer(RenderType.entitySolid(ParcelRenderHelper.TEX_ENAMEL));
        ParcelRenderHelper.drawBox(poseStack, enamel, 0.08f, 0.88f, 0.78f, 0.14f, 1.04f, 0.84f,
                0xFFFFFFFF, light, overlay);
        ParcelRenderHelper.drawBox(poseStack, enamel, 0.04f, 1.04f, 0.74f, 0.24f, 1.24f, 0.88f,
                0xFFFFFFFF, light, overlay);
        ParcelRenderHelper.drawSouthFace(buffer, poseStack.last(), ParcelRenderHelper.SCREEN,
                0.055f, 1.08f, 0.881f, 0.225f, 1.20f, 0xFFFFFF, LightTexture.FULL_BRIGHT, overlay);
        ParcelRenderHelper.drawSouthFace(buffer, poseStack.last(), ParcelRenderHelper.STATION_BADGE,
                0.36f, 1.495f, 0.281f, 0.64f, 1.605f, 0xFFFFFF, light, overlay);
    }
}
