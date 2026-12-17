package com.oliver.lithotheca.catalogue;

import com.google.gson.JsonParser;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@EnabledIfEnvironmentVariable(named = "LITHOTHECA_TEST_MODS", matches = ".+")
class InstalledBotanikosColourTest {
    @Test
    void authoredHedgeAndTopiaryLeavesUseSpeciesColoursAndLawnGrassTakesATint() throws IOException {
        Path mods = Path.of(System.getenv("LITHOTHECA_TEST_MODS"));
        List<Path> jars;
        try (var files = Files.list(mods)) {
            jars = files.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().matches("botanikos-fabric-mc1\\.20\\.1-.+\\.jar"))
                    .toList();
        }
        assumeTrue(!jars.isEmpty(), "Requires a Botanikos Fabric 1.20.1 fixture");
        assertEquals(1, jars.size(), () -> "Expected one Botanikos fixture, found " + jars);
        try (FileSystem assets = FileSystems.newFileSystem(jars.get(0))) {
            var metadata = JsonParser.parseString(Files.readString(assets.getPath("/fabric.mod.json"))).getAsJsonObject();
            assertEquals("botanikos", metadata.get("id").getAsString());
            for (String species : List.of("buxus", "yew")) {
                String topiary = "topiary_ball_" + species;
                contains(assets, topiary, "topiary_" + species, 0xffffff, BlockColour.GREEN);
                contains(assets, topiary, "topiary_" + species + "_sprig", 0xffffff, BlockColour.GREEN);
                contains(assets, topiary, "topiary_stem", 0xffffff, BlockColour.BROWN);
            }
            contains(assets, "box_edging", "box_edging_repeat", 0xffffff, BlockColour.GREEN);
            contains(assets, "yew_hedge", "yew_hedge_repeat", 0xffffff, BlockColour.GREEN);
            for (String lawn : List.of("mowed_lawn", "mowed_lawn_layer")) {
                contains(assets, lawn, "mowed_lawn_top", 0x91bd59, BlockColour.GREEN);
                contains(assets, lawn, "mowed_lawn_soil", 0xffffff, BlockColour.BROWN);
            }
        }
    }

    private static void contains(FileSystem assets, String plant, String texture, int tint, BlockColour colour) throws IOException {
        var id = new Identifier("botanikos", plant);
        assertTrue(BotanikosCatalogue.isGardenPlant(id), id::toString);
        var path = assets.getPath("/assets/botanikos/textures/block/" + texture + ".png");
        try (var input = Files.newInputStream(path); var image = NativeImage.read(input)) {
            var samples = SpritePalette.sample(image, image.getWidth(), image.getHeight(), new int[]{0}, tint, SpritePalette.WHOLE);
            assertTrue((samples.mask(id.toString(), true) & colour.bit()) != 0, () -> texture + " should include " + colour);
        }
    }
}
