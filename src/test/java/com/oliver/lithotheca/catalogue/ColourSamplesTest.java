package com.oliver.lithotheca.catalogue;

import org.junit.jupiter.api.Test;

import static com.oliver.lithotheca.catalogue.BlockColour.*;
import static org.junit.jupiter.api.Assertions.*;

class ColourSamplesTest {
    @Test
    void transparentPaddingAndFaintFringesDoNotOutvoteVisiblePetals() {
        var pixels = new ColourSamples();
        add(pixels, 0x00FF00FF, 1024);
        assertTrue(pixels.isEmpty());
        add(pixels, 0x02FF0000, 128);
        add(pixels, 0xFF5A5E41, 92);
        add(pixels, 0xFFBB92BB, 8);
        assertEquals(GREEN.bit() | PINK.bit(), pixels.mask("custom:spray", true));
    }

    @Test
    void separatesDistinctPetalHuesAndKeepsSmallFlowerHeads() {
        var leaves = new ColourSamples();
        add(leaves, 0xFF5A5E41, 88);
        var flowers = new ColourSamples();
        add(flowers, 0xFF9B7292, 6);
        add(flowers, 0xFFEFB0ED, 6);
        leaves.merge(flowers);
        assertEquals(GREEN.bit() | PURPLE.bit() | PINK.bit(), leaves.mask("conquest:wisteria_blossoms"));
        assertEquals(GREEN.bit(), leaves.mask("custom:tile", false));
    }

    @Test
    void aSpeciesOrModNameCannotOverrideVisibleColours() {
        var leaves = new ColourSamples();
        leaves.add(0xFF566336);
        assertEquals(GREEN.bit(), leaves.mask("pink:orange_tree_leaves"));
        assertEquals(GREEN.bit(), leaves.mask("conquest:wisteria_leaves"));
        assertEquals(GREEN.bit(), leaves.mask("minecraft:pink_wool"));
        var dry = new ColourSamples();
        dry.add(0xFF594E2A);
        assertEquals(BROWN.bit(), dry.mask("conquest:dead_reeds"));
    }

    @Test
    void neutralShadowsAndSingleStrayPixelsDoNotAddUnrelatedColours() {
        var stone = new ColourSamples();
        add(stone, 0xFF454C4F, 65); // actual vanilla grey wool
        add(stone, 0xFF515151, 33);
        stone.add(0xFF000000);
        stone.add(0xFFFFFFFF);
        assertEquals(GREY.bit(), stone.mask("minecraft:gray_wool"));
        var dark = new ColourSamples();
        dark.add(0xFF20131C); // blackstone with a slight red cast
        assertEquals(BLACK.bit(), dark.mask("minecraft:blackstone"));
    }

    @Test
    void recognisesPatternsAndLiteralDyesWithoutGuessingAtMissingSprites() {
        var plaid = new ColourSamples();
        for (BlockColour colour : new BlockColour[]{BLUE, YELLOW, BLACK, WHITE}) {
            add(plaid, colour.swatch(), 32);
        }
        add(plaid, BLACK.swatch(), 4);
        assertEquals(BLUE.bit() | YELLOW.bit() | BLACK.bit() | WHITE.bit(), plaid.mask("custom:plaid"));
        var absent = new ColourSamples();
        assertEquals(GREY.bit(), absent.mask("minecraft:gray_concrete"));
        assertEquals(BLUE.bit(), absent.mask("minecraft:light_blue_stained_glass_pane"));
        assertEquals(0, absent.mask("conquest:black_knapweed"));
    }

    @Test
    void dropdownKeysAndSwatchesRoundTripThroughTheAnalyser() {
        for (var colour : BlockColour.values()) {
            var samples = new ColourSamples();
            samples.add(colour.swatch());
            assertSame(colour, BlockColour.fromKey(colour.key()));
            assertEquals(colour.bit(), samples.mask("test:swatch"), colour.key());
        }
        assertNull(BlockColour.fromKey("missing"));
    }

    private static void add(ColourSamples samples, int argb, int repetitions) {
        for (int i = 0; i < repetitions; i++) samples.add(argb);
    }
}
