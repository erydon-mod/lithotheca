package com.oliver.lithotheca.catalogue;

import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;

import java.util.function.Function;
import java.util.function.ToIntFunction;

/** Registry-backed partners for Shapes. Never offers a synthetic item for a blockstate. */
public final class CollectionParts {
    static final int RELATED_FORM = 1;
    static final int ASSEMBLY = 2;
    private static final int PREFERRED = 3;

    private CollectionParts() {
    }

    public record PlacedPart(String preferredSuffix, boolean largeCapital) {
        public static final PlacedPart NONE = new PlacedPart("", false);
    }

    static ToIntFunction<CatalogueEntry> scorer(CatalogueEntry target, PlacedPart placed) {
        Part reference = part(target);
        String counterpart = counterpartPath(target);
        if (reference == Part.OTHER && counterpart.isEmpty()) return entry -> 0;
        return entry -> {
            if (entry.profiled() || !target.material().equals(entry.material())
                    || !target.texture().equals(entry.texture())) return 0;
            if (target.source().equals(entry.source()) && entry.id().getPath().equals(counterpart)) return PREFERRED;
            Part candidate = part(entry);
            if (reference == Part.COPING && candidate == Part.COPING) return PREFERRED;
            if (reference.isSculpture() && candidate.isPlinth() || candidate.isSculpture() && reference.isPlinth()) {
                return RELATED_FORM; // Daedalon describes its plinths as statue and monument bases.
            }
            if (reference == Part.CYLINDER && circularColumn(entry) || candidate == Part.CYLINDER && circularColumn(target)) {
                return RELATED_FORM; // A related round form, below another shaft or a fitted capital.
            }
            if (!reference.pairsWith(candidate)) return 0;
            if (placed.largeCapital() && reference == Part.CAPITAL && isEntasis(entry.id())) return 0;
            return !placed.preferredSuffix().isEmpty() && entry.id().getPath().endsWith(placed.preferredSuffix())
                    ? PREFERRED : ASSEMBLY;
        };
    }

    private enum Part {
        COLUMN, CYLINDER, CAPITAL, COPING, FINIAL, FOUNTAIN_BASIN, FOUNTAIN_PLINTH, DECORATIVE_PLINTH,
        STATUE, MONUMENT, OTHER;

        boolean isPlinth() {
            return this == FOUNTAIN_PLINTH || this == DECORATIVE_PLINTH;
        }

        boolean isSculpture() {
            return this == STATUE || this == MONUMENT;
        }

        boolean pairsWith(Part candidate) {
            return switch (this) {
                case COLUMN -> candidate == CAPITAL;
                case CAPITAL -> candidate == COLUMN;
                case COPING -> candidate == FINIAL;
                case FINIAL -> candidate == COPING;
                case FOUNTAIN_BASIN -> candidate == FOUNTAIN_PLINTH;
                case FOUNTAIN_PLINTH -> candidate == FOUNTAIN_BASIN;
                default -> false;
            };
        }
    }

    private static Part part(CatalogueEntry entry) {
        if (entry.profiled()) return Part.OTHER;
        String path = entry.id().getPath();
        if (entry.source().equals("erydon")) {
            if (entry.shape().equals("Column")) return Part.COLUMN;
            if (path.endsWith("_coping_georgian") || path.endsWith("_coping_georgian_grand")) return Part.COPING;
        }
        if (entry.source().equals("themelios") && (entry.shape().equals("Small Cylinder") || entry.shape().equals("Large Cylinder"))) {
            return Part.CYLINDER;
        }
        if (!entry.source().equals("daedalon")) return Part.OTHER;
        return switch (entry.shape()) {
            case "Column" -> isEntasis(entry.id()) ? Part.COLUMN : Part.OTHER;
            case "Capital" -> Part.CAPITAL;
            case "Finial" -> Part.FINIAL;
            case "Basin" -> isFountainBasin(entry.id(), entry.shape()) ? Part.FOUNTAIN_BASIN : Part.OTHER;
            case "Plinth" -> isFountainPlinth(entry.id(), entry.shape(), entry.material()) ? Part.FOUNTAIN_PLINTH : Part.DECORATIVE_PLINTH;
            case "Statue" -> Part.STATUE;
            case "Monument" -> Part.MONUMENT;
            default -> Part.OTHER;
        };
    }

    public static boolean isEntasis(Identifier id) {
        return id.getNamespace().equals("daedalon") && id.getPath().endsWith("_entasis_column");
    }

    static boolean isFountainBasin(Identifier id, String shape) {
        return id.getNamespace().equals("daedalon") && shape.equals("Basin") && id.getPath().endsWith("_fountain_basin");
    }

    static boolean isFountainPlinth(Identifier id, String shape, String material) {
        return id.getNamespace().equals("daedalon") && shape.equals("Plinth") && CatalogueClassifier.isFamilyStone(material);
    }

    private static boolean circularColumn(CatalogueEntry entry) {
        String path = entry.id().getPath();
        return entry.source().equals("erydon") && (path.endsWith("_column_circular") || path.endsWith("_column_circular_double"));
    }

    private static String counterpartPath(CatalogueEntry entry) {
        String path = entry.id().getPath();
        if (entry.profiled()) return "";
        if (entry.source().equals("daedalon")) {
            if (entry.shape().equals("Statue") && path.endsWith("_statue")) return replaceEnding(path, "_statue", "_bust");
            if (entry.shape().equals("Bust") && path.endsWith("_bust")) return replaceEnding(path, "_bust", "_statue");
        }
        if (entry.source().equals("erydon")) {
            if (entry.shape().equals("Slope") && path.endsWith("_upper")) return replaceEnding(path, "_upper", "_lower");
            if (entry.shape().equals("Slope") && path.endsWith("_lower")) return replaceEnding(path, "_lower", "_upper");
            if (entry.shape().equals("Stairs") && path.endsWith("_top")) return replaceEnding(path, "_top", "_bottom");
            if (entry.shape().equals("Stairs") && path.endsWith("_bottom")) return replaceEnding(path, "_bottom", "_top");
        }
        return "";
    }

    private static String replaceEnding(String path, String ending, String replacement) {
        return path.substring(0, path.length() - ending.length()) + replacement;
    }

    /** The seven large-capital helper cells pick the anchor's item, but only the anchor stores its size. */
    public static PlacedPart placedPart(Identifier picked, BlockState state, BlockView world, BlockPos pos) {
        Identifier hit = Registries.BLOCK.getId(state.getBlock());
        PlacedPart part = placedPart(picked, hit, name -> property(state, name));
        if (part == PlacedPart.NONE && hit.equals(picked) && isDaedalonCapital(picked)) {
            Identifier below = Registries.BLOCK.getId(world.getBlockState(pos.down()).getBlock());
            if (isEntasis(below)) return new PlacedPart("_entasis_column", false);
        }
        return part;
    }

    static PlacedPart placedPart(Identifier picked, Identifier hit, Function<String, String> property) {
        if (!picked.equals(hit)) {
            if (isDaedalonCapital(picked) && hit.getNamespace().equals("daedalon") && hit.getPath().equals("capital_part")) {
                return new PlacedPart("_column_circular_double", true);
            }
            return PlacedPart.NONE;
        }
        boolean large = isDaedalonCapital(picked) && property.apply("size").equals("double");
        String suffix = preferredCompanion(picked, property);
        return suffix.isEmpty() && !large ? PlacedPart.NONE : new PlacedPart(suffix, large);
    }

    private static boolean isDaedalonCapital(Identifier id) {
        return id.getNamespace().equals("daedalon") && id.getPath().endsWith("_capital");
    }

    /** Optional mods' state values are their serialized names. */
    public static String preferredCompanion(Identifier id, BlockState state) {
        return preferredCompanion(id, name -> property(state, name));
    }

    static String preferredCompanion(Identifier id, Function<String, String> property) {
        if (id.getNamespace().equals("erydon") && id.getPath().contains("_column_")) {
            if (id.getPath().endsWith("_column_gothic")) return "_gothic_capital";
            boolean head = property.apply("part").equals("capital") || property.apply("section").startsWith("capital_");
            if (head && property.apply("capital").equals("guilloche")) return "_byzantine_capital";
        } else if (isDaedalonCapital(id)) {
            return switch (property.apply("capital_support")) {
                case "square", "square_shaft" -> "_column_square";
                case "gothic", "gothic_shaft" -> "_column_gothic";
                default -> property.apply("size").equals("double") ? "_column_circular_double" : "";
            };
        }
        return "";
    }

    private static String property(BlockState state, String name) {
        Property<?> key = state.getBlock().getStateManager().getProperty(name);
        return key != null && state.get(key) instanceof StringIdentifiable value ? value.asString() : "";
    }
}
