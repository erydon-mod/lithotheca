package com.oliver.lithotheca.catalogue;

import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OlympianCatalogueTest {
    private static final Identifier MEDALLION = new Identifier("daedalon:glacium_aged_olympian_god_statue");

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
    }

    @Test
    void medallionHasItsOwnFormAndTheNamePlayersSearchFor() {
        CatalogueEntry entry = entry(MEDALLION, "Glacium Aged Olympian God Statue");
        assertEquals("daedalon", entry.source());
        assertEquals("Glacium", entry.material());
        assertEquals("Aged", entry.texture());
        assertEquals("Medallion", entry.shape());
        assertTrue(entry.searchText().contains("medallion"));
        assertTrue(entry.searchText().contains("swap"));
        assertEquals("Statue", entry(new Identifier("daedalon:glacium_aged_zeus_statue"), "Zeus").shape());
        for (String metal : List.of("bronze", "silver")) {
            var metalSelector = entry(new Identifier("daedalon", metal + "_olympian_god_statue"), "");
            assertEquals("Medallion", metalSelector.shape());
            assertEquals(metal, metalSelector.texture().toLowerCase(java.util.Locale.ROOT));
            assertEquals(metalSelector.texture(), metalSelector.material());
        }
    }

    @Test
    void matchingMedallionLeadsOtherStatuesOfTheSameFinish() {
        CatalogueEntry target = entry(new Identifier("daedalon:glacium_aged_zeus_statue"), "Glacium Aged Zeus Statue");
        CatalogueEntry medallion = entry(MEDALLION, "Glacium Aged Olympian God Statue");
        CatalogueEntry poseidon = entry(new Identifier("daedalon:glacium_aged_poseidon_statue"), "Glacium Aged Poseidon Statue");
        for (boolean textures : List.of(false, true)) {
            List<CatalogueEntry> entries = new ArrayList<>(List.of(poseidon, medallion, target));
            CatalogueOrder.sort(entries, target, "", FamilyMatchOrder.scorer(target, textures));
            assertEquals(List.of(target, medallion, poseidon), entries);
        }

        assertFalse(CatalogueItems.isOlympianSelectorFor(MEDALLION, new Identifier("daedalon:glacium_zeus_statue")));
        assertFalse(CatalogueItems.isOlympianSelectorFor(MEDALLION, new Identifier("daedalon:aganite_aged_zeus_statue")));
        assertFalse(CatalogueItems.isOlympianSelectorFor(MEDALLION, new Identifier("daedalon:glacium_aged_spartan_statue")));
        assertFalse(CatalogueItems.isOlympianSelectorFor(MEDALLION, new Identifier("other:glacium_aged_zeus_statue")));
        assertTrue(CatalogueItems.isOlympianSelectorFor(new Identifier("daedalon:bronze_olympian_god_statue"),
                new Identifier("daedalon:bronze_hera_statue")));
    }

    @Test
    void missingOrUnrelatedItemsDoNotBecomeSelectors() {
        assertTrue(CatalogueItems.includes(Items.STONE, new Identifier("minecraft:stone")));
        assertFalse(CatalogueItems.includes(Items.STICK, new Identifier("minecraft:stick")));
        assertFalse(CatalogueItems.includes(Items.STICK, MEDALLION));
        assertFalse(CatalogueItems.includes(Items.AIR, MEDALLION));
        assertFalse(CatalogueItems.isOlympianSelector(new Identifier("other:glacium_olympian_god_statue")));
    }

    private static CatalogueEntry entry(Identifier id, String name) {
        var facts = CatalogueClassifier.classify(id, CatalogueClassifier.UNKNOWN, List.of());
        return CatalogueClassifier.entry(id, facts, List.of(), name);
    }
}
