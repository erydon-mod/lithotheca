package com.oliver.lithotheca.catalogue;

import com.oliver.lithotheca.mixin.LithothecaSpriteContentsAccessor;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteContents;

import java.util.HashMap;
import java.util.Map;

/** Reads the already decoded atlas images on the client thread. Never owns or closes them. */
final class SpritePalette {
    static final long WHOLE = -1L;
    private static final int GRID = 32;
    private static final int MAX_FRAMES = 4;
    private final Map<SampleKey, ColourSamples> samples = new HashMap<>();

    ColourSamples colours(Sprite sprite, int tint, long region) {
        var key = new SampleKey(sprite.getContents(), tint, region);
        return samples.computeIfAbsent(key, SpritePalette::sample);
    }

    private static ColourSamples sample(SampleKey key) {
        SpriteContents sprite = key.sprite();
        NativeImage image = ((LithothecaSpriteContentsAccessor) sprite).lithotheca$getImage();
        int width = sprite.getWidth();
        int height = sprite.getHeight();
        if (image == null || image.getFormat() != NativeImage.Format.RGBA) return new ColourSamples();
        // Vanilla's static getDistinctFrameCount stream contains 1; its only valid image frame is 0.
        int[] frames = width == image.getWidth() && height == image.getHeight()
                ? new int[]{0} : sprite.getDistinctFrameCount().toArray();
        return sample(image, width, height, frames, key.tint(), key.region());
    }

    static ColourSamples sample(NativeImage image, int width, int height, int[] frames, int tint, long region) {
        ColourSamples result = new ColourSamples();
        int columns = image.getWidth() / width;
        int rows = image.getHeight() / height;
        int frameCount = Math.min(frames.length, MAX_FRAMES);
        for (int i = 0; i < frameCount; i++) {
            int frame = frames[frameCount == 1 ? 0 : i * (frames.length - 1) / (frameCount - 1)];
            if (frame < 0 || frame >= columns * rows) continue;
            int left = frame % columns * width;
            int top = frame / columns * height;
            // Divide one tile's sample budget across the frames. An animated decal should carry
            // the same weight as a still decal of the same size when it is combined with foliage.
            for (int y = 0; y < GRID; y++) {
                int sy = top + ((2 * y + 1) * height) / (2 * GRID);
                for (int x = (i + y) % frameCount; x < GRID; x += frameCount) {
                    if (region != WHOLE && (region & (1L << ((y / 4) * 8 + x / 4))) == 0) continue;
                    int sx = left + ((2 * x + 1) * width) / (2 * GRID);
                    int abgr = image.getColor(sx, sy);
                    int red = (abgr & 255) * ((tint >>> 16) & 255) / 255;
                    int green = ((abgr >>> 8) & 255) * ((tint >>> 8) & 255) / 255;
                    int blue = ((abgr >>> 16) & 255) * (tint & 255) / 255;
                    result.add((abgr & 0xff000000) | (red << 16) | (green << 8) | blue);
                }
            }
        }
        return result;
    }

    /** Track which eighths of this sprite the model actually uses, especially for texture sheets. */
    static long region(BakedQuad quad) {
        int[] vertices = quad.getVertexData();
        int stride = vertices.length / 4;
        if (stride < 6) return WHOLE;
        Sprite sprite = quad.getSprite();
        float minX = 16, minY = 16, maxX = 0, maxY = 0;
        for (int i = 0; i < 4; i++) {
            float u = sprite.getFrameFromU(Float.intBitsToFloat(vertices[stride * i + 4]));
            float v = sprite.getFrameFromV(Float.intBitsToFloat(vertices[stride * i + 5]));
            minX = Math.min(minX, u);
            minY = Math.min(minY, v);
            maxX = Math.max(maxX, u);
            maxY = Math.max(maxY, v);
        }
        return region(minX, minY, maxX, maxY);
    }

    static long region(float minX, float minY, float maxX, float maxY) {
        int left = Math.max(0, Math.min(7, (int) Math.floor(minX / 2)));
        int top = Math.max(0, Math.min(7, (int) Math.floor(minY / 2)));
        int right = Math.max(left + 1, Math.min(8, (int) Math.ceil(maxX / 2)));
        int bottom = Math.max(top + 1, Math.min(8, (int) Math.ceil(maxY / 2)));
        long row = ((1L << (right - left)) - 1) << left;
        long mask = 0;
        for (int y = top; y < bottom; y++) mask |= row << (y * 8);
        return mask;
    }

    private record SampleKey(SpriteContents sprite, int tint, long region) {}
}
