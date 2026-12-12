package com.parcelco.client.renderer;

/** Lid-local coordinates in world blocks. Artwork uses square texels. */
final class ParcelDecalLayout {
    static final float TEXEL = 0.0125f;
    static final float TAPE_WIDTH = 4 * TEXEL;
    static final float TAPE_REPEAT = 8 * TEXEL;
    static final SpritePixels WAYBILL = new SpritePixels(8, 8);
    static final SpritePixels ZONE = new SpritePixels(4, 4);
    static final SpritePixels MARK = new SpritePixels(5, 5);

    private ParcelDecalLayout() {
    }

    static SpritePixels.Rect waybill() {
        return WAYBILL.at(0.012f, 0.026f, TEXEL);
    }

    static SpritePixels.Rect zone() {
        return ZONE.at(0.018f, 0.145f, TEXEL);
    }

    static SpritePixels.Rect stamp() {
        return MARK.at(0.018f, 0.209f, TEXEL);
    }

    static SpritePixels.Rect mark(float width, int row) {
        return MARK.at(width - MARK.width() * TEXEL - 0.018f, 0.009f + row * 0.067f, TEXEL);
    }
}
