package com.oliver.lithotheca.catalogue;

import java.util.Set;

/** Conservative nature hints audited against Conquest Reforged 1.7.0's authored registration groups. */
final class ConquestNature {
    private static final Set<String> LEAVES = Set.of("leaf", "leaves", "needles");
    private static final Set<String> FOLIAGE_BRANCHES = Set.of("branches", "underbranches", "twigs");
    private static final Set<String> FOLIAGE_TREES = Set.of("birch", "ash", "pine", "spruce", "larch", "poplar");

    // Explicitly named natural ground without a reliable geological material word.
    private static final Set<String> TERRAIN_ROOTS = Set.of(
        "ash", "grass", "grass_block", "clover_covered_grass", "taiga_grass", "mycelium", "vibrant_autumnal_forest_floor",
        "taiga_forest_floor", "fir_forest_floor", "mossy_fir_forest_floor", "overgrown_fir_forest_floor",
        "autumnal_forest_floor_with_roots", "mossy_forest_floor_with_roots", "muddy_autumnal_forest_floor",
        "autumnal_forest_floor", "lorien_forest_floor", "mossy_lorien_forest_floor", "heather_covered_moss",
        "brown_sphagnum_moss", "green_sphagnum_moss", "light_green_sphagnum_moss", "red_sphagnum_moss",
        "yellow_sphagnum_moss", "brown_sphagnum_moss_block", "green_sphagnum_moss_block",
        "light_green_sphagnum_moss_block", "red_sphagnum_moss_block", "yellow_sphagnum_moss_block", "brown_moss",
        "crimson_nylium", "warped_nylium", "small_stones", "grassy_small_stones", "overgrown_small_stones",
        "mossy_small_stones", "smooth_pebbles", "pahoehoe", "sulfur_pools", "raw_copper", "raw_gold", "raw_iron",
        "stalactite", "stalagmite", "brown_earth", "red_earth", "directional_farmland", "diagonally_plowed_farmland"
    );
    private static final Set<String> TERRAIN_MATERIALS = Set.of(
        "soil", "dirt", "mud", "silt", "sand", "gravel", "peat", "clay", "salt", "sulfur", "snow", "ice",
        "granite", "quartzite", "limestone", "sandstone", "schist", "serpentinite", "gneiss", "shale", "graywacke",
        "chalk", "andesite", "mudstone", "obsidian", "calcite", "peridotite", "tuff", "anorthosite", "blackstone",
        "basalt", "dacite", "rhyolite", "pumice", "slate", "marble", "dripstone", "prismarine", "netherrack", "coral"
    );
    private static final Set<String> WORKED_OR_STRUCTURAL = Set.of(
        "brick", "bricks", "cobble", "cobbles", "cobblestone", "masonry", "mortar", "ashlar", "carved", "chiseled",
        "polished", "cut", "plaster", "plastered", "concrete", "tile", "tiles", "tiled", "plank", "planks", "wood",
        "beam", "boards", "mosaic", "paving", "setts", "paved", "shingle", "shingles", "thatch", "tudor", "roof",
        "wall", "arch", "arrowslit", "balustrade", "capital", "column", "pillar", "cornice", "window", "door",
        "fence", "gate", "railing", "post", "sphere", "lintel", "frame", "panel", "grate", "ladder", "rail",
        "barrel", "basket", "crate", "sack", "bag", "pot", "planter", "vase", "jug", "bottle", "bowl", "plate",
        "anvil", "table", "chair", "bench", "bed", "statue", "sculpture", "carpet", "curtain", "stack",
        "ashlars", "architrave", "plinth", "frieze", "tracery", "design", "pattern", "runes", "inscribed",
        "inscriptions", "embossment", "border", "bordered", "painted", "gilded", "spolia", "stucco", "urn",
        "churn", "head", "dispenser", "dropper"
    );

    private ConquestNature() {
    }

    /** Botanical form hints; ground materials and constructed wooden objects are deliberately separate. */
    static String plantForm(String path) {
        String registered = registeredPlantForm(path);
        // Explicit species win: Wood Horsetail and Bottle Sedge are not timber or containers.
        if (!registered.isEmpty()) return registered;
        if (containsAny(path, WORKED_OR_STRUCTURAL)) return "";
        if (containsWord(path, "sapling")) return "Sapling";
        if (containsWord(path, "blossoms")) return "Blossoms";
        if (containsAny(path, LEAVES)) {
            if (path.endsWith("_branch") || path.endsWith("_long_branch")) return "Branch";
            if (path.endsWith("_slab")) return "Leaf Slab";
            return containsWord(path, "ground") ? "Ground Leaves" : "Leaves";
        }
        if (containsAny(path, FOLIAGE_BRANCHES) && containsAny(path, FOLIAGE_TREES)) return "Branch";
        return "";
    }

    // PlantsInit/CropsInit registration names, checked against the installed 1.7.0 assets.
    // Forms describe appearance, rather than reproducing its broad GRASSES_AND_SHRUBS creative group.
    private static String registeredPlantForm(String path) {
        return switch (path) {
            case "moorland_spotted_orchid", "buttercups", "yellow_wolfs_bane", "purple_wolfs_bane",
                    "red_clover_flowers", "harebell", "goldenrod", "marsh_ragwort", "wild_dagga", "niphredil",
                    "simbelmyne", "elanor", "pasque_flower", "lobelia_flowers", "meadow_saffron", "rock_rose",
                    "alpine_sow_thistle", "cow_parsley", "rosebay_willowherb", "white_clematis", "angelica",
                    "melancholy_thistle", "hanging_dandelions", "hanging_pasque_flowers", "small_scabious",
                    "sea_lavender", "mediterranean_wild_tulip", "black_knapweed", "orpine", "dandelion",
                    "blue_orchid", "allium", "azure_bluet", "poppy", "red_tulip", "orange_tulip", "white_tulip",
                    "pink_tulip", "oxeye_daisy", "cornflower", "lily_of_the_valley", "pink_petals", "wildflowers",
                    "sunflower", "tall_lilac", "peony", "wild_daisy", "white_yarrow", "yellow_yarrow", "lilac",
                    "ground_lilac" -> "Flower";
            case "thick_fern", "dead_bracken", "bracken", "autumnal_bracken", "dark_autumnal_bracken",
                    "harts_tongue_fern", "fern", "large_fern", "fern_1", "fern_2", "large_fern_1", "large_fern_2",
                    "large_fern_3" -> "Fern";
            case "purple_moor_grass", "cotton_grass", "common_meadow_grass", "timothy_grass", "lush_grass", "sedge",
                    "dead_grass", "deergrass", "green_meadow_fescue", "sweet_grass", "meadow_fescue",
                    "wavy_hair_grass", "sea_arrowgrass", "kentucky_bluegrass", "greater_fen_sedges", "greater_fen_sedge",
                    "small_fescue", "dense_headed_feathergrass", "sparse_headed_feathergrass", "woodland_sedge",
                    "bottle_sedge", "grass", "tall_grass", "tall_grass_utility", "sheeps_fescue" -> "Grass and Sedge";
            case "wood_horsetail", "cattail_reeds", "cattails", "dead_reeds", "thick_rushes", "rushes", "giant_wild_reeds",
                    "dry_reeds", "summer_dead_reeds", "papyrus", "greater_wood_rush" -> "Reed and Rush";
            case "seagrass", "tall_seagrass", "big_water_lilies", "white_water_lilies", "duckweed" -> "Aquatic Plant";
            case "broom_bush", "hawthorn_bush", "hawthorn_ground_bush", "beautyberry_bush", "raspberry_bush",
                    "blackberry_bush", "bilberry_bush", "autumnal_dwarf_birch", "cross_leaved_heath", "wormwood",
                    "heather", "dead_shrubs", "bog_blueberry_bush", "lingonberry_bush", "nightshade", "desert_shrub",
                    "alpine_bearberry", "tumbleweed", "wild_shrub", "dark_wild_shrub", "light_wild_shrub", "dead_bush",
                    "rose_bush" -> "Shrub";
            case "green_spurge", "wild_overgrown_nettles", "bog_asphodel", "common_cow_wheat", "red_common_cow_wheat",
                    "athelas", "thyme", "water_mint", "nettles", "dooryard_dock", "wild_parsley", "wild_basil",
                    "dogs_mercury", "lavender" -> "Herb";
            case "sweet_woodruff", "jungle_ground_cover", "birdsfoot_trefoil", "nether_sprouts" -> "Ground Cover";
            case "white_clematis_vine", "lianas", "thick_ivy", "thick_hanging_ivy", "moss_vines", "small_grape_vine",
                    "mistletoe_garland", "ground_mistletoe_garland" -> "Vine";
            case "morel_mushrooms", "brittlegill_mushrooms", "birch_polypore", "turkey_tail", "red_mushroom",
                    "brown_mushroom", "crimson_fungus", "warped_fungus", "blue_overgrown_fungus" -> "Fungus";
            case "reindeer_lichen", "wolf_lichen", "elegant_sunburst_lichen", "maritime_sunburst_lichen",
                    "dark_green_sphagnum_moss", "green_sphagnum_moss", "red_sphagnum_moss", "yellow_sphagnum_moss",
                    "hanging_moss", "moss_on_the_ground" -> "Moss and Lichen";
            case "hemp", "tobacco", "flax", "barley", "heirloom_wheat_crops", "wild_wheat", "rice", "corn", "peas",
                    "common_beans", "bean_pole", "cabbage", "turnips", "wheat", "potatoes", "carrots", "beetroots" -> "Crop";
            case "young_tree", "young_frozen_tree", "cypress", "dark_gray_young_tree", "dark_gray_young_tree_corner",
                    "gray_brown_young_tree", "gray_brown_young_tree_corner", "gray_young_tree", "gray_young_tree_corner",
                    "orange_young_tree", "orange_young_tree_corner" -> "Tree";
            case "small_cacti", "cactus", "prickly_pear_cacti" -> "Succulent";
            // Plain bamboo names are authored family roots; only dark/golden variants are plain registered plants.
            case "dried_bamboo", "bamboo", "dark_bamboo", "golden_bamboo" -> "Bamboo";
            case "pine_cones", "spruce_cones", "fodder", "dried_fodder", "cut_wheat_shafts", "fodder_layer",
                    "dried_fodder_layer" -> "Plant Remains";
            case "hanging_roots", "crimson_roots", "warped_roots" -> "Roots";
            case "dead_deciduous_branches", "dead_deciduous_ground_branches" -> "Branch";
            case "palm_tree_trunk" -> "Trunk";
            default -> "";
        };
    }

    static boolean isPlant(String path) {
        return !plantForm(path).isEmpty();
    }

    static boolean isTerrain(String path, String base) {
        if (isPlant(path) || containsAny(path, WORKED_OR_STRUCTURAL)) return false;
        return TERRAIN_ROOTS.contains(base) || TERRAIN_MATERIALS.contains(base) || containsAny(base, TERRAIN_MATERIALS);
    }

    private static boolean containsAny(String path, Set<String> words) {
        for (String word : path.split("_")) {
            if (words.contains(word)) return true;
        }
        return false;
    }

    private static boolean containsWord(String path, String word) {
        return path.equals(word) || path.startsWith(word + "_") || path.endsWith("_" + word)
                || path.contains("_" + word + "_");
    }
}
