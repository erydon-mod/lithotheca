package com.oliver.lithotheca.catalogue;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.regex.Pattern;

/** Orders already-filtered entries against a block with source-specific classification. */
public final class FamilyMatchOrder {
    private static final Pattern WORD_SEPARATOR = Pattern.compile("[^a-z0-9]+");
    private static final Set<String> INLAY_VARIANTS = Set.of("bronze", "silver", "grout");
    private static final Set<String> MASONRY_TEXTURES = Set.of("Hewn", "Rock", "Rusticated", "Ashlar");
    private static final Set<String> GROUPED_FORMS = Set.of("column", "cornice", "cylinder", "slice", "layer");

    private FamilyMatchOrder() {
    }

    public static boolean supports(CatalogueEntry target) {
        if (target.profiled()) return true;
        return switch (target.source()) {
            case "erydon", "themelios", "daedalon", "conquest", "botanikos" -> true;
            default -> false;
        };
    }

    public static ToIntFunction<CatalogueEntry> scorer(CatalogueEntry target, boolean textures) {
        return scorer(target, textures, CollectionParts.PlacedPart.NONE);
    }

    public static ToIntFunction<CatalogueEntry> scorer(CatalogueEntry target, boolean textures, String preferredSuffix) {
        return scorer(target, textures, new CollectionParts.PlacedPart(preferredSuffix, preferredSuffix.equals("_column_circular_double")));
    }

    public static ToIntFunction<CatalogueEntry> scorer(CatalogueEntry target, boolean textures, CollectionParts.PlacedPart placed) {
        Set<String> targetPattern = patternWords(target.texture());
        Set<String> targetForm = formWords(target);
        String targetType = CatalogueOrder.type(target);
        boolean groupedForm = !textures && GROUPED_FORMS.contains(targetType);
        String stoneType = textures ? CatalogueClassifier.stoneType(target.material()) : null;
        ToIntFunction<CatalogueEntry> collectionParts = textures ? entry -> 0 : CollectionParts.scorer(target, placed);
        ToIntFunction<CatalogueEntry> designParts = textures ? entry -> 0 : DesignParts.scorer(target);

        return candidate -> {
            if (target.id().equals(candidate.id())) return Integer.MAX_VALUE;
            if (CatalogueItems.isOlympianSelectorFor(candidate.id(), target.id())) return Integer.MAX_VALUE - 1;
            // Confirmed partners precede palette similarity. Keep exact material/finish and named style
            // as tie breakers, including Gothic on a Gothic shaft.
            int collectionPart = collectionParts.applyAsInt(candidate);
            int partner = Math.max(collectionPart >= CollectionParts.ASSEMBLY ? collectionPart : 0,
                    designParts.applyAsInt(candidate));
            if (partner > 0) {
                int rank = 40_000 + 100 * partner;
                if (sameKnownFacet(target.material(), candidate.material())) rank += 8;
                if (sameKnownFacet(target.texture(), candidate.texture())) rank += 4;
                if (sameKnownFacet(target.style(), candidate.style()) && !target.style().equals("Core")) rank += 2;
                return rank;
            }

            boolean sameTexture = sameKnownFacet(target.texture(), candidate.texture());
            boolean sameShape = sameKnownFacet(target.shape(), candidate.shape());
            int score = sameKnownFacet(target.material(), candidate.material()) ? 16_000 : 0;
            // Each pivot keeps one facet fixed by default, then prefers the exact value of the facet being explored.
            if (textures ? sameShape : sameTexture) score += 8_000;
            if (textures ? sameTexture : sameShape) score += 4_000;
            // Small and large cylinders, for example, have separate filter values but share a form.
            if (groupedForm && !sameShape && targetType.equals(CatalogueOrder.type(candidate))) score += 2_000;
            if (collectionPart == CollectionParts.RELATED_FORM) score += 700;
            Set<String> candidatePattern = patternWords(candidate.texture());
            if (!targetPattern.isEmpty() && targetPattern.equals(candidatePattern)) score += 1_000;
            if (textures && !sameTexture) {
                if (MASONRY_TEXTURES.contains(target.texture()) && MASONRY_TEXTURES.contains(candidate.texture())) {
                    score += 200;
                } else if (targetPattern.stream().anyMatch(candidatePattern::contains)) {
                    score += 200;
                }
            }

            score += formSimilarity(targetForm, formWords(candidate));
            if (!target.surfaceFinish().isEmpty() && target.surfaceFinish().equals(candidate.surfaceFinish())) score += 8;
            if (stoneType != null && stoneType.equals(CatalogueClassifier.stoneType(candidate.material()))) score += 4;
            if (sameKnownFacet(target.style(), candidate.style())) score += 2;
            if (target.source().equals(candidate.source())) score++;
            return score;
        };
    }

    private static boolean sameKnownFacet(String first, String second) {
        return !first.equals(CatalogueClassifier.UNKNOWN) && first.equals(second);
    }

    private static Set<String> patternWords(String texture) {
        Set<String> words = words(texture);
        words.removeAll(INLAY_VARIANTS);
        return words;
    }

    private static Set<String> formWords(CatalogueEntry entry) {
        // Registry paths retain form descriptors, including legacy word order, across display-name and shader changes.
        Set<String> words = words(entry.id().getPath());
        removeWords(words, entry.material());
        removeWords(words, entry.texture());
        return words;
    }

    private static void removeWords(Set<String> words, String value) {
        for (String token : WORD_SEPARATOR.split(value.toLowerCase(Locale.ROOT))) {
            words.remove(token);
        }
    }

    private static Set<String> words(String value) {
        Set<String> words = new HashSet<>();
        for (String token : WORD_SEPARATOR.split(value.toLowerCase(Locale.ROOT))) {
            if (!token.isEmpty() && !token.equals("unclassified")) words.add(token);
        }
        return words;
    }

    private static int formSimilarity(Set<String> target, Set<String> candidate) {
        if (target.isEmpty() || candidate.isEmpty()) return 0;
        int shared = 0;
        for (String word : target) {
            if (candidate.contains(word)) shared++;
        }
        // A shallow vertical slope retains both words in "vertical slope". A plain slope retains only one.
        int coverage = 300 * shared / target.size();
        int overlap = 100 * shared / (target.size() + candidate.size() - shared);
        return coverage + overlap;
    }
}
