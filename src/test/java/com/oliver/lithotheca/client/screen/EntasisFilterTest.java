package com.oliver.lithotheca.client.screen;

import com.oliver.lithotheca.catalogue.CatalogueEntry;
import net.minecraft.util.Identifier;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class EntasisFilterTest {
    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void changingStoneKeepsEntasisAndChoosingColumnExplicitlyOffersOtherShafts() throws Exception {
        var glacium = column("daedalon:glacium_entasis_column", "Glacium", "Standard");
        var aganite = column("daedalon:aganite_entasis_column", "Aganite", "Standard");
        var aged = column("daedalon:aganite_aged_entasis_column", "Aganite", "Aged");
        var square = column("erydon:aganite_column_square", "Aganite", "Standard");
        var picker = new LithothecaScreen(null);
        field("catalogue").set(picker, List.of(glacium, aganite, aged, square));
        field("gridColumns").setInt(picker, 8);
        field("resultCell").setInt(picker, 24);
        field("target").set(picker, glacium);
        field("pivot").set(picker, Enum.valueOf((Class) field("pivot").getType(), "TEXTURES"));
        Class mode = field("mode").getType();
        method("setMode", mode).invoke(picker, Enum.valueOf(mode, "MATCH"));

        Map filters = (Map) field("filters").get(picker);
        Class facet = Class.forName(LithothecaScreen.class.getName() + "$Facet");
        var shape = Enum.valueOf(facet, "SHAPE");
        var material = Enum.valueOf(facet, "MATERIAL");
        var texture = Enum.valueOf(facet, "TEXTURE");
        Method options = method("facetValues", facet);
        assertEquals("Entasis Column", filters.get(shape));
        assertTrue(((List<?>) options.invoke(picker, material)).contains("Aganite"));
        filters.put(material, "Aganite");
        assertEquals(Set.of(aganite, aged), results(picker));
        assertTrue(((List<?>) options.invoke(picker, texture)).contains("Aged"));
        filters.put(texture, "Aged");
        assertEquals(Set.of(aged), results(picker));
        filters.remove(texture);
        assertTrue(((List<?>) options.invoke(picker, shape)).containsAll(List.of("Entasis Column", "Column")));
        filters.put(shape, "Column");
        assertEquals(Set.of(aganite, aged, square), results(picker));
    }

    @SuppressWarnings("unchecked")
    private static Set<CatalogueEntry> results(LithothecaScreen picker) throws ReflectiveOperationException {
        method("rebuildResults").invoke(picker);
        return Set.copyOf((List<CatalogueEntry>) field("results").get(picker));
    }

    private static Method method(String name, Class<?>... parameters) throws NoSuchMethodException {
        var method = LithothecaScreen.class.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return method;
    }

    private static Field field(String name) throws NoSuchFieldException {
        var field = LithothecaScreen.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static CatalogueEntry column(String id, String stone, String finish) {
        var key = new Identifier(id);
        return new CatalogueEntry(key, key.getNamespace(), stone, finish, "Column", "Core", id,
                "", null, key.getPath(), "", false);
    }
}
