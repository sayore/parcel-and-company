package com.parcelco.client.renderer;

record SpritePixels(int width, int height) {
    Rect at(float u, float v, float texel) {
        return new Rect(u, v, width * texel, height * texel);
    }

    Rect fit(float u0, float v0, float u1, float v1) {
        float scale = Math.min((u1 - u0) / width, (v1 - v0) / height);
        float fittedWidth = width * scale;
        float fittedHeight = height * scale;
        return new Rect((u0 + u1 - fittedWidth) / 2, (v0 + v1 - fittedHeight) / 2,
                fittedWidth, fittedHeight);
    }

    record Rect(float u, float v, float width, float height) {
    }
}
