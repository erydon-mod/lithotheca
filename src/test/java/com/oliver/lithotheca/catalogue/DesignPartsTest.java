package com.oliver.lithotheca.catalogue;

import net.minecraft.util.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DesignPartsTest {
    @Test
    void conquestRanksOnlyTheMatchingShaftAndItsFittings() {
        var shaft = entry("conquest:limestone_column");
        var capital = entry("conquest:limestone_column_with_limestone_doric_capital");
        var base = entry("conquest:limestone_column_with_limestone_base");
        var score = DesignParts.scorer(shaft);
        assertTrue(score.applyAsInt(capital) > score.applyAsInt(base));
        assertTrue(score.applyAsInt(base) > 0);
        assertTrue(DesignParts.scorer(capital).applyAsInt(shaft) > 0);
        assertEquals(0, score.applyAsInt(entry("conquest:limestone_column_with_limestone_doric_capital_pillar")));
        assertEquals(0, score.applyAsInt(entry("conquest:marble_column_with_marble_doric_capital")));
    }

    @Test
    void conquestPlainPillarsPreferTheirExactSubstrateCapitalInBothDirections() {
        for (String surface : List.of("andesite", "acacia_wood_plank")) {
            var pillar = entry("conquest:" + surface + "_pillar");
            var capital = entry("conquest:" + surface + "_capital");
            assertTrue(DesignParts.scorer(pillar).applyAsInt(capital) > 0);
            assertTrue(DesignParts.scorer(capital).applyAsInt(pillar) > 0);
            assertEquals(0, DesignParts.scorer(pillar).applyAsInt(entry("conquest:birch_wood_plank_capital")));
            assertEquals(0, DesignParts.scorer(capital).applyAsInt(entry("conquest:" + surface + "_capital_pillar")));
            assertEquals(0, DesignParts.scorer(pillar).applyAsInt(entry("conquest:" + surface + "_capital_pillar")));
        }
    }

    @Test
    void conquestKeepsThePhysicalSizeAndTheTrimOfAComposite() {
        var shaft = entry("conquest:blue_column_pillar");
        var capital = entry("conquest:blue_column_with_marble_doric_capital_pillar");
        var score = DesignParts.scorer(shaft);
        assertTrue(score.applyAsInt(capital) > 0);
        assertTrue(score.applyAsInt(entry("conquest:blue_column_with_sandstone_base_pillar")) > 0);
        assertEquals(0, score.applyAsInt(entry("conquest:blue_column_with_marble_doric_capital")));
        assertEquals(0, score.applyAsInt(entry("conquest:blue_column_with_marble_doric_capital_vertical_quarter")));
        assertTrue(DesignParts.scorer(capital).applyAsInt(entry("conquest:blue_column_with_marble_base_pillar")) > 0);
        assertEquals(0, DesignParts.scorer(capital).applyAsInt(entry("conquest:blue_column_with_sandstone_base_pillar")));
        assertTrue(DesignParts.scorer(entry("conquest:polished_parian_marble_column_base_wall"))
                .applyAsInt(entry("conquest:polished_parian_marble_column_capital_wall")) > 0);
    }

    @Test
    void authoredInferredCounterpartsRequireTheEntireDesignAndSectionSize() {
        var shaft = entry("mythrais:cloverleaf_column_stone");
        var capital = entry("mythrais:cloverleaf_column_capital_stone");
        var base = entry("mythrais:cloverleaf_column_base_stone");
        var half = entry("mythrais:cloverleaf_column_capital_half_stone");
        var score = RelatedBlocks.scorer(shaft, false);
        assertTrue(score.applyAsInt(shaft) > score.applyAsInt(capital));
        assertTrue(score.applyAsInt(capital) > score.applyAsInt(base));
        assertTrue(score.applyAsInt(base) > score.applyAsInt(half));
        assertEquals(0, DesignParts.scorer(shaft).applyAsInt(half));
        assertTrue(DesignParts.scorer(entry("mythrais:cloverleaf_column_half_stone")).applyAsInt(half) > 0);
        assertEquals(0, DesignParts.scorer(shaft).applyAsInt(entry("mythrais:ruined_cloverleaf_column_base_stone")));
        assertEquals(0, DesignParts.scorer(shaft).applyAsInt(entry("other:cloverleaf_column_capital_stone")));
        assertTrue(DesignParts.scorer(entry("mythrais:dark_gothic_tracery_pillar_half_middle_stone"))
                .applyAsInt(entry("mythrais:dark_gothic_tracery_pillar_half_upper_stone")) > 0);
        var numbered = entry("mythrais:pillar_middle_01_stone");
        var numberedCapital = entry("mythrais:pillar_capital_01_stone");
        assertTrue(RelatedBlocks.scorer(numbered, false).applyAsInt(numberedCapital) > 0);
        assertEquals(0, RelatedBlocks.scorer(numbered, true).applyAsInt(numberedCapital));
    }

    @Test
    void anExplicitProfileFormCanRuleOutAnApparentIdRelationship() {
        var shaft = entry("builder:cloverleaf_column_stone");
        var capital = entry("builder:cloverleaf_column_capital_stone");
        var facts = CatalogueClassifier.classify(capital.id(), "Block", List.of());
        var ornament = CatalogueClassifier.entry(capital.id(), facts, List.of(), "Display sign", "",
                new CatalogueProfile.Entry(null, null, null, "Sign", List.of()), true);
        assertEquals(0, DesignParts.scorer(shaft).applyAsInt(ornament));
        assertEquals(0, DesignParts.scorer(ornament).applyAsInt(shaft));
        var profiledCapital = CatalogueClassifier.entry(capital.id(), facts, List.of(), "Capital", "",
                new CatalogueProfile.Entry(null, null, null, "column capital", List.of()), true);
        assertTrue(DesignParts.scorer(shaft).applyAsInt(profiledCapital) > 0);
    }

    private static CatalogueEntry entry(String value) {
        Identifier id = new Identifier(value);
        var facts = CatalogueClassifier.classify(id, CatalogueClassifier.UNKNOWN, List.of());
        return CatalogueClassifier.entry(id, facts, List.of(), id.getPath().replace('_', ' '));
    }
}
