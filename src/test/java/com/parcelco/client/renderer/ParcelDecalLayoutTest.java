package com.parcelco.client.renderer;

import com.parcelco.logistics.ParcelSize;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParcelDecalLayoutTest {
    @Test
    void lidArtworkFitsEveryParcelIncludingThePostOfficeCounter() {
        for (ParcelSize size : ParcelSize.values()) {
            for (float scale : new float[]{1, 0.73f}) {
                float width = size.width() * scale;
                float depth = size.depth() * scale;
                float tapeLeft = (width - ParcelDecalLayout.TAPE_WIDTH) / 2;
                float tapeRight = tapeLeft + ParcelDecalLayout.TAPE_WIDTH;

                for (var decal : new SpritePixels.Rect[]{
                        ParcelDecalLayout.waybill(), ParcelDecalLayout.zone(), ParcelDecalLayout.stamp()}) {
                    assertTrue(decal.u() >= 0);
                    assertTrue(decal.u() + decal.width() <= tapeLeft);
                    assertTrue(decal.v() + decal.height() <= depth);
                    assertEquals(decal.width(), decal.height(), 0.00001);
                }
                for (int row = 0; row < 4; row++) {
                    var mark = ParcelDecalLayout.mark(width, row);
                    assertTrue(mark.u() >= tapeRight);
                    assertTrue(mark.u() + mark.width() <= width);
                    assertTrue(mark.v() + mark.height() <= depth);
                    assertEquals(5 * ParcelDecalLayout.TEXEL, mark.width(), 0.00001);
                    assertEquals(mark.width(), mark.height(), 0.00001);
                }
            }
        }
    }

    @Test
    void fittedSpritesKeepSquareTexels() {
        var sprite = new SpritePixels(32, 16);
        var fitted = sprite.fit(0, 0, 0.64f, 0.46f);
        assertEquals(0.64f, fitted.width(), 0.00001);
        assertEquals(0.32f, fitted.height(), 0.00001);
        assertEquals(0.07f, fitted.v(), 0.00001);
    }

    @Test
    void packagedTexturesMatchThePixelLayout() throws IOException {
        assertPixels("tape", 4, 8);
        assertPixels("waybill", ParcelDecalLayout.WAYBILL.width(), ParcelDecalLayout.WAYBILL.height());
        assertPixels("zone", ParcelDecalLayout.ZONE.width(), ParcelDecalLayout.ZONE.height());
        for (String icon : new String[]{"fragile", "chilled", "priority", "damaged", "stamp"}) {
            assertPixels(icon, ParcelDecalLayout.MARK.width(), ParcelDecalLayout.MARK.height());
        }
    }

    private void assertPixels(String name, int width, int height) throws IOException {
        try (var stream = Objects.requireNonNull(getClass().getResourceAsStream(
                "/assets/parcelco/textures/decal/" + name + ".png"), name)) {
            var image = ImageIO.read(stream);
            assertEquals(width, image.getWidth(), name);
            assertEquals(height, image.getHeight(), name);
        }
    }
}
