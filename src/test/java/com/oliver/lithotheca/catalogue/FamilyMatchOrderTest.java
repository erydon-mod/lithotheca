package com.oliver.lithotheca.catalogue;

import net.minecraft.util.Identifier;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FamilyMatchOrderTest {
    @Test
    void entasisFitsStandardCapitalsWhileLargeAnchorsAndHelpersKeepTheirExistingShaftPreferences() {
        var cap = entry(new Identifier("daedalon:glacium_corinthian_capital"), "Glacium Corinthian Capital");
        var shaft = entry(new Identifier("daedalon:glacium_entasis_column"), "Glacium Entasis Column");
        var square = entry("glacium_column_square", "Glacium Square Column");
        var large = entry("glacium_column_circular_double", "Glacium Large Circular Column");
        var plain = CollectionParts.placedPart(cap.id(), cap.id(), key -> key.equals("size") ? "standard" : "");
        assertEquals(CollectionParts.ASSEMBLY, CollectionParts.scorer(cap, plain).applyAsInt(shaft));
        var onEntasis = new CollectionParts.PlacedPart("_entasis_column", false);
        assertTrue(CollectionParts.scorer(cap, onEntasis).applyAsInt(shaft) > CollectionParts.ASSEMBLY);
        var doubleSquare = Map.of("size", "double", "capital_support", "square_shaft");
        var anchor = CollectionParts.placedPart(cap.id(), cap.id(), key -> doubleSquare.getOrDefault(key, ""));
        var anchorScore = CollectionParts.scorer(cap, anchor);
        assertEquals(0, anchorScore.applyAsInt(shaft));
        assertTrue(anchorScore.applyAsInt(square) > anchorScore.applyAsInt(large));
        var helper = CollectionParts.placedPart(cap.id(), new Identifier("daedalon:capital_part"), key -> "");
        var helperScore = CollectionParts.scorer(cap, helper);
        assertEquals(0, helperScore.applyAsInt(shaft));
        assertTrue(helperScore.applyAsInt(large) > helperScore.applyAsInt(square));
        assertEquals(CollectionParts.PlacedPart.NONE, CollectionParts.placedPart(cap.id(),
                new Identifier("anothermod:capital_part"), key -> ""));
    }

    @Test
    void silverTrimVerticalSlopesLeadTheExistingTextureResults() {
        CatalogueEntry target = entry("glacium_trim_silver_slope_vertical", "Glacium Silver Trim Vertical Slope (Ganosis)");
        CatalogueEntry silverBroad = entry("glacium_trim_silver_slope_vertical_shallow_broad", "Glacium Silver Trim Broad Shallow Vertical Slope");
        CatalogueEntry silverNarrow = entry("glacium_trim_silver_slope_vertical_shallow_narrow", "Glacium Silver Trim Narrow Shallow Vertical Slope");
        CatalogueEntry silverPlain = entry("glacium_trim_silver_slope", "Glacium Silver Trim Slope");
        CatalogueEntry bronze = entry("glacium_trim_bronze_slope_vertical", "Glacium Bronze Trim Vertical Slope");
        CatalogueEntry ordinary = entry("glacium_slope_vertical", "Glacium Vertical Slope");

        var score = FamilyMatchOrder.scorer(target, true);
        List<CatalogueEntry> ordered = new ArrayList<>(List.of(ordinary, silverNarrow, silverPlain, bronze, target, silverBroad));
        CatalogueOrder.sort(ordered, target, "", score);

        assertEquals(List.of(target, silverBroad, silverNarrow, silverPlain, bronze, ordinary), ordered);
    }

    @Test
    void verticalSliceAliasHasTheSameFormSimilarityAsItsCanonicalId() {
        CatalogueEntry target = entry("glacium_aged_slice_vertical", "Glacium Aged Vertical Slice");
        CatalogueEntry canonical = entry("glacium_ashlar_slice_vertical", "Glacium Ashlar Vertical Slice");
        CatalogueEntry alias = entry("glacium_ashlar_vertical_slice", "Glacium Ashlar Vertical Slice");
        CatalogueEntry horizontal = entry("glacium_ashlar_slice_horizontal", "Glacium Ashlar Horizontal Slice");
        var score = FamilyMatchOrder.scorer(target, true);

        assertEquals(score.applyAsInt(canonical), score.applyAsInt(alias));
        assertTrue(score.applyAsInt(canonical) > score.applyAsInt(horizontal));
    }

    @Test
    void shapesPrioritiseTheExistingFinishAndThirdPartyScoringStaysSeparate() {
        CatalogueEntry target = entry("glacium_trim_silver_slope_vertical", "Glacium Silver Trim Vertical Slope");
        CatalogueEntry silverStairs = entry("glacium_trim_silver_stairs", "Glacium Silver Trim Stairs");
        CatalogueEntry bronzeSlope = entry("glacium_trim_bronze_slope_vertical", "Glacium Bronze Trim Vertical Slope");
        var score = FamilyMatchOrder.scorer(target, false);

        assertTrue(score.applyAsInt(silverStairs) > score.applyAsInt(bronzeSlope));
        assertTrue(FamilyMatchOrder.supports(entry(new Identifier("conquest", "brown_plaster_slab"), "Brown Plaster Slab")));
        assertFalse(FamilyMatchOrder.supports(entry(new Identifier("mythrais", "brown_plaster_slab"), "Brown Plaster Slab")));
        assertFalse(FamilyMatchOrder.supports(entry(new Identifier("minecraft", "stone"), "Stone")));
    }

    @Test
    void aVisibleByzantineHeadAndAFittedCapitalPreferTheCorrespondingModel() {
        Map<String, String> head = Map.of("part", "capital", "capital", "guilloche");
        CatalogueEntry square = entry("glacium_column_square", "Glacium Square Column");
        CatalogueEntry gothic = entry("glacium_column_gothic", "Glacium Gothic Column");
        CatalogueEntry byzantine = entry(new Identifier("daedalon:glacium_byzantine_capital"), "Glacium Byzantine Capital");
        CatalogueEntry gothicCapital = entry(new Identifier("daedalon:glacium_gothic_capital"), "Glacium Gothic Capital");
        String preference = CollectionParts.preferredCompanion(square.id(), key -> head.getOrDefault(key, ""));
        var score = FamilyMatchOrder.scorer(square, false, preference);
        assertTrue(score.applyAsInt(byzantine) > score.applyAsInt(gothicCapital));
        assertEquals("_gothic_capital", CollectionParts.preferredCompanion(gothic.id(), key -> head.getOrDefault(key, "")));
        assertEquals("", CollectionParts.preferredCompanion(square.id(), key -> key.equals("capital") ? "guilloche" : "shaft"));
        Map<String, String> fitted = Map.of("capital_support", "square_shaft", "size", "standard");
        var reverse = FamilyMatchOrder.scorer(gothicCapital, false,
                CollectionParts.preferredCompanion(gothicCapital.id(), key -> fitted.getOrDefault(key, "")));
        assertTrue(reverse.applyAsInt(square) > reverse.applyAsInt(gothic));
    }

    @Test
    void actualPartnersKeepTheirDesignAndFinishWhenThePlayerWidensFilters() {
        var target = entry("glacium_aged_slope_steep_lower", "Glacium Aged Steep Lower Slope");
        var score = FamilyMatchOrder.scorer(target, false);
        var partner = entry("glacium_aged_slope_steep_upper", "Glacium Aged Steep Upper Slope");
        assertTrue(score.applyAsInt(partner) > score.applyAsInt(entry("glacium_aged_slope_shallow_upper", "Shallow Upper")));
        assertTrue(score.applyAsInt(partner) > score.applyAsInt(entry("glacium_slope_steep_upper", "Steep Upper")));
        var column = entry("glacium_aged_column_circular", "Glacium Aged Circular Column");
        var matching = entry(new Identifier("daedalon:glacium_aged_gothic_capital"), "Glacium Aged Gothic Capital");
        var wrongStone = entry(new Identifier("daedalon:aganite_aged_gothic_capital"), "Aganite Aged Gothic Capital");
        var wrongFinish = entry(new Identifier("daedalon:glacium_gothic_capital"), "Glacium Gothic Capital");
        var ordinary = entry("glacium_aged_slab", "Glacium Aged Slab");
        var shapes = FamilyMatchOrder.scorer(column, false);
        assertTrue(shapes.applyAsInt(matching) > shapes.applyAsInt(ordinary));
        assertTrue(shapes.applyAsInt(ordinary) > shapes.applyAsInt(wrongStone));
        assertTrue(shapes.applyAsInt(ordinary) > shapes.applyAsInt(wrongFinish));
    }

    @Test
    void relatedGeometryComesAfterOtherShaftsAndBeforeIncidentalNameMatches() {
        var target = entry("glacium_column_circular", "Glacium Circular Column");
        var score = FamilyMatchOrder.scorer(target, false);
        var cylinder = entry(new Identifier("themelios:glacium_cylinder_large"), "Glacium Large Cylinder");
        assertTrue(score.applyAsInt(entry("glacium_column_square", "Glacium Square Column")) > score.applyAsInt(cylinder));
        assertTrue(score.applyAsInt(cylinder) > score.applyAsInt(entry("glacium_chimney_circular", "Glacium Circular Chimney")));
        var cylinderScore = FamilyMatchOrder.scorer(cylinder, false);
        var smallCylinder = entry(new Identifier("themelios:glacium_cylinder_small"), "Glacium Small Cylinder");
        assertTrue(cylinderScore.applyAsInt(smallCylinder) > cylinderScore.applyAsInt(target));
    }

    private static CatalogueEntry entry(String path, String name) {
        return entry(new Identifier("erydon", path), name);
    }

    private static CatalogueEntry entry(Identifier id, String name) {
        var facts = CatalogueClassifier.classify(id, CatalogueClassifier.UNKNOWN, List.of());
        return CatalogueClassifier.entry(id, facts, List.of(), name);
    }
}
