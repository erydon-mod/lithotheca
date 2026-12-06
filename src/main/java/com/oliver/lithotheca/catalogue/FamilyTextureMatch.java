package com.oliver.lithotheca.catalogue;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The material choices offered when exploring a Collection block's textures. */
public final class FamilyTextureMatch {
    private static final Set<String> SOURCES = Set.of("erydon", "themelios", "daedalon");
    private final CatalogueEntry reference;
    private final List<String> materials;
    private final String design;
    private final boolean entasis;

    private FamilyTextureMatch(CatalogueEntry reference) {
        this.reference = reference;
        materials = List.of(reference.material().split(" / "));
        design = design(reference);
        entasis = CollectionParts.isEntasis(reference.id());
    }

    public static FamilyTextureMatch forEntry(CatalogueEntry entry) {
        if (entry == null || entry.profiled() || !SOURCES.contains(entry.source())) return null;
        if (CatalogueClassifier.isFamilyStone(entry.material()) || entry.shape().equals("Cover")
                || CatalogueItems.isOlympianSelector(entry.id())) {
            return new FamilyTextureMatch(entry);
        }
        return null;
    }

    public CatalogueEntry reference() {
        return reference;
    }

    public boolean includes(CatalogueEntry entry) {
        if (entry.profiled() || !SOURCES.contains(entry.source())) return false;
        // Entasis has one shaft design across all stones, with an aged and a fresh item for each.
        if (entasis) return CollectionParts.isEntasis(entry.id());
        if (materialTier(entry) < 2) return true;
        if (!reference.shape().equals(entry.shape())) return false;
        // The bronze and silver medallions each have a single authored finish.
        if (CatalogueItems.isOlympianSelector(reference.id()) && CatalogueItems.isOlympianSelector(entry.id())) {
            return reference.texture().equals(entry.texture()) || metalSelector(reference) || metalSelector(entry);
        }
        if (!reference.texture().equals(entry.texture())) return false;
        if (!reference.shape().equals("Cover") && !CatalogueClassifier.isFamilyStone(entry.material())) return false;
        return design.equals(design(entry));
    }

    private static boolean metalSelector(CatalogueEntry entry) {
        return entry.material().equals("Bronze") || entry.material().equals("Silver");
    }

    /** Stable sorting by this tier preserves the relevance order inside each material group. */
    public int materialTier(CatalogueEntry entry) {
        String material = entry.material();
        if (material.equals(reference.material())) return 0;
        if (entasis) return reference.texture().equals(entry.texture()) ? 1 : 2;
        int join = material.indexOf(" / ");
        for (String stone : materials) {
            if (material.equals(stone) || join >= 0 && (material.startsWith(stone + " / ")
                    || material.endsWith(" / " + stone))) return 1;
        }
        return 2;
    }

    // Strip only complete material tokens. Keep the finish, model, style, size and orientation,
    // including for designs with a trailing material (the Spartan statue and surface covers).
    private static String design(CatalogueEntry entry) {
        String[] materials = entry.material().toLowerCase(Locale.ROOT).split(" / ");
        StringBuilder design = new StringBuilder();
        for (String token : entry.id().getPath().split("_")) {
            if (token.equals(materials[0]) || materials.length > 1 && token.equals(materials[1])) continue;
            if (!design.isEmpty()) design.append('_');
            design.append(token);
        }
        return design.toString();
    }
}
