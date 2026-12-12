package com.parcelco.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.parcelco.blockentity.ParcelWorkstationBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public final class ParcelWorkstationRenderer implements BlockEntityRenderer<ParcelWorkstationBlockEntity> {
    public ParcelWorkstationRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(ParcelWorkstationBlockEntity station, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int light, int overlay) {
        if (!station.parcel().isEmpty()) {
            ParcelRenderHelper.renderParcel(pose, buffer, station.parcel(), 0.5f, 0.505f, 0.5f, light, overlay);
        }
    }
}
