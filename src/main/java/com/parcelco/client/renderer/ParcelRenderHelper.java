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
    public static final FaceSprite SCREEN = new FaceSprite(decal("workstation_screen"), new SpritePixels(32, 16));
    public static final FaceSprite KEYS = new FaceSprite(decal("workstation_keys"), new SpritePixels(16, 8));
    public static final FaceSprite GAUGE = new FaceSprite(decal("scale_gauge"), new SpritePixels(16, 8));
    public static final FaceSprite STATION_BADGE = new FaceSprite(decal("station_badge"), new SpritePixels(16, 8));
    public static final FaceSprite ZONE_LABEL = new FaceSprite(decal("zone"), new SpritePixels(4, 4));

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
        renderParcel(poseStack, buffer, stack, cx, baseY, cz, 1, light, overlay);
    }

    public static void renderParcel(PoseStack poseStack, MultiBufferSource buffer, ItemStack stack,
                                    float cx, float baseY, float cz, float footprintScale, int light, int overlay) {
        ParcelData data = ParcelItem.getData(stack);
        ParcelSize size = data.size();
        float width = size.width() * footprintScale;
        float depth = size.depth() * footprintScale;
        float x = cx - width / 2;
        float z = cz - depth / 2;
        float top = baseY + size.height();

        int kraftTint = data.damaged() ? 0xFFD8C9B6 : 0xFFFFFFFF;
        VertexConsumer board = buffer.getBuffer(RenderType.entitySolid(TEX_CARDBOARD));
        drawBox(poseStack, board, x, baseY, z, x + width, top, z + depth,
                kraftTint, light, overlay, ParcelSize.SMALL.width());

        poseStack.pushPose();
        // Keep the lid in block units so a change in box dimensions cannot stretch the artwork.
        poseStack.translate(x, top + 0.0005f, z);
        PoseStack.Pose lid = poseStack.last();
        renderTape(buffer, lid, width, depth, light, overlay);
        lidDecal(buffer, lid, WAYBILL, ParcelDecalLayout.waybill(), 0xFFFFFF, light, overlay);
        lidDecal(buffer, lid, ZONE_LABEL.texture(), ParcelDecalLayout.zone(), data.zone().colorRgb(), light, overlay);
        if (data.stage() == ParcelStage.STAMPED) {
            lidDecal(buffer, lid, STAMP, ParcelDecalLayout.stamp(), 0xFFFFFF, light, overlay);
        }
        if (data.fragile()) {
            lidDecal(buffer, lid, FRAGILE, ParcelDecalLayout.mark(width, 0), 0xFFFFFF, light, overlay);
        }
        if (data.chilled()) {
            lidDecal(buffer, lid, CHILLED, ParcelDecalLayout.mark(width, 1), 0xFFFFFF, light, overlay);
        }
        if (data.priority()) {
            lidDecal(buffer, lid, PRIORITY, ParcelDecalLayout.mark(width, 2), 0xFFFFFF, light, overlay);
        }
        if (data.damaged()) {
            lidDecal(buffer, lid, DAMAGE, ParcelDecalLayout.mark(width, 3), 0xFFFFFF, light, overlay);
        }
        poseStack.popPose();
    }

    private static ResourceLocation decal(String name) {
        return ParcelCoMod.id("textures/decal/" + name + ".png");
    }

    private static void renderTape(MultiBufferSource buffer, PoseStack.Pose pose, float width, float depth,
                                   int light, int overlay) {
        VertexConsumer tape = buffer.getBuffer(RenderType.entityCutout(TAPE));
        float x0 = (width - ParcelDecalLayout.TAPE_WIDTH) / 2;
        float x1 = x0 + ParcelDecalLayout.TAPE_WIDTH;
        float fold = 5 * ParcelDecalLayout.TEXEL;
        float repeats = depth / ParcelDecalLayout.TAPE_REPEAT;
        float foldRepeat = fold / ParcelDecalLayout.TAPE_REPEAT;
        quad(tape, pose, x0, 0, depth, x1, 0, depth, x1, 0, 0, x0, 0, 0,
                255, 255, 255, 255, light, overlay, 0, 1, 0, 1, repeats);
        quad(tape, pose, x1, -fold, -0.0005f, x0, -fold, -0.0005f, x0, 0, -0.0005f, x1, 0, -0.0005f,
                255, 255, 255, 255, light, overlay, 0, 0, -1, 1, foldRepeat);
        float end = depth + 0.0005f;
        quad(tape, pose, x0, -fold, end, x1, -fold, end, x1, 0, end, x0, 0, end,
                255, 255, 255, 255, light, overlay, 0, 0, 1, 1, foldRepeat);
    }

    private static void lidDecal(MultiBufferSource buffer, PoseStack.Pose pose, ResourceLocation texture,
                                 SpritePixels.Rect rect, int rgb, int light, int overlay) {
        drawTopFace(buffer, pose, texture, rect.u(), 0, rect.v(),
                rect.u() + rect.width(), rect.v() + rect.height(), rgb, light, overlay);
    }

    public static void drawTopFace(MultiBufferSource buffer, PoseStack.Pose pose, FaceSprite sprite,
                                   float x0, float y, float z0, float x1, float z1, int rgb, int light, int overlay) {
        var rect = sprite.pixels().fit(x0, z0, x1, z1);
        drawTopFace(buffer, pose, sprite.texture(), rect.u(), y, rect.v(),
                rect.u() + rect.width(), rect.v() + rect.height(), rgb, light, overlay);
    }

    private static void drawTopFace(MultiBufferSource buffer, PoseStack.Pose pose, ResourceLocation texture,
                                   float x0, float y, float z0, float x1, float z1, int rgb, int light, int overlay) {
        VertexConsumer vertices = buffer.getBuffer(RenderType.entityCutout(texture));
        quad(vertices, pose, x0, y, z1, x1, y, z1, x1, y, z0, x0, y, z0,
                (rgb >>> 16) & 255, (rgb >>> 8) & 255, rgb & 255, 255, light, overlay, 0, 1, 0);
    }

    public static void drawSouthFace(MultiBufferSource buffer, PoseStack.Pose pose, FaceSprite sprite,
                                     float x0, float y0, float z, float x1, float y1, int rgb, int light, int overlay) {
        var rect = sprite.pixels().fit(x0, y0, x1, y1);
        float right = rect.u() + rect.width();
        float top = rect.v() + rect.height();
        VertexConsumer vertices = buffer.getBuffer(RenderType.entityCutout(sprite.texture()));
        quad(vertices, pose, rect.u(), rect.v(), z, right, rect.v(), z, right, top, z, rect.u(), top, z,
                (rgb >>> 16) & 255, (rgb >>> 8) & 255, rgb & 255, 255, light, overlay, 0, 0, 1);
    }

    public static void drawBox(PoseStack poseStack, VertexConsumer vc,
                               float x0, float y0, float z0, float x1, float y1, float z1,
                               int argb, int light, int overlay) {
        drawBox(poseStack, vc, x0, y0, z0, x1, y1, z1, argb, light, overlay, 1);
    }

    private static void drawBox(PoseStack poseStack, VertexConsumer vc,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                int argb, int light, int overlay, float tileSize) {
        float uX = (x1 - x0) / tileSize;
        float uY = (y1 - y0) / tileSize;
        float uZ = (z1 - z0) / tileSize;
        PoseStack.Pose pose = poseStack.last();
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;

        // Top (+Y)
        quad(vc, pose, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, a, light, overlay, 0, 1, 0, uX, uZ);
        // Bottom (-Y)
        quad(vc, pose, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, (int) (r * 0.7f), (int) (g * 0.7f), (int) (b * 0.7f), a, light, overlay, 0, -1, 0, uX, uZ);
        // North (-Z)
        quad(vc, pose, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, (int) (r * 0.85f), (int) (g * 0.85f), (int) (b * 0.85f), a, light, overlay, 0, 0, -1, uX, uY);
        // South (+Z)
        quad(vc, pose, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, (int) (r * 0.9f), (int) (g * 0.9f), (int) (b * 0.9f), a, light, overlay, 0, 0, 1, uX, uY);
        // West (-X)
        quad(vc, pose, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, (int) (r * 0.8f), (int) (g * 0.8f), (int) (b * 0.8f), a, light, overlay, -1, 0, 0, uZ, uY);
        // East (+X)
        quad(vc, pose, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, (int) (r * 0.8f), (int) (g * 0.8f), (int) (b * 0.8f), a, light, overlay, 1, 0, 0, uZ, uY);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             int r, int g, int b, int a, int light, int overlay,
                             float nx, float ny, float nz) {
        quad(vc, pose, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3,
                r, g, b, a, light, overlay, nx, ny, nz, 1, 1);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3,
                             int r, int g, int b, int a, int light, int overlay,
                             float nx, float ny, float nz, float u, float v) {
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(0, v).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(u, 0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(0, 0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }
    public record FaceSprite(ResourceLocation texture, SpritePixels pixels) {
    }
}
