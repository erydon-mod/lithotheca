package com.oliver.lithotheca.catalogue;

import net.minecraft.util.Identifier;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogueProfileTest {
    @Test
    void mergesProfileFacetsAndSynonymsOverTheNormalCatalogue() throws IOException {
        var profile = read(profile("builders", """
            [{"id":"builders:marble_slab","category":"Stonework","material":"Calcite",
              "finish":"Honed","searchTerms":["Dressed stone","Dressed stone"]}]
            """));
        Identifier id = new Identifier("builders:marble_slab");
        var facts = CatalogueClassifier.classify(id, "Slab", List.of("building tile"));
        List<String> tags = List.of("c:wood", "c:gothic");
        String name = "Marble Slab";

        CatalogueEntry baseline = CatalogueClassifier.entry(id, facts, tags, name);
        CatalogueEntry withProfile = CatalogueClassifier.entry(id, facts, tags, name, "", profile.entries().get(id), true);
        CatalogueEntry missingRow = CatalogueClassifier.entry(id, facts, tags, name, "", null, true);

        assertEquals("Stonework", withProfile.style());
        assertEquals("Calcite", withProfile.material());
        assertEquals("Honed", withProfile.texture());
        assertEquals(baseline.shape(), withProfile.shape());
        assertEquals(name, withProfile.displayName());
        assertTrue(withProfile.searchText().contains("building tile"));
        assertTrue(withProfile.searchText().endsWith("dressed stone"));
        assertEquals(List.of("Dressed stone"), profile.entries().get(id).searchTerms());
        assertEquals(baseline.material(), missingRow.material());
        assertEquals(baseline.searchText(), missingRow.searchText());
        assertTrue(baseline.inferred());
        assertFalse(missingRow.inferred());
        assertTrue(FamilyMatchOrder.supports(withProfile));
    }

    @Test
    void conquestCanUseAProfileWithoutLosingTheBuiltInFallback() throws IOException {
        Identifier id = new Identifier("conquest:autumnal_oak_leaves");
        var profile = read(profile("conquest", """
            [{"id":"conquest:autumnal_oak_leaves","form":"Oak Foliage"}]
            """));
        var facts = CatalogueClassifier.classify(id, CatalogueClassifier.UNKNOWN, List.of());

        CatalogueEntry withProfile = CatalogueClassifier.entry(id, facts, List.of(), "Oak Leaves", "",
                profile.entries().get(id), true);
        CatalogueEntry builtin = CatalogueClassifier.entry(id, facts, List.of(), "Oak Leaves");

        assertEquals("Trees and Plants", withProfile.style());
        assertEquals("Oak", withProfile.material());
        assertEquals("Autumnal", withProfile.texture());
        assertEquals("Oak Foliage", withProfile.shape());
        assertEquals("Leaves", builtin.shape());
    }

    @Test
    void countsOnlyRegisteredRowsWithMetadata() throws IOException {
        var profile = read(profile("builders", """
            [{"id":"builders:marble_slab","form":"Slab"},
             {"id":"builders:missing","form":"Stairs"},
             {"id":"builders:ignored"}]
            """));
        List<BlockCatalogue.Seed> registered = List.of(seed("marble_slab"), seed("ignored"), seed("marble_stairs"));

        assertEquals(1, CatalogueProfiles.usableEntries(profile, registered));
        assertEquals(0, CatalogueProfiles.usableEntries(profile, registered.subList(1, registered.size())));
    }

    @Test
    void rejectsCrossModRowsDuplicateKeysAndUnsupportedTargets() {
        String valid = profile("builders", """
            [{"id":"builders:marble_slab","form":"Slab"}]
            """);
        List<String> invalid = List.of(
            valid.replace("builders:marble_slab", "someone_else:marble_slab"),
            valid.replace("builders:marble_slab", "marble_slab"),
            valid.replace("\"form\":\"Slab\"", "\"form\":\"Slab\",\"form\":\"Stairs\""),
            valid.replace("\"form\":\"Slab\"", "\"form\":null"),
            valid.replace("\"Slab\"", "\"\\u202eSlab\""),
            valid.replace("\"entries\":", "\"extra\":true,\"entries\":"),
            valid.replace("\"fabric\"", "\"forge\""),
            valid.replace("\"1.20.1\"", "\"1.21.1\""),
            valid.replace("\"schemaVersion\":1", "\"schemaVersion\":2"),
            valid.replace("\"schemaVersion\":1,", ""),
            valid.replace("builders", "erydon"),
            valid + "{}",
            profile("builders", """
                [{"id":"builders:marble_slab","form":"Slab"},
                 {"id":"builders:marble_slab","form":"Stairs"}]
                """)
        );
        for (String json : invalid) assertThrows(IOException.class, () -> read(json), json);
        assertThrows(IOException.class, () -> CatalogueProfile.read(new byte[CatalogueProfile.MAX_FILE_BYTES + 1]));
    }

    private static BlockCatalogue.Seed seed(String path) {
        return new BlockCatalogue.Seed(new Identifier("builders", path), CatalogueClassifier.UNKNOWN, path, List.of());
    }

    private static CatalogueProfile read(String json) throws IOException {
        return CatalogueProfile.read(json.getBytes(StandardCharsets.UTF_8));
    }

    private static String profile(String source, String entries) {
        return """
            {"schemaVersion":1,"modId":"%s","modVersion":"1.2.3","minecraftVersion":"1.20.1",
             "loader":"fabric","entries":%s}
            """.formatted(source, entries);
    }
}
