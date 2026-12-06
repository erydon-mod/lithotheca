package com.oliver.lithotheca.client.screen;

import com.oliver.lithotheca.catalogue.BlockColour;
import com.oliver.lithotheca.catalogue.BlockColours;
import com.oliver.lithotheca.catalogue.CatalogueEntry;
import net.minecraft.util.Identifier;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ColourFilterTest {
    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void aColourWorksAcrossSourcesAndRespectsTheCurrentSearchAndPlantGroup() throws Exception {
        var flowers = entry("conquest", "colour_test_wisteria_blossoms", "Wisteria");
        var leaves = entry("conquest", "colour_test_wisteria_leaves", "Wisteria");
        var fern = entry("conquest", "colour_test_fern", "Fern");
        var lavender = entry("garden", "colour_test_lavender", "Herb");
        var catalogue = List.of(flowers, leaves, fern, lavender);
        Map<Identifier, Integer> masks = (Map) field(BlockColours.class, "masks").get(null);
        var picker = new LithothecaScreen(null);
        field(LithothecaScreen.class, "catalogue").set(picker, catalogue);
        Class<? extends Enum> facet = (Class) Class.forName(LithothecaScreen.class.getName() + "$Facet");
        var colour = Enum.valueOf(facet, "COLOUR");
        var values = LithothecaScreen.class.getDeclaredMethod("facetValues", facet);
        var matches = LithothecaScreen.class.getDeclaredMethod("matchesFilters", CatalogueEntry.class);
        var changeSource = LithothecaScreen.class.getDeclaredMethod("changeSource", String.class);
        values.setAccessible(true);
        matches.setAccessible(true);
        changeSource.setAccessible(true);
        Map<Enum, String> filters = (Map) field(LithothecaScreen.class, "filters").get(picker);
        try {
            masks.put(flowers.id(), BlockColour.GREEN.bit() | BlockColour.PINK.bit() | BlockColour.PURPLE.bit());
            masks.put(leaves.id(), BlockColour.GREEN.bit());
            masks.put(fern.id(), BlockColour.GREEN.bit() | BlockColour.BROWN.bit());
            masks.put(lavender.id(), BlockColour.PURPLE.bit());
            filters.put(colour, "purple");
            assertEquals(true, matches.invoke(picker, flowers));
            assertEquals(true, matches.invoke(picker, lavender));
            assertEquals(false, matches.invoke(picker, leaves));
            field(LithothecaScreen.class, "query").set(picker, "wisteria");
            changeSource.invoke(picker, "conquest");
            assertEquals("purple", filters.get(colour));
            filters.put(Enum.valueOf(facet, "MATERIAL"), "Wisteria");
            assertEquals(Set.of("", "green", "pink", "purple"), Set.copyOf((List<String>) values.invoke(picker, colour)));
            filters.put(colour, "pink");
            assertEquals(true, matches.invoke(picker, flowers));
            assertEquals(false, matches.invoke(picker, fern));
            assertEquals(false, matches.invoke(picker, lavender));
        } finally {
            catalogue.forEach(entry -> masks.remove(entry.id()));
        }
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        var field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static CatalogueEntry entry(String source, String path, String group) {
        return new CatalogueEntry(new Identifier(source, path), source, group, "Unclassified", "Plant",
                CatalogueEntry.CONQUEST_PLANTS_CATEGORY, path, "", null, path, "", false);
    }
}
