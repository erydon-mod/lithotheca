package com.oliver.lithotheca.catalogue;

import java.util.List;
import java.util.Locale;

/** Authored foliage conditions and named tree groups from Conquest Reforged Fabric 1.7.0. */
final class ConquestPlantVariants {
    // Specific names must precede the generic tree names contained within them.
    private static final List<String> TREE_NAMES = List.of(
            "caribbean_royal_palm", "horse_chestnut", "norway_spruce", "black_poplar",
            "downy_birch", "downy_willow", "weeping_willow", "goat_sallow", "goat_willow",
            "dwarf_birch", "dark_oak", "date_palm", "joshua_tree", "grape_vine",
            "orange_tree", "lemon_tree", "pear_tree", "plum_tree", "banana_tree",
            "acacia", "alder", "apple", "ash", "aspen", "azalea", "beech", "birch", "cherry",
            "cypress", "eucalyptus", "gorse", "holly", "jungle", "larch", "mallorn", "mangrove",
            "maple", "oak", "olive", "palm", "pine", "poplar", "rowan", "spruce", "willow", "wisteria");
    private static final List<String> TREE_FORMS = List.of(
            "tree", "leaf", "leaves", "needles", "blossoms", "branch", "branches", "underbranches",
            "twigs", "sapling", "log", "wood", "plank", "planks", "bark", "stump", "cones");

    private ConquestPlantVariants() {
    }

    /** The caller must first establish that the entry is flora. Colour alone is not a condition. */
    static String condition(String path, String fallback) {
        if (contains(path, "quarter_dead")) return "Quarter Dead";
        if (contains(path, "half_dead")) return "Half Dead";
        if (contains(path, "summer_dead")) return "Summer Dead";
        if (contains(path, "dead") && contains(path, "mossy")) return "Mossy Dead";
        if (contains(path, "dead")) return "Dead";
        if (contains(path, "diseased")) return "Diseased";
        // These leaf-shape IDs use the same authored autumnal textures as the named needle blocks.
        if (contains(path, "autumnal") || contains(path, "orange_larch_leaf")
                || contains(path, "yellow_larch_leaf")) return "Autumnal";
        if (contains(path, "frozen")) return "Frozen";
        if (contains(path, "dry") || contains(path, "dried")) return "Dry";
        if (contains(path, "blossoms")) return "Blossoming";
        if (contains(path, "lush")) return "Lush";
        if (contains(path, "fallen")) return "Fallen";
        if (contains(path, "old")) return "Old";
        if (contains(path, "young")) return "Young";
        if (contains(path, "bushy")) return "Bushy";
        return fallback;
    }

    static String treeGroup(String path, String material) {
        if (!hasTreeForm(path) && !path.equals("cypress") && !path.equals("autumnal_dwarf_birch")
                && !contains(path, "grape_vine")) {
            return material;
        }
        for (String tree : TREE_NAMES) {
            if (contains(path, tree)) return treeName(tree);
        }
        return material;
    }

    private static boolean hasTreeForm(String path) {
        for (String form : TREE_FORMS) {
            if (contains(path, form)) return true;
        }
        return false;
    }

    private static boolean contains(String path, String phrase) {
        return path.equals(phrase) || path.startsWith(phrase + "_") || path.endsWith("_" + phrase)
                || path.contains("_" + phrase + "_");
    }

    private static String treeName(String tree) {
        if (tree.equals("ash")) return "Ash Wood";
        // Fruit-tree IDs distinguish Orange Tree from the orange-coloured Pine palette.
        if (List.of("orange_tree", "lemon_tree", "pear_tree", "plum_tree", "banana_tree").contains(tree)) {
            tree = tree.substring(0, tree.length() - "_tree".length());
        }
        String[] words = tree.split("_");
        for (int index = 0; index < words.length; index++) {
            words[index] = words[index].substring(0, 1).toUpperCase(Locale.ROOT) + words[index].substring(1);
        }
        return String.join(" ", words);
    }
}
