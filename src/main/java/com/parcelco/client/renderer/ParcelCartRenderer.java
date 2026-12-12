package com.parcelco.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.parcelco.entity.ParcelCartEntity;
import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelSize;
import com.parcelco.logistics.ParcelSlotLayout;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class ParcelCartRenderer extends EntityRenderer<ParcelCartEntity> {
    public ParcelCartRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.65f;
    }

    @Override
    public ResourceLocation getTextureLocation(ParcelCartEntity entity) {
        return ParcelRenderHelper.TEX_SLATS;
    }

    @Override
    public void render(ParcelCartEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-entityYaw));

        int overlay = OverlayTexture.NO_OVERLAY;

        VertexConsumer wood = buffer.getBuffer(RenderType.entitySolid(ParcelRenderHelper.TEX_SLATS));
        ParcelRenderHelper.drawBox(poseStack, wood, -0.56f, 0.28f, -0.58f, 0.56f, 0.36f, 0.58f, 0xFFFFFFFF, packedLight, overlay);
        ParcelRenderHelper.drawBox(poseStack, wood, -0.58f, 0.36f, -0.58f, -0.52f, 0.56f, 0.58f, 0xFFE0D2C0, packedLight, overlay);
        ParcelRenderHelper.drawBox(poseStack, wood, 0.52f, 0.36f, -0.58f, 0.58f, 0.56f, 0.58f, 0xFFE0D2C0, packedLight, overlay);
        ParcelRenderHelper.drawBox(poseStack, wood, -0.56f, 0.36f, -0.58f, 0.56f, 0.56f, -0.52f, 0xFFE0D2C0, packedLight, overlay);

        // Wooden shafts
        ParcelRenderHelper.drawBox(poseStack, wood, -0.44f, 0.34f, 0.58f, -0.37f, 0.42f, 1.02f, 0xFFFFFFFF, packedLight, overlay);
        ParcelRenderHelper.drawBox(poseStack, wood, 0.37f, 0.34f, 0.58f, 0.44f, 0.42f, 1.02f, 0xFFFFFFFF, packedLight, overlay);

        VertexConsumer rubber = buffer.getBuffer(RenderType.entitySolid(ParcelRenderHelper.TEX_RUBBER));
        ParcelRenderHelper.drawBox(poseStack, rubber, -0.44f, 0.35f, 0.96f, 0.44f, 0.42f, 1.03f,
                0xFFFFFFFF, packedLight, overlay);
        for (float side : new float[]{-0.60f, 0.60f}) {
            poseStack.pushPose();
            poseStack.translate(side, 0.25f, 0);
            poseStack.mulPose(Axis.XP.rotation(entity.wheelSpin));
            ParcelRenderHelper.drawBox(poseStack, rubber, -0.055f, -0.25f, -0.13f, 0.055f, 0.25f, 0.13f,
                    0xFFFFFFFF, packedLight, overlay);
            ParcelRenderHelper.drawBox(poseStack, rubber, -0.055f, -0.19f, -0.19f, 0.055f, 0.19f, -0.13f,
                    0xFFFFFFFF, packedLight, overlay);
            ParcelRenderHelper.drawBox(poseStack, rubber, -0.055f, -0.19f, 0.13f, 0.055f, 0.19f, 0.19f,
                    0xFFFFFFFF, packedLight, overlay);
            ParcelRenderHelper.drawBox(poseStack, rubber, -0.055f, -0.13f, -0.25f, 0.055f, 0.13f, -0.19f,
                    0xFFFFFFFF, packedLight, overlay);
            ParcelRenderHelper.drawBox(poseStack, rubber, -0.055f, -0.13f, 0.19f, 0.055f, 0.13f, 0.25f,
                    0xFFFFFFFF, packedLight, overlay);
            poseStack.popPose();
        }

        VertexConsumer iron = buffer.getBuffer(RenderType.entitySolid(ParcelRenderHelper.TEX_BRUSHED_IRON));
        ParcelRenderHelper.drawBox(poseStack, iron, -0.67f, 0.19f, -0.07f, 0.67f, 0.31f, 0.07f,
                0xFFD8D8CF, packedLight, overlay);
        ParcelRenderHelper.drawBox(poseStack, iron, -0.57f, 0.30f, -0.54f, -0.56f, 0.35f, 0.54f,
                0xFFB76858, packedLight, overlay);
        ParcelRenderHelper.drawBox(poseStack, iron, 0.56f, 0.30f, -0.54f, 0.57f, 0.35f, 0.54f,
                0xFFB76858, packedLight, overlay);

        // Render stacked physical parcels on the cart bed (up to 8 capacity)
        List<ItemStack> parcels = entity.getParcels();
        if (!parcels.isEmpty()) {
            List<ParcelSize> sizes = parcels.stream().map(s -> ParcelItem.getData(s).size()).toList();
            for (ParcelSlotLayout.PlacedParcel placed : ParcelSlotLayout.layoutCart(sizes, 0.365f)) {
                ParcelRenderHelper.renderParcel(poseStack, buffer, parcels.get(placed.index()),
                        placed.centerX(), placed.baseY(), placed.centerZ(), packedLight, overlay);
            }
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }
}
