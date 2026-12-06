package com.oliver.lithotheca.catalogue;

import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

public record CatalogueEntry(
        Identifier id,
        String source,
        String material,
        String texture,
        String shape,
        String style,
        String searchText,
        String duplicateGroup,
        RelatedBlocks.Profile related,
        String displayName,
        String surfaceFinish,
        boolean profiled
) {
    public static final String CONQUEST_PLANTS_CATEGORY = "Trees and Plants";

    public CatalogueEntry(Identifier id, String source, String material, String texture, String shape, String style,
                          String searchText, String duplicateGroup, RelatedBlocks.Profile related, String displayName,
                          String surfaceFinish) {
        this(id, source, material, texture, shape, style, searchText, duplicateGroup, related, displayName, surfaceFinish,
                false);
    }

    CatalogueEntry withDuplicateGroup(String group) {
        return new CatalogueEntry(id, source, material, texture, shape, style, searchText, group, related, displayName,
                surfaceFinish, profiled);
    }

    public ItemStack stack() {
        return Registries.ITEM.get(id).getDefaultStack().copyWithCount(1);
    }

    public boolean inferred() {
        if (profiled || BotanikosCatalogue.isGardenPlant(id)) return false;
        return switch (source) {
            case "minecraft", "erydon", "themelios", "daedalon", "conquest" -> false;
            default -> true;
        };
    }
}
