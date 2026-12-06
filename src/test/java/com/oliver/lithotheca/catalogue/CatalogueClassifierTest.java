package com.oliver.lithotheca.catalogue;

import net.minecraft.util.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogueClassifierTest {
    @Test
    void classifiesDaedalonByItsAuthoredFormsAndNamedStyles() {
        CatalogueClassifier.Facts lantern = classify("daedalon:portorium_aged_gothic_lantern");
        assertEquals("Portorium", lantern.material());
        assertEquals("Aged", lantern.texture());
        assertEquals("Lantern", lantern.shape());
        assertEquals("Gothic", lantern.style());

        CatalogueClassifier.Facts frieze = classify("daedalon:portorium_aged_byzantine_frieze");
        assertEquals("Frieze", frieze.shape());
        assertEquals("Byzantine", frieze.style());
        assertEquals("Panel", classify("daedalon:portorium_gothic_wall_panel").shape());
        assertEquals("Basin", classify("daedalon:portorium_georgian_fountain_basin").shape());
        assertEquals("Bench", classify("daedalon:portorium_hedra").shape());
    }

    @Test
    void distinguishesStyleAndMotifWhileKeepingSharedSearchVocabulary() {
        assertEquals("Gothic", classify("erydon:portorium_aged_arch_gothic").style());
        assertEquals("Gothic Ornate", classify("erydon:portorium_aged_surround_gothic_ornate").style());
        assertEquals("Byzantine", classify("erydon:portorium_aged_cornice_byzantine").style());

        Identifier id = new Identifier("erydon:portorium_guilloche_bronze_block");
        CatalogueClassifier.Facts inlay = classify(id.toString());
        assertEquals("Guilloche Bronze", inlay.texture());
        assertEquals("Core", inlay.style());
        CatalogueEntry entry = CatalogueClassifier.entry(id, inlay, List.of("style:byzantine"), "Portorium Bronze Guilloche Inlay");
        assertEquals("Core", entry.style());
        assertTrue(entry.searchText().contains("byzantine"));
    }

    @Test
    void keepsPatternFinishesSeparateAcrossMatchingShapes() {
        assertEquals("Herringbone Grout", classify("erydon:portorium_herringbone_grout_block").texture());
        assertEquals("Herringbone Grout", classify("themelios:portorium_herringbone_grout_slab").texture());
        assertEquals("Herringbone Bronze", classify("erydon:portorium_herringbone_bronze_slab").texture());
        assertEquals("Weave Grout", classify("erydon:calacattum_portorium_weave_grout_block").texture());
        assertEquals("Weave Bronze", classify("erydon:calacattum_portorium_weave_bronze_block").texture());
        assertEquals("Trim Bronze", classify("themelios:portorium_trim_bronze_block").texture());
        assertEquals("Trim Silver", classify("themelios:portorium_trim_silver_block").texture());
    }

    @Test
    void separatesAgedTiledFromAgedAndTiledAcrossTheCollection() {
        assertEquals("Aged", classify("erydon:glacium_aged_block").texture());
        assertEquals("Aged", classify("themelios:glacium_aged_slab").texture());
        assertEquals("Tiled", classify("erydon:glacium_tiled_block").texture());
        assertEquals("Tiled", classify("themelios:glacium_tiled_slab").texture());

        CatalogueClassifier.Facts block = classify("erydon:glacium_aged_tiled_block");
        assertEquals("Aged Tiled", block.texture());
        assertEquals("Block", block.shape());
        assertTrue(block.searchTerms().contains("weathered"));

        CatalogueClassifier.Facts slab = classify("themelios:glacium_aged_tiled_slab");
        assertEquals("Aged Tiled", slab.texture());
        assertEquals("Slab", slab.shape());
    }

    @Test
    void everySurfaceCoverHasItsOwnMaterialAndBothPlacedFinishes() {
        for (String material : List.of("White", "Black", "Bronze", "Silver")) {
            var id = new Identifier("erydon", "cover_" + material.toLowerCase(java.util.Locale.ROOT));
            var cover = CatalogueClassifier.classify(id, "Block", List.of());
            assertEquals("Cover", cover.shape());
            assertEquals(material, cover.material());
            assertEquals("Matte / Gloss", cover.texture());
            assertEquals("Core", cover.style());
        }
    }

    @Test
    void recognisesGlazingAndSpecialistFormsFromTheirRegisteredIds() {
        assertEquals("Plinth", classify("erydon:glacium_aged_ektabron").shape());
        assertEquals("Brazier", classify("erydon:glacium_brazier").shape());
        assertEquals("Oil Burner", classify("erydon:glacium_oil_burner").shape());
        assertEquals("Pane", classify("erydon:glazing_framed_tinted").shape());
        assertEquals("Block", classify("erydon:glazing_bronze_block").shape());
        assertEquals("Vertical Layer", classify("erydon:glazing_crystal_layer_vertical").shape());
        var diagonal = classify("erydon:glazing_framed_bronze_vertical_diagonal");
        assertEquals("Slope", diagonal.shape());
        assertEquals("Glass", diagonal.material());
        assertEquals("Bronze", diagonal.texture());
        assertEquals("White", classify("erydon:ceiling_coffered_modern_white_small").material());
        assertEquals("Glacium", classify("erydon:glacium_ceiling_coffered_modern_white_small").material());
    }

    @Test
    void keepsMotifsWithTheirArchitectureAndGlauxWithBronzeStatues() {
        var panel = classify("daedalon:white_byzantine_wall_panel");
        assertEquals("White", panel.material());
        assertEquals("White", panel.texture());
        assertEquals("Panel", panel.shape());
        assertEquals("Frieze", classify("daedalon:glacium_aged_byzantine_frieze").shape());
        var owl = classify("daedalon:glaux");
        assertEquals("Statue", owl.shape());
        assertEquals("Bronze", owl.material());
    }

    @Test
    void recognisesOnlyNamedCollectionStonesAndTheirWeaves() {
        assertTrue(CatalogueClassifier.isFamilyStone("Glacium"));
        assertTrue(CatalogueClassifier.isFamilyStone("Kylorion / Glacium"));
        assertFalse(CatalogueClassifier.isFamilyStone("Marble"));
        assertFalse(CatalogueClassifier.isFamilyStone("Glacium / Bronze"));
    }

    @Test
    void entasisSearchAddsCommonFormsToFreshAndAgedCachedFacts() {
        for (String path : List.of("glacium_entasis_column", "aganite_aged_entasis_column")) {
            var id = new Identifier("daedalon", path);
            var facts = CatalogueClassifier.classify(id, CatalogueClassifier.UNKNOWN, List.of("reeded", "column shaft"));
            var column = CatalogueClassifier.entry(id, facts, List.of(), path);
            for (String term : List.of("reeded", "column", "columns", "shaft", "shafts", "pillar", "pillars", "taper", "tapered")) {
                assertTrue(column.searchText().contains(term), path + " / " + term);
            }
            assertEquals("Column", column.shape());
            assertEquals(path.contains("_aged_") ? "Aged" : "Standard", column.texture());
        }
        var urn = new Identifier("daedalon", "glacium_greek_urn");
        assertFalse(CatalogueClassifier.entry(urn, classify(urn.toString()), List.of(), "Urn").searchText().contains("taper"));
    }

    private static CatalogueClassifier.Facts classify(String id) {
        return CatalogueClassifier.classify(new Identifier(id), CatalogueClassifier.UNKNOWN, List.of());
    }
}
