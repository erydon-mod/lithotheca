package com.oliver.lithotheca.catalogue;

import net.minecraft.util.Identifier;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FamilyTextureMatchTest {
    @Test
    void hewnGlaciumShowsTheStoneItsWeavesAndThenEquivalentHewnBlocks() {
        var target = entry("erydon:glacium_hewn_block");
        var rock = entry("erydon:glacium_rock_block");
        var rosette = entry("erydon:glacium_rosette_silver_block");
        var weave = entry("erydon:kylorion_glacium_weave_bronze_block");
        var marble = entry("erydon:nerium_hewn_block");
        var sandstone = entry("erydon:psamatheon_hewn_block");
        var scope = FamilyTextureMatch.forEntry(target);
        var results = new ArrayList<>(List.of(sandstone, marble, rosette, weave, rock, target));
        assertTrue(results.stream().allMatch(scope::includes));
        assertFalse(scope.includes(entry("erydon:nerium_tiled_block")));
        assertFalse(scope.includes(entry("erydon:nerium_hewn_slab")));
        assertFalse(scope.includes(entry("thirdparty:glacium_hewn_block")));
        CatalogueOrder.sort(results, target, "", FamilyMatchOrder.scorer(target, true));
        results.sort(Comparator.comparingInt(scope::materialTier));
        assertEquals(List.of(target, rock, rosette, weave, marble, sandstone), results);
    }

    @Test
    void changingStonePreservesTheDesignOrientationAndTrim() {
        var arch = FamilyTextureMatch.forEntry(entry("erydon:glacium_hewn_arch_romanesque"));
        assertTrue(arch.includes(entry("erydon:aganite_hewn_arch_romanesque")));
        assertFalse(arch.includes(entry("erydon:aganite_hewn_arch_gothic")));
        var narrow = FamilyTextureMatch.forEntry(entry("erydon:glacium_trim_silver_slope_vertical_shallow_narrow"));
        assertTrue(narrow.includes(entry("erydon:nerium_trim_silver_slope_vertical_shallow_narrow")));
        assertFalse(narrow.includes(entry("erydon:nerium_trim_silver_slope_vertical_shallow_broad")));
        assertFalse(narrow.includes(entry("erydon:nerium_trim_bronze_slope_vertical_shallow_narrow")));
        var spartan = FamilyTextureMatch.forEntry(entry("daedalon:statue_spartan_promachos_glacium_aged"));
        assertTrue(spartan.includes(entry("daedalon:statue_spartan_promachos_aganite_aged")));
        assertFalse(spartan.includes(entry("daedalon:aganite_aged_zeus_statue")));
    }

    @Test
    void coversAndOlympianSelectorsKeepTheirAuthoredMaterialAlternatives() {
        var cover = FamilyTextureMatch.forEntry(entry("erydon:cover_white"));
        assertTrue(cover.includes(entry("erydon:cover_bronze")));
        assertTrue(cover.includes(entry("erydon:cover_silver")));
        assertTrue(cover.includes(entry("erydon:cover_black")));
        var selector = FamilyTextureMatch.forEntry(entry("daedalon:glacium_aged_olympian_god_statue"));
        assertTrue(selector.includes(entry("daedalon:aganite_aged_olympian_god_statue")));
        assertTrue(selector.includes(entry("daedalon:silver_olympian_god_statue")));
        assertFalse(selector.includes(entry("daedalon:aganite_aged_zeus_statue")));
        assertFalse(selector.includes(entry("daedalon:aganite_olympian_god_statue")));
        assertNull(FamilyTextureMatch.forEntry(entry("conquest:dark_limestone_ashlar_slab")));
    }

    private static CatalogueEntry entry(String id) {
        var item = new Identifier(id);
        var facts = CatalogueClassifier.classify(item, CatalogueClassifier.UNKNOWN, List.of());
        return CatalogueClassifier.entry(item, facts, List.of(), item.getPath().replace('_', ' '));
    }
}
