package com.oliver.lithotheca.catalogue;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Material and finish vocabulary checked against Conquest Reforged Fabric 1.7.0 IDs. */
final class ConquestMaterials {
    private static final List<String> STONES = List.of(
            "end_stone", "anorthosite", "andesite", "basalt", "blackstone", "calcite", "chalk",
            "dacite", "deepslate", "dripstone", "gneiss", "granite", "graywacke",
            "limestone", "marble", "mudstone", "obsidian", "pahoehoe", "pumice", "quartzite",
            "rhyolite", "sandstone", "schist", "serpentinite", "shale", "slate", "travertine", "tuff");
    private static final List<String> WOODS = List.of(
            "dark_oak", "goat_sallow", "horse_chestnut", "norway_spruce", "acacia", "alder",
            "apple", "aspen", "beech", "birch", "cherry", "jungle", "larch", "mallorn",
            "mangrove", "oak", "olive", "palm", "pine", "rowan", "spruce", "willow");
    private static final List<String> METALS = List.of("copper", "bronze", "iron", "steel", "gold", "silver");
    private static final List<String> TEXTILES = List.of("canvas", "silk", "linen", "wool", "leather");
    private static final Set<String> WOOD_MATERIALS = WOODS.stream().map(ConquestMaterials::title)
            .collect(Collectors.toUnmodifiableSet());
    private static final Set<String> STONE_MATERIALS = STONES.stream().map(ConquestMaterials::title)
            .collect(Collectors.toUnmodifiableSet());
    private static final Set<String> GENERIC_STONES = Set.of(
            "Stone", "Cobblestone", "Masonry", "Brick", "Flagstone", "Calcite / Limestone", "Marble / Sandstone");

    private ConquestMaterials() {
    }

    static String material(String base, String path) {
        String words = "_" + path + "_";
        if (has(words, "calcite_and_limestone")) return "Calcite / Limestone";
        if (has(words, "marble_and_sandstone")) return "Marble / Sandstone";

        // Plant names also contain tree species. They are not wood surfaces.
        if (hasAny(words, "leaves", "leaf", "needles")) return "Leaves";
        if (hasAny(words, "sapling", "reeds")) return "Plants";
        if (has(words, "forest_floor")) return "Soil";
        if (has(words, "rich_soil")) return "Soil";
        if (has(words, "soil")) return "Soil";
        if (has(words, "peat")) return "Peat";
        if (has(words, "silt")) return "Silt";
        if (has(words, "clay_mud")) return "Clay / Mud";
        if (has(words, "mud")) return "Mud";
        if (has(words, "dirt")) return "Soil";
        if (has(words, "grass")) return "Grass";
        if (has(words, "gravel")) return "Gravel";
        if (has(words, "sand")) return "Sand";

        String textile = first(words, TEXTILES);
        if (!textile.equals(CatalogueClassifier.UNKNOWN)) return textile;
        if (hasAny(words, "carpet", "cloth", "fabric", "rug")) return "Textile";
        if (has(words, "rope")) return "Rope";
        if (has(words, "wicker")) return "Wicker";
        if (has(words, "thatch")) return "Thatch";
        if (hasAny(words, "tegulae", "imbrices")) return "Roof Tile";
        if (has(words, "coral")) return "Coral";
        if (has(words, "shipping_container")) return "Metal";

        String stone = first(words, STONES);
        if (!stone.equals(CatalogueClassifier.UNKNOWN)) return stone;
        if (hasAny(words, "plaster", "plastered")) return "Plaster";
        if (has(words, "stucco")) return "Stucco";
        if (has(words, "wallpaper")) return "Wallpaper";
        if (hasAny(words, "wattle", "daub")) return "Wattle and Daub";
        if (has(words, "tudor")) return "Half-Timbering";
        if (has(words, "limestones")) return "Limestone";
        if (has(words, "concrete")) return "Concrete";
        if (has(words, "terracotta")) return "Terracotta";
        if (has(words, "clay")) return "Clay";
        if (has(words, "ceramic")) return "Ceramic";
        if (has(words, "glass")) return "Glass";

        // Ash is both a tree and a granular ground material in the installed catalogue.
        if (has(words, "ash") && hasAny(words, "wood", "plank", "planks", "log", "branch", "branches")) {
            return "Ash Wood";
        }
        if (base.equals("ash")) return "Ash";
        String wood = first(words, WOODS);
        if (!wood.equals(CatalogueClassifier.UNKNOWN)) return wood;
        if (has(words, "bamboo")) return "Bamboo";
        if (hasAny(words, "wood", "wooden", "plank", "planks", "log", "logs", "bark")) return "Wood";

        String metal = first(words, METALS);
        if (!metal.equals(CatalogueClassifier.UNKNOWN)) return metal;
        if (has(words, "metal")) return "Metal";
        if (hasAny(words, "cobble", "cobblestone")) return "Cobblestone";
        if (has(words, "masonry")) return "Masonry";
        if (hasAny(words, "brick", "bricks")) return "Brick";
        if (hasAny(words, "flagstone", "flagstones")) return "Flagstone";
        if (has(words, "stone")) return "Stone";
        if (has(words, "ice")) return "Ice";
        if (has(words, "snow")) return "Snow";
        if (hasAny(words, "lichen", "moss")) return "Plants";
        if (has(words, "debris")) return "Debris";
        return CatalogueClassifier.UNKNOWN;
    }

    static String finish(String base) {
        String words = "_" + base + "_";
        if (has(words, "weathered") && has(words, "painted")) return "Weathered Painted";
        if (has(words, "rusted") && has(words, "painted")) return "Rusted Painted";
        if (has(words, "cracked") && has(words, "rusted")) return "Cracked Rusted";
        if (has(words, "gilded") && has(words, "carved")) return "Gilded Carved";
        if (hasAny(words, "mossy", "moss_covered")) return "Mossy";
        if (has(words, "lichen")) return "Lichen Covered";
        if (has(words, "overgrown")) return "Overgrown";
        if (has(words, "weathered")) return "Weathered";
        if (has(words, "faded")) return "Faded";
        if (has(words, "eroded")) return "Eroded";
        if (has(words, "worn")) return "Worn";
        if (has(words, "rusted")) return "Rusted";
        if (has(words, "cracked")) return "Cracked";
        if (has(words, "dirty")) return "Dirty";
        if (has(words, "burnt")) return "Burnt";
        if (has(words, "damaged")) return "Damaged";
        if (has(words, "tarred")) return "Tarred";
        if (has(words, "aged")) return "Aged";
        if (has(words, "painted")) return "Painted";
        if (has(words, "whitewashed")) return "Whitewashed";
        if (has(words, "gilded")) return "Gilded";
        if (has(words, "carved")) return "Carved";
        if (hasAny(words, "chiseled", "chiselled")) return "Chiseled";
        if (has(words, "polished")) return "Polished";
        if (has(words, "smooth")) return "Smooth";
        if (has(words, "rough")) return "Rough";
        if (has(words, "porous")) return "Porous";
        if (has(words, "wet")) return "Wet";
        if (has(words, "dry")) return "Dry";
        if (has(words, "frozen")) return "Frozen";
        if (hasAny(words, "ashlar", "ashlars")) return "Ashlar";
        if (has(words, "checkered")) return "Checkered";
        if (hasAny(words, "mosaic", "tesserae")) return "Mosaic";
        if (hasAny(words, "flagstone", "flagstones")) return "Flagstone";
        if (has(words, "beaver_tail")) return "Beaver Tail Tiles";
        if (hasAny(words, "shingle", "shingles")) return "Shingles";
        if (hasAny(words, "tile", "tiles")) return "Tiles";
        if (hasAny(words, "cobble", "cobblestone")) return "Cobble";
        if (has(words, "masonry")) return "Masonry";
        if (hasAny(words, "brick", "bricks")) return "Brick";
        if (hasAny(words, "plank", "planks")) return "Planks";
        if (has(words, "stained")) return "Stained";
        if (has(words, "stripped")) return "Stripped";
        return CatalogueClassifier.UNKNOWN;
    }

    static boolean isWood(String material) {
        return material.equals("Wood") || material.equals("Ash Wood") || material.equals("Bamboo")
                || WOOD_MATERIALS.contains(material);
    }

    static boolean isStone(String material) {
        return GENERIC_STONES.contains(material) || STONE_MATERIALS.contains(material);
    }

    private static String first(String words, List<String> candidates) {
        for (String candidate : candidates) {
            if (has(words, candidate)) return title(candidate);
        }
        return CatalogueClassifier.UNKNOWN;
    }

    private static boolean hasAny(String words, String... candidates) {
        for (String candidate : candidates) {
            if (has(words, candidate)) return true;
        }
        return false;
    }

    private static boolean has(String words, String phrase) {
        return words.contains("_" + phrase + "_");
    }

    private static String title(String words) {
        String[] tokens = words.split("_");
        for (int index = 0; index < tokens.length; index++) {
            tokens[index] = tokens[index].substring(0, 1).toUpperCase(Locale.ROOT) + tokens[index].substring(1);
        }
        return String.join(" ", tokens);
    }
}
