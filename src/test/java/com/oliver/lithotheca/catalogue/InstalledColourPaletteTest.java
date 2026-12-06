package com.oliver.lithotheca.catalogue;

import com.google.gson.JsonParser;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;

import static com.oliver.lithotheca.catalogue.BlockColour.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Reads Conquest's authored model references and real PNGs independently of the client renderer. */
@EnabledIfEnvironmentVariable(named = "LITHOTHECA_TEST_MODS", matches = ".+")
class InstalledColourPaletteTest {
    private static FileSystem conquest;

    @BeforeAll
    static void openConquest() throws IOException {
        var jar = Path.of(System.getenv("LITHOTHECA_TEST_MODS"), "ConquestReforged-fabric-1.20.1-1.7.0.jar");
        assumeTrue(Files.isRegularFile(jar), "Requires the reviewed Conquest Reforged 1.7.0 fixture");
        conquest = FileSystems.newFileSystem(jar);
    }

    @AfterAll
    static void closeConquest() throws IOException {
        if (conquest != null) conquest.close();
    }

    @Test
    void wisteriaBlossomsShowLeavesAndPetalsWhileLeafBlocksKeepTheirOwnColours() throws IOException {
        var blossoms = itemColours("wisteria_blossoms");
        assertTrue(blossoms.containsAll(Set.of(GREEN, PURPLE, PINK)), blossoms::toString);
        assertEquals(blossoms, placedWisteriaColours("wisteria_blossoms"));
        for (var leaves : Set.of("wisteria_leaves", "wisteria_ground_leaves")) {
            var colours = itemColours(leaves);
            assertTrue(colours.contains(GREEN), leaves);
            assertFalse(colours.contains(PURPLE) || colours.contains(PINK), leaves);
            var placed = placedWisteriaColours(leaves);
            assertTrue(placed.contains(GREEN), leaves);
            assertFalse(placed.contains(PURPLE) || placed.contains(PINK), leaves);
        }
    }

    private static Set<BlockColour> placedWisteriaColours(String path) throws IOException {
        var blockstate = conquest.getPath("/assets/conquest/blockstates/" + path + ".json");
        Identifier model;
        try (var reader = Files.newBufferedReader(blockstate)) {
            var variants = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("variants");
            model = new Identifier(variants.getAsJsonArray("").get(0).getAsJsonObject().get("model").getAsString());
        }
        var samples = new ColourSamples();
        var placed = conquest.getPath("/assets", model.getNamespace(), "models", model.getPath() + ".json");
        try (var reader = Files.newBufferedReader(placed)) {
            // Both leaf templates use the full sprite UVs. These entries register ColorType.NONE.
            var textures = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("textures");
            for (var slot : textures.entrySet()) readTexture(samples, new Identifier(slot.getValue().getAsString()));
        }
        return colours(samples.mask("conquest:" + path));
    }

    @Test
    void flowerAccentsSurviveTheLargerGreenAreas() throws IOException {
        requireColours("buttercups", YELLOW, GREEN);
        requireColours("lavender", PURPLE, GREEN);
        requireColours("poppy", RED, GREEN);
        requireColours("cornflower", BLUE, GREEN);
        requireColours("oxeye_daisy", WHITE, GREEN);
    }

    @Test
    void livingAndDryPlantsKeepDistinctPalettes() throws IOException {
        requireColours("bracken", GREEN);
        var grass = itemColours("dead_grass");
        assertFalse(grass.contains(PURPLE));
        assertTrue(grass.contains(BROWN) || grass.contains(BEIGE) || grass.contains(YELLOW), grass::toString);
    }

    @Test
    void tintTurnsConquestsGreyscaleFernGreen() throws IOException {
        var model = conquest.getPath("/assets/conquest/models/block/fern_1.json");
        try (var reader = Files.newBufferedReader(model)) {
            var faces = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("elements")
                    .get(0).getAsJsonObject().getAsJsonObject("faces");
            assertEquals(0, faces.getAsJsonObject("north").get("tintindex").getAsInt());
        }
        var colormap = conquest.getPath("/assets/minecraft/textures/colormap/grass.png");
        try (var input = Files.newInputStream(colormap); var image = NativeImage.read(input)) {
            // Conquest's grass tint at the vanilla plains temperature and downfall.
            int pixel = image.getColor(50, 173);
            int rgb = ((pixel & 255) << 16) | (pixel & 0xff00) | ((pixel >>> 16) & 255);
            var fern = itemColours("fern_1", rgb);
            assertTrue(fern.contains(GREEN), fern::toString);
            assertFalse(fern.contains(GREY), fern::toString);
        }
    }

    @Test
    void sameAnalysisWorksOnPaintedConstructionAndPlanks() throws IOException {
        var column = new ColourSamples();
        for (var texture : Set.of("blue_column", "blue_column_topbottom")) {
            readTexture(column, new Identifier("conquest", "block/2_advanced_refined/1_stone/4_painted/" + texture));
        }
        var colours = colours(column.mask("conquest:blue_column"));
        assertTrue(colours.contains(BLUE), colours::toString);
        assertTrue(colours.contains(BEIGE) || colours.contains(BROWN), colours::toString);
        var oak = new ColourSamples();
        readTexture(oak, new Identifier("minecraft:block/oak_planks"));
        assertTrue(colours(oak.mask("minecraft:oak_planks")).contains(BROWN));
    }

    private static void requireColours(String id, BlockColour... expected) throws IOException {
        var actual = itemColours(id);
        assertTrue(actual.containsAll(Set.of(expected)), () -> id + " classified as " + actual);
    }

    private static Set<BlockColour> itemColours(String path) throws IOException {
        return itemColours(path, 0xffffff);
    }

    private static Set<BlockColour> itemColours(String path, int tint) throws IOException {
        var model = conquest.getPath("/assets/conquest/models/item/" + path + ".json");
        var samples = new ColourSamples();
        try (var reader = Files.newBufferedReader(model)) {
            var texture = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("textures").get("layer0");
            readTexture(samples, new Identifier(texture.getAsString()), tint);
        }
        return colours(samples.mask("conquest:" + path));
    }

    private static void readTexture(ColourSamples samples, Identifier id) throws IOException {
        readTexture(samples, id, 0xffffff);
    }

    private static void readTexture(ColourSamples samples, Identifier id, int tint) throws IOException {
        var path = conquest.getPath("/assets", id.getNamespace(), "textures", id.getPath() + ".png");
        try (var input = Files.newInputStream(path); var image = NativeImage.read(input)) {
            samples.merge(SpritePalette.sample(image, image.getWidth(), image.getHeight(),
                    new int[]{0}, tint, SpritePalette.WHOLE));
        }
    }

    private static Set<BlockColour> colours(int mask) {
        var result = EnumSet.noneOf(BlockColour.class);
        for (var colour : BlockColour.values()) {
            if ((colour.bit() & mask) != 0) result.add(colour);
        }
        return result;
    }
}
