package com.parcelco.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.parcelco.ParcelCoMod;
import com.parcelco.item.ParcelItem;
import com.parcelco.logistics.ParcelData;
import com.parcelco.logistics.ParcelSize;
import com.parcelco.logistics.ParcelStage;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public final class ParcelRenderHelper {
    public static final ResourceLocation TEX_CARDBOARD = ParcelCoMod.id("textures/block/parcel_cardboard.png");
    public static final ResourceLocation TEX_TIMBER = ParcelCoMod.id("textures/block/shelter_timber.png");
    public static final ResourceLocation TEX_ROOF = ParcelCoMod.id("textures/block/shelter_roof.png");

    public static final ResourceLocation TEX_SLATS = ParcelCoMod.id("textures/block/parcel_pallet.png");
    public static final ResourceLocation TEX_BRUSHED_IRON = ParcelCoMod.id("textures/block/parcel_brushed_iron.png");

    public static final ResourceLocation TEX_ENAMEL = ParcelCoMod.id("textures/block/machine_enamel.png");
    public static final ResourceLocation TEX_BRASS = ParcelCoMod.id("textures/block/machine_brass.png");
    public static final ResourceLocation TEX_RUBBER = ParcelCoMod.id("textures/block/cart_rubber.png");
    public static final ResourceLocation TEX_DECK = ParcelCoMod.id("textures/block/shelter_deck.png");
    public static final ResourceLocation SCREEN = decal("workstation_screen");
    public static final ResourceLocation KEYS = decal("workstation_keys");
    public static final ResourceLocation GAUGE = decal("scale_gauge");
    public static final ResourceLocation STATION_BADGE = decal("station_badge");
    public static final ResourceLocation ZONE_LABEL = decal("zone");

    private static final ResourceLocation TAPE = decal("tape");
    private static final ResourceLocation WAYBILL = decal("waybill");
    private static final ResourceLocation FRAGILE = decal("fragile");
    private static final ResourceLocation CHILLED = decal("chilled");
    private static final ResourceLocation PRIORITY = decal("priority");
    private static final ResourceLocation STAMP = decal("stamp");
    private static final ResourceLocation DAMAGE = decal("damaged");

    private ParcelRenderHelper() {
    }

    public static void renderParcel(PoseStack poseStack, MultiBufferSource buffer, ItemStack stack,
                                    float cx, float baseY, float cz, int light, int overlay) {
        ParcelData data = ParcelItem.getData(stack);
        ParcelSize size = data.size();
        float hw = size.width() * 0.5f;
        float h = size.height();
        float hd = size.depth() * 0.5f;

        int kraftTint = data.damaged() ? 0xFFD8C9B6 : 0xFFFFFFFF;
        VertexConsumer board = buffer.getBuffer(RenderType.entitySolid(TEX_CARDBOARD));
        drawBox(poseStack, board, cx - hw, baseY, cz - hd, cx + hw, baseY + h, cz + hd, kraftTint, light, overlay);

        poseStack.pushPose();
        // Ink and paper share one plane just above the lid to avoid z-fighting.
        poseStack.translate(cx - hw, baseY + h + 0.0005f, cz - hd);
        poseStack.scale(size.width(), h, size.depth());
        PoseStack.Pose lid = poseStack.last();
        topDecal(buffer, lid, TAPE, 0.43f, 0, 0.14f, 1, 0xFFFFFF, light, overlay);
        tapeEnds(buffer, lid, light, overlay);
        topDecal(buffer, lid, WAYBILL, 0.09f, 0.13f, 0.30f, 0.36f, 0xFFFFFF, light, overlay);
        topDecal(buffer, lid, ZONE_LABEL, 0.10f, 0.53f, 0.12f, 0.14f, data.zone().colorRgb(), light, overlay);
        if (data.stage() == ParcelStage.STAMPED) {
            topDecal(buffer, lid, STAMP, 0.22f, 0.68f, 0.17f, 0.19f, 0xFFFFFF, light, overlay);
        }
        if (data.fragile()) {
            topDecal(buffer, lid, FRAGILE, 0.61f, 0.14f, 0.16f, 0.19f, 0xFFFFFF, light, overlay);
        }
        if (data.chilled()) {
            topDecal(buffer, lid, CHILLED, 0.79f, 0.14f, 0.16f, 0.19f, 0xFFFFFF, light, overlay);
        }
        if (data.priority()) {
            topDecal(buffer, lid, PRIORITY, 0.61f, 0.37f, 0.16f, 0.19f, 0xFFFFFF, light, overlay);
        }
        if (data.damaged()) {
            topDecal(buffer, lid, DAMAGE, 0.79f, 0.37f, 0.16f, 0.19f, 0xFFFFFF, light, overlay);
        }
        poseStack.popPose();
    }

    private static ResourceLocation decal(String name) {
        return ParcelCoMod.id("textures/decal/" + name + ".png");
    }

    private static void tapeEnds(MultiBufferSource buffer, PoseStack.Pose pose, int light, int overlay) {
        VertexConsumer tape = buffer.getBuffer(RenderType.entityCutout(TAPE));
        quad(tape, pose, 0.57f, -0.22f, -0.001f, 0.43f, -0.22f, -0.001f,
                0.43f, 0, -0.001f, 0.57f, 0, -0.001f, 255, 255, 255, 255, light, overlay, 0, 0, -1);
        quad(tape, pose, 0.43f, -0.22f, 1.001f, 0.57f, -0.22f, 1.001f,
                0.57f, 0, 1.001f, 0.43f, 0, 1.001f, 255, 255, 255, 255, light, overlay, 0, 0, 1);
    }

    private static void topDecal(MultiBufferSource buffer, PoseStack.Pose pose, ResourceLocation texture,
                                 float x, float z, float w, float d, int rgb, int light, int overlay) {
        drawTopFace(buffer, pose, texture, x, 0, z, x + w, z + d, rgb, light, overlay);
    }

    public static void drawTopFace(MultiBufferSource buffer, PoseStack.Pose pose, ResourceLocation texture,
                                   float x0, float y, float z0, float x1, float z1, int rgb, int light, int overlay) {
        VertexConsumer vertices = buffer.getBuffer(RenderType.entityCutout(texture));
        quad(vertices, pose, x0, y, z1, x1, y, z1, x1, y, z0, x0, y, z0,
                (rgb >>> 16) & 255, (rgb >>> 8) & 255, rgb & 255, 255, light, overlay, 0, 1, 0);
    }

    public static void drawSouthFace(MultiBufferSource buffer, PoseStack.Pose pose, ResourceLocation texture,
                                     float x0, float y0, float z, float x1, float y1, int rgb, int light, int overlay) {
        VertexConsumer vertices = buffer.getBuffer(RenderType.entityCutout(texture));
        quad(vertices, pose, x0, y0, z, x1, y0, z, x1, y1, z, x0, y1, z,
                (rgb >>> 16) & 255, (rgb >>> 8) & 255, rgb & 255, 255, light, overlay, 0, 0, 1);
    }

    public static void drawBox(PoseStack poseStack, VertexConsumer vc,
                               float x0, float y0, float z0, float x1, float y1, float z1,
                               int argb, int light, int overlay) {
        PoseStack.Pose pose = poseStack.last();
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;

        // Top (+Y)
        quad(vc, pose, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, a, light, overlay, 0, 1, 0);
        // Bottom (-Y)
        quad(vc, pose, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, (int) (r * 0.7f), (int) (g * 0.7f), (int) (b * 0.7f), a, light, overlay, 0, -1, 0);
        // North (-Z)
        quad(vc, pose, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, (int) (r * 0.85f), (int) (g * 0.85f), (int) (b * 0.85f), a, light, overlay, 0, 0, -1);
        // South (+Z)
        quad(vc, pose, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, (int) (r * 0.9f), (int) (g * 0.9f), (int) (b * 0.9f), a, light, overlay, 0, 0, 1);
        // West (-X)
        quad(vc, pose, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, (int) (r * 0.8f), (int) (g * 0.8f), (int) (b * 0.8f), a, light, overlay, -1, 0, 0);
        // East (+X)
        quad(vc, pose, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, (int) (r * 0.8f), (int) (g * 0.8f), (int) (b * 0.8f), a, light, overlay, 1, 0, 0);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             int r, int g, int b, int a, int light, int overlay,
                             float nx, float ny, float nz) {
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(0, 1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(1, 1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(1, 0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(0, 0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
