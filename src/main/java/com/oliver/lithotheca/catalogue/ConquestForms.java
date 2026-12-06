package com.oliver.lithotheca.catalogue;

import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Geometric endings verified against Conquest Reforged 1.7.0's block IDs. */
final class ConquestForms {
    enum Kind { BASIC, ARCHITECTURE, OPENING, ROOF, VEGETATION, FURNITURE, MECHANICAL, OTHER }

    record Form(String name, String base, Kind kind) {
    }

    private record Suffix(String ending, String name, Kind kind) {
    }

    private static final Pattern BRANCH = Pattern.compile(
            "(?:^|_)(?:(?:small|large|long)_)?branch(?:_tip)?(?:_[123])?(?:_(?:22|45|67|75|78|81))?"
                    + "(?:_(?:corner|connector|flat|horizontal|vertical))?$");
    private static final Pattern NUMBERED_BEAM = Pattern.compile("_(?:diagonal_)?beam(?:_side)?_[123]$");
    private static final Pattern NUMBERED_FRAME = Pattern.compile("_frame_[123]$");
    private static final Pattern FILLED_CONTAINER = Pattern.compile("^(?:full_)?(barrel|sack|wicker_basket|pot|bottle)_of_");

    // Sort once so a material name containing another form cannot beat its final geometric ending.
    private static final List<Suffix> SUFFIXES = List.of(
            new Suffix("two_meter_arch_half", "Arch", Kind.OPENING),
            new Suffix("small_arch_half", "Arch", Kind.OPENING),
            new Suffix("gothic_arch_half", "Arch", Kind.OPENING),
            new Suffix("round_arch_half", "Arch", Kind.OPENING),
            new Suffix("segmental_arch_half", "Arch", Kind.OPENING),
            new Suffix("two_meter_arch", "Arch", Kind.OPENING),
            new Suffix("small_arch", "Arch", Kind.OPENING),
            new Suffix("gothic_arch", "Arch", Kind.OPENING),
            new Suffix("round_arch", "Arch", Kind.OPENING),
            new Suffix("segmental_arch", "Arch", Kind.OPENING),
            new Suffix("arch_half", "Arch", Kind.OPENING),
            new Suffix("small_window_half", "Window", Kind.OPENING),
            new Suffix("small_window", "Window", Kind.OPENING),
            new Suffix("window_half", "Window", Kind.OPENING),
            new Suffix("door_frame_lintel", "Lintel", Kind.OPENING),
            new Suffix("door_frame_posts", "Door Frame", Kind.OPENING),
            new Suffix("door_frame", "Door Frame", Kind.OPENING),
            new Suffix("window_frame", "Window Frame", Kind.OPENING),
            new Suffix("vertical_corner_slab", "Vertical Corner Slab", Kind.BASIC),
            new Suffix("thin_vertical_corner", "Vertical Corner", Kind.BASIC),
            new Suffix("thin_vertical_quarter", "Vertical Quarter", Kind.BASIC),
            new Suffix("thin_vertical_slab", "Vertical Slab", Kind.BASIC),
            new Suffix("corner_slab", "Corner Slab", Kind.BASIC),
            new Suffix("quarter_slab", "Quarter Slab", Kind.BASIC),
            new Suffix("eighth_slab", "Eighth Slab", Kind.BASIC),
            new Suffix("vertical_slab", "Vertical Slab", Kind.BASIC),
            new Suffix("vertical_quarter", "Vertical Quarter", Kind.BASIC),
            new Suffix("vertical_corner", "Vertical Corner", Kind.BASIC),
            new Suffix("small_cornice_model_corner", "Cornice", Kind.ARCHITECTURE),
            new Suffix("small_cornice_model_quarter", "Cornice", Kind.ARCHITECTURE),
            new Suffix("small_cornice_model", "Cornice", Kind.ARCHITECTURE),
            new Suffix("cornice_model_corner", "Cornice", Kind.ARCHITECTURE),
            new Suffix("cornice_model_quarter", "Cornice", Kind.ARCHITECTURE),
            new Suffix("cornice_model", "Cornice", Kind.ARCHITECTURE),
            new Suffix("small_pillar", "Small Pillar", Kind.ARCHITECTURE),
            new Suffix("beam_board", "Board", Kind.ARCHITECTURE),
            new Suffix("boards_horizontal", "Board", Kind.ARCHITECTURE),
            new Suffix("boards_vertical", "Board", Kind.ARCHITECTURE),
            new Suffix("fence_gate", "Fence Gate", Kind.BASIC),
            new Suffix("fence_half", "Fence", Kind.BASIC),
            new Suffix("vertical_quarter_stump", "Stump", Kind.VEGETATION),
            new Suffix("ground_leaves", "Ground Leaves", Kind.VEGETATION),
            new Suffix("leaves_corner", "Leaves", Kind.VEGETATION),
            new Suffix("flower_pot", "Flower Pot", Kind.FURNITURE),
            new Suffix("mounted_pipe", "Pipe", Kind.MECHANICAL),
            new Suffix("3_way_flange", "Flange", Kind.MECHANICAL),
            new Suffix("4_way_flange", "Flange", Kind.MECHANICAL),
            new Suffix("5_way_flange", "Flange", Kind.MECHANICAL),
            new Suffix("6_way_flange", "Flange", Kind.MECHANICAL),
            new Suffix("cross_flange", "Flange", Kind.MECHANICAL),
            new Suffix("elbow_flange", "Flange", Kind.MECHANICAL),
            new Suffix("t_flange", "Flange", Kind.MECHANICAL),
            new Suffix("ball_valve", "Valve", Kind.MECHANICAL),
            new Suffix("gate_valve", "Valve", Kind.MECHANICAL),
            new Suffix("roof_tiles", "Roof Tiles", Kind.ROOF),
            new Suffix("roof_supports", "Roof Support", Kind.ROOF),
            new Suffix("trapdoor", "Trapdoor", Kind.OPENING),
            new Suffix("arrowslit", "Arrowslit", Kind.OPENING),
            new Suffix("window", "Window", Kind.OPENING),
            new Suffix("shutters", "Shutters", Kind.OPENING),
            new Suffix("lintel", "Lintel", Kind.OPENING),
            new Suffix("door", "Door", Kind.OPENING),
            new Suffix("pane", "Pane", Kind.OPENING),
            new Suffix("arch", "Arch", Kind.OPENING),
            new Suffix("balustrade", "Balustrade", Kind.ARCHITECTURE),
            new Suffix("cornice", "Cornice", Kind.ARCHITECTURE),
            new Suffix("frieze", "Frieze", Kind.ARCHITECTURE),
            new Suffix("capital", "Capital", Kind.ARCHITECTURE),
            new Suffix("column", "Column", Kind.ARCHITECTURE),
            new Suffix("pillar", "Pillar", Kind.ARCHITECTURE),
            new Suffix("plinth", "Plinth", Kind.ARCHITECTURE),
            new Suffix("railing", "Railing", Kind.ARCHITECTURE),
            new Suffix("frame", "Frame", Kind.ARCHITECTURE),
            new Suffix("beam", "Beam", Kind.ARCHITECTURE),
            new Suffix("boards", "Board", Kind.ARCHITECTURE),
            new Suffix("board", "Board", Kind.ARCHITECTURE),
            new Suffix("stairs", "Stairs", Kind.BASIC),
            new Suffix("slab", "Slab", Kind.BASIC),
            new Suffix("wall", "Wall", Kind.BASIC),
            new Suffix("fence", "Fence", Kind.BASIC),
            new Suffix("layer", "Layer", Kind.BASIC),
            new Suffix("cover", "Cover", Kind.BASIC),
            new Suffix("sphere", "Sphere", Kind.BASIC),
            new Suffix("stump", "Stump", Kind.VEGETATION),
            new Suffix("leaves", "Leaves", Kind.VEGETATION),
            new Suffix("needles", "Leaves", Kind.VEGETATION),
            new Suffix("sapling", "Sapling", Kind.VEGETATION),
            new Suffix("flower", "Flower", Kind.VEGETATION),
            new Suffix("log", "Log", Kind.VEGETATION),
            new Suffix("table", "Table", Kind.FURNITURE),
            new Suffix("chair", "Chair", Kind.FURNITURE),
            new Suffix("stool", "Stool", Kind.FURNITURE),
            new Suffix("bench", "Bench", Kind.FURNITURE),
            new Suffix("basket", "Basket", Kind.FURNITURE),
            new Suffix("barrel", "Barrel", Kind.FURNITURE),
            new Suffix("chest", "Chest", Kind.FURNITURE),
            new Suffix("rug", "Rug", Kind.FURNITURE),
            new Suffix("carpet", "Carpet", Kind.FURNITURE),
            new Suffix("shelf", "Shelf", Kind.FURNITURE),
            new Suffix("oven", "Oven", Kind.FURNITURE),
            new Suffix("pipe", "Pipe", Kind.MECHANICAL),
            new Suffix("flange", "Flange", Kind.MECHANICAL),
            new Suffix("valve", "Valve", Kind.MECHANICAL)
    ).stream().sorted(Comparator.comparingInt((Suffix suffix) -> suffix.ending().length()).reversed()).toList();

    private ConquestForms() {
    }

    static Form parse(String path, String shapeHint) {
        if (path.contains("_of_")) {
            Matcher container = FILLED_CONTAINER.matcher(path);
            if (container.find()) {
                String name = switch (container.group(1)) {
                    case "barrel" -> "Barrel";
                    case "sack" -> "Sack";
                    case "wicker_basket" -> "Basket";
                    case "pot" -> "Pot";
                    default -> "Bottle";
                };
                return new Form(path.endsWith("_slab") ? "Slab" : name, path, Kind.FURNITURE);
            }
        }
        // These end in numbers or "corner", so recognize them before generic geometric endings.
        if (path.contains("branch")) {
            Matcher branch = BRANCH.matcher(path);
            if (branch.find()) {
                String base = base(path, branch.start());
                if (base.startsWith("diagonal_")) base = base.substring("diagonal_".length());
                return new Form("Branch", base, Kind.VEGETATION);
            }
        }
        if (path.contains("_beam_")) {
            Matcher beam = NUMBERED_BEAM.matcher(path);
            if (beam.find()) return new Form("Beam", base(path, beam.start()), Kind.ARCHITECTURE);
        }
        if (path.contains("_frame_")) {
            Matcher frame = NUMBERED_FRAME.matcher(path);
            if (frame.find()) return new Form("Frame", base(path, frame.start()), Kind.ARCHITECTURE);
        }
        for (Suffix suffix : SUFFIXES) {
            int start = path.length() - suffix.ending().length();
            if (start > 0 && path.charAt(start - 1) == '_' && path.endsWith(suffix.ending())) {
                // Some cubes have "wall" in their texture name and a separate wall-shaped variant.
                if (suffix.ending().equals("wall") && "Block".equals(shapeHint)) return new Form("Block", path, Kind.BASIC);
                return new Form(suffix.name(), base(path, start - 1), suffix.kind());
            }
            if (start == 0 && path.equals(suffix.ending())) return new Form(suffix.name(), path, suffix.kind());
        }
        String fallback = shapeHint == null || shapeHint.isBlank() ? "Unclassified" : shapeHint;
        return new Form(fallback, path, Kind.OTHER);
    }

    private static String base(String path, int suffixStart) {
        return suffixStart == 0 ? path : path.substring(0, suffixStart);
    }
}
