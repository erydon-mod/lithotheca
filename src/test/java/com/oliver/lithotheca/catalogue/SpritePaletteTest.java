package com.oliver.lithotheca.catalogue;

import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BasicBakedModel;
import net.minecraft.client.resource.metadata.AnimationResourceMetadata;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.client.texture.SpriteDimensions;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.function.Function;

import static com.oliver.lithotheca.catalogue.BlockColour.*;
import static org.junit.jupiter.api.Assertions.*;

class SpritePaletteTest {
    @Test
    void animatedFramesRespectSheetLayoutTransparencyAndTint() {
        try (NativeImage sheet = new NativeImage(4, 4, false)) {
            for (int y = 0; y < 4; y++) {
                for (int x = 0; x < 4; x++) {
                    int abgr = y < 2 ? 0xff00ffff : x < 2 ? 0xffff0000 : 0x000000ff;
                    sheet.setColor(x, y, abgr);
                }
            }
            ColourSamples palette = SpritePalette.sample(sheet, 2, 2, new int[]{2, 3}, 0xffffff, SpritePalette.WHOLE);
            assertEquals(BLUE.bit(), palette.mask("test:flower"));
            ColourSamples tinted = SpritePalette.sample(sheet, 2, 2, new int[]{0}, 0x00ff00, SpritePalette.WHOLE);
            assertEquals(GREEN.bit(), tinted.mask("test:flower"));
        }
    }

    @Test
    void bakedModelUsesThePaintedSectionsAndEachFacesOwnTint() {
        var sheet = new NativeImage(16, 16, false);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) sheet.setColor(x, y, x < 8 ? 0xffffffff : 0xffff0000);
        }
        try (var contents = new SpriteContents(new Identifier("test", "atlas_tile"), new SpriteDimensions(16, 16),
                sheet, AnimationResourceMetadata.EMPTY)) {
            Sprite sprite = new TestSprite(contents);
            var sides = new EnumMap<Direction, List<BakedQuad>>(Direction.class);
            for (Direction side : Direction.values()) sides.put(side, List.of());
            sides.put(Direction.UP, List.of(quad(sprite, 0, 8, 1)));
            var model = new BasicBakedModel(List.of(quad(sprite, 0, 8, 0)), sides, false, true, true, sprite, null, null);
            ColourSamples samples = new ColourSamples();
            BlockColours.addModel(model, null, index -> index == 1 ? 0xdc2d28 : 0x2b9949, samples);
            // Blue is on this atlas tile too, but neither face uses that area.
            assertEquals(GREEN.bit() | RED.bit(), samples.mask("test:flower"));
        }
    }

    @Test
    void bedsBoxesAndBannersUseTheirRenderedDyeInsteadOfTheGenericParticle() {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        try (var white = solidSprite(0xffffffff); var red = solidSprite(0xff2020dd);
             var blue = solidSprite(0xffdd4420)) {
            Function<net.minecraft.client.util.SpriteIdentifier, Sprite> atlases = id -> {
                String path = id.getTextureId().getPath();
                if (path.endsWith("red")) return new TestSprite(red);
                if (path.endsWith("blue")) return new TestSprite(blue);
                assertEquals("entity/banner/base", path);
                return new TestSprite(white);
            };
            for (Block block : List.of(Blocks.RED_BED, Blocks.RED_BANNER, Blocks.RED_SHULKER_BOX)) {
                ColourSamples sample = new ColourSamples();
                BlockColours.addVanillaEntity(block.getDefaultState(), atlases, sample);
                assertEquals(RED.bit(), sample.mask("test:cloth"));
            }
            for (Block block : List.of(Blocks.BLUE_BED, Blocks.BLUE_BANNER, Blocks.BLUE_SHULKER_BOX)) {
                ColourSamples sample = new ColourSamples();
                BlockColours.addVanillaEntity(block.getDefaultState(), atlases, sample);
                assertEquals(BLUE.bit(), sample.mask("test:cloth"));
            }
        }
    }

    private static SpriteContents solidSprite(int colour) {
        var image = new NativeImage(1, 1, false);
        image.setColor(0, 0, colour);
        return new SpriteContents(new Identifier("test", "cloth"), new SpriteDimensions(1, 1), image,
                AnimationResourceMetadata.EMPTY);
    }

    private static BakedQuad quad(Sprite sprite, int minU, int maxU, int tint) {
        int[] vertices = new int[32];
        for (int i = 0; i < 4; i++) {
            vertices[i * 8 + 4] = Float.floatToIntBits(sprite.getFrameU(i == 1 || i == 2 ? maxU : minU));
            vertices[i * 8 + 5] = Float.floatToIntBits(sprite.getFrameV(i < 2 ? 0 : 16));
        }
        return new BakedQuad(vertices, tint, Direction.NORTH, sprite, false);
    }

    private static final class TestSprite extends Sprite {
        TestSprite(SpriteContents contents) {
            super(new Identifier("test", "atlas"), contents, 128, 128, 16, 32);
        }
    }
}
