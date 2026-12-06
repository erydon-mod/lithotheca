package com.oliver.lithotheca.catalogue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.Identifier;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Asset-based replay of the Fabric 1.20.1 family collection used to report the texture-matching issue. */
@EnabledIfEnvironmentVariable(named = "LITHOTHECA_TEST_MODS", matches = ".+")
class InstalledFamilyCatalogueTest {
    private static final Map<Identifier, CatalogueEntry> catalogue = new HashMap<>();
    private static final List<String> CAPITALS = List.of("byzantine_capital", "corinthian_capital", "gothic_capital",
            "greek_ionic_capital", "roman_composite_capital", "tuscan_capital");
    private static boolean installedEntasis;

    @BeforeAll
    static void loadInstalledCollection() throws IOException {
        Path mods = Path.of(System.getenv("LITHOTHECA_TEST_MODS"));
        for (String source : List.of("erydon", "daedalon", "themelios")) {
            try (var matches = Files.newDirectoryStream(mods, source + "-fabric-*.jar")) {
                List<Path> jars = new ArrayList<>();
                matches.forEach(jars::add);
                assertEquals(1, jars.size(), () -> "Expected one " + source + " fixture JAR in " + mods);
                try (FileSystem zip = FileSystems.newFileSystem(jars.get(0))) {
                    JsonObject metadata = json(zip.getPath("/fabric.mod.json"));
                    assertEquals(source, metadata.get("id").getAsString());
                    if (source.equals("daedalon")) {
                        installedEntasis = Files.exists(zip.getPath("/com/oliver/daedalon/block/EntasisColumnBlock.class"));
                    }
                    readCatalogue(zip, source);
                }
            }
        }
        FamilyDuplicates.mark(catalogue);
    }

    private static void readCatalogue(FileSystem zip, String source) throws IOException {
        Path assets = zip.getPath("/assets", source);
        Path itemModels = assets.resolve("models/item");
        JsonObject english = json(assets.resolve("lang/en_us.json"));
        Path vocabulary = source.equals("daedalon") ? assets.resolve("search_vocabulary.json")
                : zip.getPath("/data", source, "id_migration.tsv");
        CatalogueMetadata aliases = CatalogueMetadata.read(source, Optional.of(vocabulary));
        // PaneBlock supplies this type at runtime, even for Diaphanes IDs without a form suffix.
        Set<String> panes = new HashSet<>();
        Path paneTag = zip.getPath("/data", source, "tags/items/pane.json");
        if (Files.exists(paneTag)) {
            for (JsonElement pane : json(paneTag).getAsJsonArray("values")) panes.add(pane.getAsString());
        }
        try (var models = Files.walk(itemModels)) {
            for (Path model : models.filter(p -> p.toString().endsWith(".json")).toList()) {
                Path relative = itemModels.relativize(model);
                String filename = relative.toString();
                String path = filename.substring(0, filename.length() - ".json".length());
                Identifier id = new Identifier(source, path);
                boolean block = Files.isRegularFile(assets.resolve("blockstates").resolve(relative));
                if (!block && !CatalogueItems.isOlympianSelector(id)) continue;
                String hint = panes.contains(id.toString()) ? "Pane" : CatalogueClassifier.UNKNOWN;
                var facts = CatalogueClassifier.classify(id, hint, aliases.terms(id));
                JsonElement name = english.get((block ? "block." : "item.") + source + "." + path);
                assertNotNull(name, () -> "Missing English name for " + id);
                catalogue.put(id, CatalogueClassifier.entry(id, facts, List.of(), name.getAsString()));
            }
        }
    }

    private static JsonObject json(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    @Test
    void everyIndexedFamilyItemHasAFormAndTheFourCoversMatch() {
        assertEquals(Set.of("erydon", "themelios", "daedalon"),
                catalogue.values().stream().map(CatalogueEntry::source).collect(Collectors.toSet()));
        List<Identifier> unknown = catalogue.values().stream().filter(e -> e.shape().equals(CatalogueClassifier.UNKNOWN))
                .map(CatalogueEntry::id).sorted().toList();
        assertEquals(List.of(), unknown, "Unclassified item forms");
        List<CatalogueEntry> covers = textures("erydon:cover_white");
        assertEquals(4, covers.size());
        assertEquals(Set.of("White", "Black", "Bronze", "Silver"),
                covers.stream().map(CatalogueEntry::material).collect(Collectors.toSet()));
        assertTrue(covers.stream().allMatch(e -> e.shape().equals("Cover") && e.texture().equals("Matte / Gloss")));
    }

    @Test
    void hewnGlaciumIncludesSingleStoneThenWeavesThenOnlyHewnCubesInOtherStones() {
        String target = "erydon:glacium_hewn_block";
        List<CatalogueEntry> rows = textures(target);
        assertEquals(target, rows.get(0).id().toString());
        assertEquals(52, rows.size());
        assertTrue(rows.subList(0, 18).stream().allMatch(e -> e.material().equals("Glacium")));
        assertTrue(rows.subList(18, 26).stream().allMatch(e -> e.id().getPath().contains("glacium")
                && e.id().getPath().contains("_weave_")));
        Set<Identifier> otherHewn = catalogue.values().stream().filter(e -> e.source().equals("erydon"))
                .map(CatalogueEntry::id).filter(id -> id.getPath().endsWith("_hewn_block") && !id.toString().equals(target))
                .collect(Collectors.toSet());
        assertEquals(26, otherHewn.size());
        assertEquals(otherHewn, rows.subList(26, 52).stream().map(CatalogueEntry::id).collect(Collectors.toSet()));

        List<CatalogueEntry> arches = textures("erydon:glacium_hewn_arch_romanesque");
        List<CatalogueEntry> otherArches = arches.stream().filter(e -> !e.material().contains("Glacium")).toList();
        assertEquals(26, otherArches.size());
        assertTrue(otherArches.stream().allMatch(e -> e.id().getPath().endsWith("_hewn_arch_romanesque")));
    }

    private static List<CatalogueEntry> textures(String targetId) {
        CatalogueEntry reference = catalogue.get(new Identifier(targetId));
        assertNotNull(reference);
        FamilyTextureMatch match = FamilyTextureMatch.forEntry(reference);
        assertNotNull(match);
        List<CatalogueEntry> rows = new ArrayList<>();
        for (CatalogueEntry entry : catalogue.values()) {
            if (entry.source().equals("themelios") && !entry.duplicateGroup().isEmpty()) continue;
            if (entry.shape().equals(reference.shape()) && match.includes(entry)) rows.add(entry);
        }
        CatalogueOrder.sort(rows, reference, "", FamilyMatchOrder.scorer(reference, true));
        rows.sort(Comparator.comparingInt(match::materialTier));
        return rows;
    }

    @Test
    void matchingColumnsAndCapitalsShowsTheirRegisteredPartners() {
        var shafts = List.of("column_circular", "column_circular_double", "column_square", "column_gothic");
        for (String finish : List.of("glacium_", "portorium_aged_")) {
            var columnIds = new ArrayList<Identifier>();
            for (var form : shafts) columnIds.add(new Identifier("erydon", finish + form));
            var pilaster = new Identifier("erydon", finish + "column_circular_pilaster");
            if (catalogue.containsKey(pilaster)) columnIds.add(pilaster);
            if (installedEntasis) columnIds.add(new Identifier("daedalon", finish + "entasis_column"));
            var capitalIds = CAPITALS.stream().map(form -> new Identifier("daedalon", finish + form)).toList();
            for (Identifier column : columnIds) {
                var rows = shapes(column);
                assertEquals(column, rows.get(0));
                assertEquals(Set.copyOf(capitalIds), Set.copyOf(rows.subList(1, 7)), column.toString());
                if (column.getPath().endsWith("_gothic")) {
                    assertEquals(new Identifier("daedalon", finish + "gothic_capital"), rows.get(1));
                }
            }
            for (Identifier capital : capitalIds) {
                var rows = shapes(capital);
                assertEquals(capital, rows.get(0));
                assertEquals(Set.copyOf(columnIds), Set.copyOf(rows.subList(1, 1 + columnIds.size())), capital.toString());
                if (capital.getPath().endsWith("_gothic_capital")) {
                    assertEquals(new Identifier("erydon", finish + "column_gothic"), rows.get(1));
                }
            }
        }
    }

    @Test
    void everyInstalledEntasisFindsBothAgesAllStonesAndItsSixMatchingCapitals() {
        org.junit.jupiter.api.Assumptions.assumeTrue(installedEntasis, "Daedalon fixture predates entasis");
        var shafts = catalogue.values().stream().filter(e -> CollectionParts.isEntasis(e.id())).toList();
        assertEquals(54, shafts.size());
        assertEquals(27, shafts.stream().map(CatalogueEntry::material).distinct().count());
        for (CatalogueEntry shaft : shafts) {
            assertEquals("Column", shaft.shape(), shaft.id()::toString);
            assertTrue(shaft.searchText().contains("reeded"), shaft.id()::toString);
            String prefix = shaft.id().getPath().replace("entasis_column", "");
            var capitals = CAPITALS.stream().map(form -> new Identifier("daedalon", prefix + form)).toList();
            var shapeRows = shapes(shaft.id());
            assertEquals(shaft.id(), shapeRows.get(0));
            assertEquals(Set.copyOf(capitals), Set.copyOf(shapeRows.subList(1, 7)), shaft.id()::toString);
            for (var capital : capitals) {
                var reverse = shapes(capital);
                int rank = reverse.indexOf(shaft.id());
                assertTrue(rank >= 1 && rank <= 6, () -> capital + " -> " + shaft.id() + " at " + (rank + 1));
            }
            var textureRows = textures(shaft.id().toString());
            assertEquals(54, textureRows.size(), shaft.id()::toString);
            assertTrue(textureRows.stream().allMatch(e -> CollectionParts.isEntasis(e.id())));
            assertEquals(shaft, textureRows.get(0));
            assertEquals(shaft.material(), textureRows.get(1).material());
            assertNotEquals(shaft.texture(), textureRows.get(1).texture());
            assertTrue(textureRows.subList(2, 28).stream().allMatch(e -> e.texture().equals(shaft.texture())));
            assertTrue(textureRows.subList(28, 54).stream().noneMatch(e -> e.texture().equals(shaft.texture())));
        }
    }

    @Test
    void fountainSupportsAndCopingFinialsStayAheadOfUnrelatedDecorations() {
        var basin = new Identifier("daedalon:glacium_gothic_fountain_basin");
        var plinth = new Identifier("daedalon:glacium_kion_plinth");
        var plinths = List.of("astragalos_plinth", "bathron_plinth", "kion_plinth", "stephanos_plinth", "triphyllon_plinth");
        var basins = List.of("gothic_fountain_basin", "georgian_fountain_basin", "greek_fountain_basin");
        var basinRows = shapes(basin);
        var plinthRows = shapes(plinth);
        for (String part : plinths) {
            assertBefore(basinRows, "daedalon:glacium_" + part, "daedalon:glacium_gothic_capital");
            assertBefore(basinRows, "daedalon:glacium_" + part, "erydon:glacium_ektabron");
        }
        for (String part : basins) {
            assertBefore(plinthRows, "daedalon:glacium_" + part, "daedalon:glacium_louterion_basin");
        }
        var copingRows = shapes(new Identifier("erydon:glacium_coping_georgian_grand"));
        for (String finial : List.of("balanos", "kynara", "phlox", "sphaira", "strobilos")) {
            assertBefore(copingRows, "daedalon:glacium_" + finial + "_finial", "daedalon:glacium_georgian_corbel");
        }
    }

    private static void assertBefore(List<Identifier> ids, String closer, String farther) {
        int first = ids.indexOf(new Identifier(closer));
        int second = ids.indexOf(new Identifier(farther));
        assertTrue(first >= 0 && second > first, () -> closer + " at " + first + ", " + farther + " at " + second);
    }

    private static List<Identifier> shapes(Identifier target) {
        CatalogueEntry reference = catalogue.get(target);
        assertNotNull(reference, target.toString());
        var rows = new ArrayList<>(catalogue.values().stream()
                .filter(entry -> reference.material().equals(entry.material()) && reference.texture().equals(entry.texture()))
                .filter(entry -> !entry.source().equals("themelios") || entry.duplicateGroup().isEmpty())
                .toList());
        CatalogueOrder.sort(rows, reference, "", FamilyMatchOrder.scorer(reference, false));
        return rows.stream().map(CatalogueEntry::id).toList();
    }

    @Test
    void fountainSearchIncludesEveryUsableDaedalonPlinth() {
        var plinths = catalogue.values().stream().filter(e -> e.source().equals("daedalon") && e.shape().equals("Plinth")).toList();
        assertEquals(280, plinths.size());
        for (var plinth : plinths) {
            String path = plinth.id().getPath();
            boolean usable = !path.startsWith("bronze_") && !path.startsWith("silver_");
            for (var word : List.of("fountain", "fountains", "tiered fountain", "water feature")) {
                assertEquals(usable, plinth.searchText().contains(word), plinth.id()::toString);
            }
        }
        var glacium = plinths.stream().filter(e -> e.material().equals("Glacium") && e.searchText().contains("fountain")).toList();
        assertEquals(10, glacium.size());
        assertEquals(5, glacium.stream().filter(e -> e.texture().equals("Aged")).count());
        assertFalse(catalogue.get(new Identifier("erydon:glacium_ektabron")).searchText().contains("fountain"));
    }

    @Test
    void plinthSearchIncludesCompatibleFountainsAlongsideThePlinths() {
        List<CatalogueEntry> results = new ArrayList<>(catalogue.values().stream()
                .filter(e -> e.searchText().contains("glacium") && e.searchText().contains("plinth")).toList());
        Set<Identifier> expected = new HashSet<>();
        for (String shape : List.of("gothic", "georgian", "greek")) {
            expected.add(new Identifier("daedalon", "glacium_" + shape + "_fountain_basin"));
            expected.add(new Identifier("daedalon", "glacium_aged_" + shape + "_fountain_basin"));
        }
        Set<Identifier> matchingBasins = results.stream().filter(e -> e.shape().equals("Basin"))
                .map(CatalogueEntry::id).collect(Collectors.toSet());
        assertEquals(expected, matchingBasins);
        CatalogueOrder.sort(results, null, "glacium plinth", null);
        assertEquals("Plinth", results.get(0).shape());
        assertEquals(3, results.stream().filter(e -> expected.contains(e.id()) && e.texture().equals("Aged")).count());
    }

    @Test
    void medallionSearchListsAllSelectorsBeforeDecorativeMedallionMotifs() {
        for (String query : List.of("medallion", "swap")) {
            List<CatalogueEntry> entries = new ArrayList<>(catalogue.values().stream()
                    .filter(e -> e.source().equals("daedalon") && e.searchText().contains(query)).toList());
            CatalogueOrder.sort(entries, null, query, null);
            assertEquals(query.equals("medallion") ? 172 : 56, entries.size());
            assertTrue(entries.subList(0, 56).stream().allMatch(e -> e.shape().equals("Medallion")
                    && e.id().getPath().endsWith("_olympian_god_statue")));
            assertTrue(entries.subList(56, entries.size()).stream()
                    .allMatch(e -> e.shape().equals("Panel") || e.shape().equals("Frieze")));
        }
    }
}
