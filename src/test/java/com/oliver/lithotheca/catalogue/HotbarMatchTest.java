package com.oliver.lithotheca.catalogue;

import com.oliver.lithotheca.client.screen.LithothecaScreen;
import net.minecraft.util.Identifier;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HotbarMatchTest {
    @Test
    void theHotbarBlockFindsCataloguePartnersIndependentlyOfTheCrosshair() throws ReflectiveOperationException {
        var shaft = entry("daedalon:glacium_entasis_column");
        var capital = entry("daedalon:glacium_gothic_capital");
        var aged = entry("daedalon:glacium_aged_entasis_column");
        var crosshair = entry("botanikos:box_edging");
        var yew = entry("botanikos:yew_hedge");
        var topiary = entry("botanikos:topiary_ball_buxus");
        var picker = picker(List.of(topiary, aged, yew, capital, crosshair, shaft), crosshair);
        assertTrue(results(picker, "HOTBAR").isEmpty());

        reference(picker, shaft);
        assertEquals(List.of(shaft, capital), results(picker, "HOTBAR"));
        assertEquals(List.of(crosshair, topiary), results(picker, "MATCH"));
        setEnum(picker, "pivot", "TEXTURES");
        assertEquals(List.of(shaft, aged), results(picker, "HOTBAR"));
        field("query").set(picker, "aged");
        assertEquals(List.of(aged), results(picker, "HOTBAR"));
        assertTrue(results(picker, "MATCH").isEmpty());
        assertEquals("aged", field("query").get(picker));
    }

    @Test
    void anInferredHotbarReferenceScoresRelatedBlocksAcrossSources() throws ReflectiveOperationException {
        var stairs = entry("garden_build:dark_gray_limestone_cobble_stairs");
        var local = entry("garden_build:dark_gray_limestone_cobble_balustrade");
        var related = entry("other_build:dark_gray_limestone_cobble_balustrade");
        var wrong = entry("garden_build:light_blue_plaster_stairs");
        var picker = picker(List.of(related, wrong, local, stairs), wrong);
        reference(picker, stairs);
        assertEquals(List.of(stairs, local, related), results(picker, "HOTBAR"));
    }

    private static CatalogueEntry entry(String identifier) {
        var id = new Identifier(identifier);
        var facts = CatalogueClassifier.classify(id, CatalogueClassifier.UNKNOWN, List.of());
        return CatalogueClassifier.entry(id, facts, List.of(), id.getPath().replace('_', ' '));
    }

    private static LithothecaScreen picker(List<CatalogueEntry> catalogue, CatalogueEntry world)
            throws ReflectiveOperationException {
        var screen = new LithothecaScreen(null);
        field("catalogue").set(screen, catalogue);
        field("gridColumns").setInt(screen, 8);
        field("resultCell").setInt(screen, 20);
        field("target").set(screen, world);
        return screen;
    }

    private static void reference(LithothecaScreen screen, CatalogueEntry block) throws ReflectiveOperationException {
        field("hotbarReferenceId").set(screen, block.id());
        field("hotbarReference").set(screen, block);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static List<CatalogueEntry> results(LithothecaScreen screen, String name) throws ReflectiveOperationException {
        Class mode = field("mode").getType();
        var setMode = LithothecaScreen.class.getDeclaredMethod("setMode", mode);
        setMode.setAccessible(true);
        setMode.invoke(screen, Enum.valueOf(mode, name));
        var rebuild = LithothecaScreen.class.getDeclaredMethod("rebuildResults");
        rebuild.setAccessible(true);
        rebuild.invoke(screen);
        return (List<CatalogueEntry>) field("results").get(screen);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void setEnum(LithothecaScreen screen, String name, String value) throws ReflectiveOperationException {
        Field field = field(name);
        field.set(screen, Enum.valueOf((Class) field.getType(), value));
    }

    private static Field field(String name) throws NoSuchFieldException {
        Field field = LithothecaScreen.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
