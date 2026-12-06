package com.oliver.lithotheca.catalogue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.regex.Pattern;

/** Keeps related forms together after the picker has applied its filters. */
public final class CatalogueOrder {
    private static final Pattern WORDS = Pattern.compile("[^\\p{L}\\p{Nd}]+");
    private static final Pattern SPACE = Pattern.compile("\\s+");
    private static final List<String> TYPES = List.of(
        "block", "slab", "stairs", "wall", "fence", "fence gate", "door", "trapdoor", "pane", "window",
        "layer", "slice", "slope", "roof", "post", "beam", "column", "cylinder", "capital", "arch", "surround",
        "cornice", "coping", "ceiling", "corbel", "frieze", "panel", "cover", "chimney", "light", "lamp",
        "pendant", "lantern", "brazier", "oil burner", "statue", "medallion", "bust", "monument", "plinth", "finial", "urn", "planter", "basin",
        "fountain", "bench", "dome", "log", "foliage", "sapling", "flower", "groundcover", "ore", "fluid", "portal"
    );

    private CatalogueOrder() {
    }

    public static void sort(List<CatalogueEntry> entries, CatalogueEntry target, String query,
                            ToIntFunction<CatalogueEntry> matchScore) {
        if (entries.size() < 2) return;
        String phrase = SPACE.matcher(query.strip().toLowerCase(Locale.ROOT)).replaceAll(" ");
        Set<String> terms = words(phrase);
        String targetType = target == null ? "" : type(target);
        List<Ranked> ranked = new ArrayList<>(entries.size());
        for (CatalogueEntry entry : entries) {
            int textRank = terms.isEmpty() ? 0 : textRank(entry, phrase, terms);
            int matchRank = matchScore == null ? 0 : matchScore.applyAsInt(entry);
            String type = type(entry);
            ranked.add(new Ranked(entry, textRank, target != null && entry.id().equals(target.id()),
                    matchRank, type, typeIndex(type)));
        }

        // An exact name, a matching statue selector or a closer finish belongs ahead of a weaker
        // result, even across types. Keep types together within each level of relevance.
        ranked.sort(Comparator.comparingInt(Ranked::textRank).reversed()
            .thenComparing(Ranked::isTarget, Comparator.reverseOrder())
            .thenComparing(Comparator.comparingInt(Ranked::matchRank).reversed())
            .thenComparingInt(row -> row.type.equals(targetType) && !targetType.equals("unclassified") ? 0 : 1)
            .thenComparingInt(Ranked::typeIndex)
            .thenComparing(Ranked::type)
            .thenComparing(row -> row.entry.shape(), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(row -> row.entry.material(), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(row -> row.entry.texture(), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(row -> row.entry.style(), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(row -> row.entry.displayName(), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(row -> row.entry.id()));

        entries.clear();
        for (Ranked row : ranked) entries.add(row.entry);
    }

    static String type(CatalogueEntry entry) {
        String shape = entry.shape().toLowerCase(Locale.ROOT);
        if (shape.equals("block") || shape.equals("unclassified")) {
            String inferred = entry.related().shape();
            if (!inferred.isEmpty() && !inferred.equals("block")) shape = inferred;
            else if (!entry.related().kind().isEmpty()) shape = entry.related().kind();
        }
        return switch (shape) {
            case "small cornice", "large cornice" -> "cornice";
            case "small cylinder", "large cylinder" -> "cylinder";
            case "horizontal slice", "vertical slice" -> "slice";
            case "vertical layer", "multiface layer" -> "layer";
            case "pillar" -> "column";
            case "", "unclassified" -> "unclassified";
            default -> shape;
        };
    }

    private static int typeIndex(String type) {
        int index = TYPES.indexOf(type);
        return index < 0 ? TYPES.size() : index;
    }

    private static int textRank(CatalogueEntry entry, String phrase, Set<String> terms) {
        String name = entry.displayName().toLowerCase(Locale.ROOT);
        if (entry.id().toString().equals(phrase) || entry.id().getPath().equals(phrase)) return Integer.MAX_VALUE;
        String path = entry.id().getPath().replace('_', ' ');
        int phraseRank = name.equals(phrase) ? 4 : name.startsWith(phrase + " ") ? 3
            : containsPhrase(name, phrase) ? 2 : containsPhrase(path, phrase) ? 1 : 0;
        Set<String> nameWords = words(name);
        Set<String> pathWords = words(path);
        int exact = 0;
        int prefixes = 0;
        for (String term : terms) {
            if (nameWords.contains(term)) exact += 2;
            else if (hasPrefix(nameWords, term)) prefixes += 2;
            if (pathWords.contains(term)) exact++;
            else if (hasPrefix(pathWords, term)) prefixes++;
        }
        // A selector is labelled "Olympian God Statue" by Daedalon. Its actual Medallion form
        // is stronger evidence for a medallion search than a motif mentioned only in aliases.
        int facets = facetRank(phrase, entry.shape()) + facetRank(phrase, entry.material())
            + facetRank(phrase, entry.texture()) + facetRank(phrase, entry.style()) + facetRank(phrase, entry.surfaceFinish());
        return phraseRank * 10_000 + exact * 100 + facets + prefixes;
    }

    private static int facetRank(String phrase, String facet) {
        if (facet.isEmpty() || facet.equals(CatalogueClassifier.UNKNOWN) || facet.length() > phrase.length()) return 0;
        return containsPhrase(phrase, facet.toLowerCase(Locale.ROOT)) ? 10 : 0;
    }

    private static boolean containsPhrase(String text, String phrase) {
        int start = text.indexOf(phrase);
        while (start >= 0) {
            int end = start + phrase.length();
            boolean left = start == 0 || !Character.isLetterOrDigit(text.charAt(start - 1));
            boolean right = end == text.length() || !Character.isLetterOrDigit(text.charAt(end));
            if (left && right) return true;
            start = text.indexOf(phrase, start + 1);
        }
        return false;
    }

    private static boolean hasPrefix(Set<String> words, String prefix) {
        for (String word : words) {
            if (word.startsWith(prefix)) return true;
        }
        return false;
    }

    private static Set<String> words(String value) {
        Set<String> words = new HashSet<>();
        for (String word : WORDS.split(value)) {
            if (!word.isEmpty()) words.add(word);
        }
        return words;
    }

    private record Ranked(CatalogueEntry entry, int textRank, boolean isTarget, int matchRank, String type, int typeIndex) {
    }
}
