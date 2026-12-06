package com.oliver.lithotheca.catalogue;

import net.minecraft.util.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BotanikosCatalogueTest {
    @Test
    void hedgesAndTopiaryKeepTheirSpeciesAndCurrentForm() {
        var boxHedge = entry("box_edging");
        var yewHedge = entry("yew_hedge");
        var boxBall = entry("topiary_ball_buxus");
        var yewBall = entry("topiary_ball_yew");
        assertEquals("Boxwood", boxHedge.material());
        assertEquals("Boxwood", boxBall.material());
        assertEquals("Yew", yewHedge.material());
        assertEquals("Yew", yewBall.material());
        for (var hedge : List.of(boxHedge, yewHedge)) {
            assertEquals("Hedges", hedge.style());
            assertEquals("Hedge", hedge.shape());
            assertTrue(hedge.searchText().contains("edging"));
            assertFalse(hedge.searchText().contains("topiary"));
        }
        for (var ball : List.of(boxBall, yewBall)) {
            assertEquals("Topiary", ball.style());
            assertEquals("Topiary Ball", ball.shape());
            assertTrue(ball.searchText().contains("medium"));
            assertTrue(ball.searchText().contains("large"));
            assertFalse(ball.inferred());
        }
        assertTrue(boxHedge.searchText().contains("buxus"));
        assertTrue(yewBall.searchText().contains("taxus"));
        assertFalse(boxHedge.searchText().contains("taxus"));
    }

    @Test
    void aDirtTagCannotReplaceTheSpeciesOfAnAuthoredLawn() {
        for (String path : List.of("mowed_lawn", "mowed_lawn_layer")) {
            var id = new Identifier("botanikos", path);
            var facts = CatalogueClassifier.classify(id, "Unclassified", List.of());
            var lawn = CatalogueClassifier.entry(id, facts, List.of("minecraft:dirt"), "Lawn");
            assertEquals("Grass", lawn.material());
            assertEquals("Lawns", lawn.style());
            assertEquals(path.endsWith("_layer") ? "Lawn Layer" : "Lawn", lawn.shape());
            assertTrue(lawn.searchText().contains("mown"));
            assertTrue(lawn.searchText().contains("turf"));
            assertEquals(CatalogueClassifier.UNKNOWN, lawn.texture());
        }
    }

    @Test
    void speciesCanBeOverriddenByAnInstalledProfile() {
        var id = new Identifier("botanikos", "box_edging");
        var facts = CatalogueClassifier.classify(id, CatalogueClassifier.UNKNOWN, List.of());
        var override = new CatalogueProfile.Entry("Ornamental", "Buxus", null, null, List.of("knot garden"));
        var plant = CatalogueClassifier.entry(id, facts, List.of("botanikos:hedges"), "Boxwood Hedge", "", override, true);
        assertEquals("Buxus", plant.material());
        assertEquals("Ornamental", plant.style());
        assertEquals("Hedge", plant.shape());
        assertTrue(plant.searchText().contains("knot garden"));
    }

    @Test
    void olderSizeModelsAndOtherModsDoNotBecomeCanonicalBotanikosPlants() {
        assertFalse(BotanikosCatalogue.isGardenPlant(new Identifier("another_mod", "box_edging")));
        assertFalse(BotanikosCatalogue.isGardenPlant(new Identifier("botanikos", "topiary_ball_yew_large")));
        assertTrue(entry("future_stone_wall").inferred());
        assertEquals("Wall", entry("future_stone_wall").shape());
    }

    private static CatalogueEntry entry(String path) {
        var id = new Identifier("botanikos", path);
        var facts = CatalogueClassifier.classify(id, CatalogueClassifier.UNKNOWN, List.of());
        return CatalogueClassifier.entry(id, facts, List.of(), path);
    }
}
