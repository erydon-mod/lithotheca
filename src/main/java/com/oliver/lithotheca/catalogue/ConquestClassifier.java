package com.oliver.lithotheca.catalogue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Conquest's registry paths describe its palettes and shapes independently of vanilla tags. */
final class ConquestClassifier {
    private static final Set<String> WALL_FINISHES = Set.of("Plaster", "Stucco", "Wattle and Daub", "Clay / Mud", "Wallpaper", "Half-Timbering");
    private static final Set<String> METALS = Set.of("Metal", "Iron", "Copper", "Bronze", "Brass", "Steel", "Gold", "Silver", "Lead", "Tin");
    private static final Set<String> ROOF_MATERIALS = Set.of("Thatch", "Roof Tile");
    private static final Set<String> MASONRY = Set.of("Concrete", "Clay", "Terracotta", "Ceramic");
    private static final Set<String> TEXTILES = Set.of("Canvas", "Silk", "Linen", "Wool", "Leather", "Textile", "Wicker");

    private ConquestClassifier() {
    }

    static CatalogueClassifier.Facts classify(String path, String shapeHint, List<String> aliases) {
        ConquestForms.Form form = ConquestForms.parse(path, shapeHint);
        String material = ConquestMaterials.material(form.base(), path);
        String finish = ConquestMaterials.finish(form.base());
        String plantForm = switch (form.kind()) {
            case VEGETATION -> form.name();
            case BASIC, OTHER -> ConquestNature.plantForm(path);
            default -> "";
        };
        if (!plantForm.isEmpty()) return plantFacts(path, plantForm, finish, aliases);
        return new CatalogueClassifier.Facts(material, finish, form.name(), category(path, form, material), List.copyOf(aliases));
    }

    private static CatalogueClassifier.Facts plantFacts(String path, String form, String finish, List<String> aliases) {
        List<String> terms = new ArrayList<>(aliases);
        terms.add("flora vegetation");
        String synonyms = switch (form) {
            case "Flower" -> "flowers wildflowers";
            case "Fern" -> "ferns";
            case "Grass and Sedge" -> "grasses sedges";
            case "Reed and Rush" -> "reeds rushes wetlands";
            case "Aquatic Plant" -> "aquatic plants water plants";
            case "Shrub" -> "shrubs bushes";
            case "Herb" -> "herbs";
            case "Crop" -> "crops";
            case "Vine" -> "vines climber climbing";
            case "Fungus" -> "fungi mushrooms";
            case "Moss and Lichen" -> "mosses lichens";
            case "Leaves", "Ground Leaves", "Leaf Slab", "Branch", "Blossoms" -> "foliage";
            default -> "";
        };
        if (!synonyms.isEmpty()) terms.add(synonyms);
        return new CatalogueClassifier.Facts(ConquestPlantVariants.treeGroup(path, form),
                ConquestPlantVariants.condition(path, finish), form, CatalogueEntry.CONQUEST_PLANTS_CATEGORY,
                List.copyOf(terms));
    }

    private static String category(String path, ConquestForms.Form form, String material) {
        return switch (form.kind()) {
            case OPENING -> "Windows and Doors";
            case ROOF -> "Roofing";
            case VEGETATION -> CatalogueEntry.CONQUEST_PLANTS_CATEGORY;
            case FURNITURE -> "Furnishings";
            case MECHANICAL -> "Metalwork and Machinery";
            case BASIC, ARCHITECTURE, OTHER -> materialCategory(path, form, material);
        };
    }

    private static String materialCategory(String path, ConquestForms.Form form, String material) {
        if (ConquestNature.isTerrain(path, form.base())) return "Terrain";
        if (WALL_FINISHES.contains(material)) return "Wall Finishes";
        if (METALS.contains(material)) return "Metalwork and Machinery";
        if (ROOF_MATERIALS.contains(material) || path.contains("_shingles_") || path.endsWith("_shingles")
                || path.contains("_shingle_") || path.endsWith("_shingle")) return "Roofing";
        if (ConquestMaterials.isWood(material)) return "Timber";
        if (ConquestMaterials.isStone(material) || MASONRY.contains(material)) return "Stonework";
        if (TEXTILES.contains(material)) return "Furnishings";
        if (material.equals("Glass")) return "Windows and Doors";
        if (form.kind() == ConquestForms.Kind.ARCHITECTURE) return "Architectural Details";
        return "Other Blocks";
    }
}
