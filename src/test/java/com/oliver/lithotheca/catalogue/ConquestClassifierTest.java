package com.oliver.lithotheca.catalogue;

import net.minecraft.util.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConquestClassifierTest {
    @Test
    void classifiesCompoundFormsByTheirEnding() {
        assertEquals("Vertical Slab", classify("blue_column_vertical_slab").shape());
        assertEquals("Vertical Quarter", classify("black_wall_and_magenta_cornice_vertical_quarter").shape());
        assertEquals("Arch", classify("black_concrete_two_meter_arch_half").shape());
        assertEquals("Frieze", classify("gray_gothic_arch_frieze").shape());
        assertEquals("Branch", classify("diagonal_acacia_branch_45_corner").shape());
        assertEquals("Block", CatalogueClassifier.classify(new Identifier("conquest:black_baroque_wall"),
                "Block", List.of()).shape());
    }

    @Test
    void respectsIdMaterialsAndFinishesOverGenericTags() {
        Identifier id = new Identifier("conquest:dark_limestone_ashlar_slab");
        CatalogueEntry entry = CatalogueClassifier.entry(id, classify(id.getPath()),
                List.of("c:wood", "minecraft:stairs", "style:gothic"), "Dark Limestone Ashlar Slab");
        assertEquals("Limestone", entry.material());
        assertEquals("Ashlar", entry.texture());
        assertEquals("Slab", entry.shape());
        assertEquals("Stonework", entry.style());

        var plaster = classify("worn_brown_plaster_slab");
        assertEquals("Plaster", plaster.material());
        assertEquals("Worn", plaster.texture());
        assertEquals("Wall Finishes", plaster.style());

        var plating = classify("rusted_black_painted_metal_plating_slab");
        assertEquals("Metal", plating.material());
        assertEquals("Rusted Painted", plating.texture());
        assertEquals("Metalwork and Machinery", plating.style());
    }

    @Test
    void distinguishesTerrainVegetationAndDecorativeObjects() {
        assertEquals("Trees and Plants", classify("rock_rose").style());
        assertEquals("Furnishings", classify("barrel_of_dirt").style());
        assertEquals("Terrain", classify("blue_soil").style());
        assertEquals("Soil", classify("copper_rich_soil_slab").material());
        assertEquals("Stonework", classify("red_sandstone_brick_stairs").style());
        assertEquals("Timber", classify("goat_sallow_wood_plank_slab").style());
    }

    @Test
    void groupsNamedPlantsByWhatBuildersSee() {
        assertEquals("Flower", classify("niphredil").shape());
        assertEquals("Fern", classify("harts_tongue_fern").shape());
        assertEquals("Reed and Rush", classify("dry_reeds").shape());
        assertEquals("Dry", classify("dry_reeds").texture());
        assertEquals("Aquatic Plant", classify("white_water_lilies").shape());
        assertEquals("Crop", classify("heirloom_wheat_crops").shape());
    }

    @Test
    void retainsTreeSpeciesAcrossFormsAndKeepsPlantLookalikesOut() {
        var autumnOak = classify("autumnal_oak_leaves");
        assertEquals("Oak", autumnOak.material());
        assertEquals("Autumnal", autumnOak.texture());
        assertEquals("Leaves", autumnOak.shape());
        assertEquals("Oak", classify("oak_log_branch").material());
        assertEquals("Branch", classify("thin_diagonal_acacia_branch_75_corner").shape());
        assertEquals("Leaf Slab", classify("orange_larch_leaf_slab").shape());
        assertEquals("Larch", classify("orange_larch_leaf_slab").material());
        assertEquals("Furnishings", classify("full_barrel_of_cabbage").style());
        assertEquals("Windows and Doors", classify("tree_decorated_window").style());
        assertEquals("Terrain", classify("moss_covered_limestone").style());
    }

    private static CatalogueClassifier.Facts classify(String path) {
        return CatalogueClassifier.classify(new Identifier("conquest", path), CatalogueClassifier.UNKNOWN, List.of());
    }
}
