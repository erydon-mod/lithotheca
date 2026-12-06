package com.oliver.lithotheca.catalogue;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Recognizes complementary pieces of the same authored column design from registry IDs. */
public final class DesignParts {
    private static final ToIntFunction<CatalogueEntry> NONE = entry -> 0;
    private static final Pattern SUPPORT = Pattern.compile("(?:^|_)(?:column|pillar)(?=_|$)");
    private static final Pattern SECTION = Pattern.compile("_(capital|upper|base|plinth|lower|middle[12]?|shaft)(?=_|$)");
    private static final Pattern PLAIN_CONQUEST_PART = Pattern.compile("(.+)_(pillar|capital)");
    private static final Pattern ASSEMBLY = Pattern.compile("(?:^|_)(?:column|pillar|capital|base)(?=_|$)");
    // Conquest uses the same geometry suffix on the shaft, the assembled base and the assembled capital.
    private static final Pattern CONQUEST_SECTION = Pattern.compile(
            "(?:_with_([a-z0-9_]+?)_(?:doric_)?(capital|base)|_(capital|base))?"
            + "(_pillar|_wall|_vertical_(?:slab|quarter|corner))?");
    private static final Set<String> PROFILE_FORMS = Set.of(
            "column", "pillar", "shaft", "base", "capital", "plinth", "pedestal",
            "column shaft", "column base", "column capital", "pillar base", "pillar capital");

    private DesignParts() {
    }

    public static List<CatalogueEntry> companions(CatalogueEntry target, List<CatalogueEntry> catalogue) {
        ToIntFunction<CatalogueEntry> rank = scorer(target);
        if (rank == NONE) return List.of();
        return catalogue.stream().filter(entry -> rank.applyAsInt(entry) > 0).toList();
    }

    static ToIntFunction<CatalogueEntry> scorer(CatalogueEntry reference) {
        String path = reference.id().getPath();
        if (!supportsProfileForm(reference)) return NONE;
        boolean conquest = reference.source().equals("conquest");
        if (conquest) {
            Matcher plain = PLAIN_CONQUEST_PART.matcher(path);
            if (plain.matches() && !ASSEMBLY.matcher(plain.group(1)).find()) {
                String counterpart = plain.group(1) + (plain.group(2).equals("pillar") ? "_capital" : "_pillar");
                return entry -> entry.source().equals("conquest") && entry.id().getPath().equals(counterpart)
                        && supportsProfileForm(entry) ? 2 : 0;
            }
        }
        Matcher support = SUPPORT.matcher(path);
        if (!support.find()) return NONE;
        String stem = path.substring(0, support.end());
        Part target = part(path.substring(stem.length()), conquest);
        if (target == null) return NONE;
        return candidate -> {
            String other = candidate.id().getPath();
            if (!reference.source().equals(candidate.source()) || !other.startsWith(stem)
                    || other.length() > stem.length() && other.charAt(stem.length()) != '_'
                    || !supportsProfileForm(candidate)) return 0;
            Part part = part(other.substring(stem.length()), conquest);
            if (part == null || part.role == target.role || !target.geometry.equals(part.geometry)) return 0;
            // A blue shaft can take a marble or sandstone capital. A marble capital goes with the marble base.
            if (!target.accent.isEmpty() && !part.accent.isEmpty() && !target.accent.equals(part.accent)) return 0;
            return part.role == Role.SHAFT || target.role == Role.SHAFT && part.role == Role.CAPITAL ? 2 : 1;
        };
    }

    private static boolean supportsProfileForm(CatalogueEntry entry) {
        return !entry.profiled() || PROFILE_FORMS.contains(entry.shape().toLowerCase(Locale.ROOT));
    }

    private static Part part(String suffix, boolean conquest) {
        if (conquest) {
            Matcher match = CONQUEST_SECTION.matcher(suffix);
            if (!match.matches()) return null;
            String section = match.group(2) == null ? match.group(3) : match.group(2);
            return new Part(role(section), match.group(4) == null ? "" : match.group(4),
                    match.group(1) == null ? "" : match.group(1));
        }
        Matcher section = SECTION.matcher(suffix);
        if (!section.find()) return new Part(Role.SHAFT, suffix, "");
        Role role = role(section.group(1));
        String geometry = suffix.substring(0, section.start()) + suffix.substring(section.end());
        // Preserve width, half/full, material and finish; remove only one unambiguous part token.
        return section.find() ? null : new Part(role, geometry, "");
    }

    private static Role role(String word) {
        if (word == null) return Role.SHAFT;
        return switch (word) {
            case "capital", "upper" -> Role.CAPITAL;
            case "base", "plinth", "lower" -> Role.BASE;
            default -> Role.SHAFT;
        };
    }

    private enum Role { SHAFT, CAPITAL, BASE }
    private record Part(Role role, String geometry, String accent) {}
}
