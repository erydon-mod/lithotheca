package com.oliver.lithotheca.catalogue;

import static com.oliver.lithotheca.catalogue.BlockColour.*;

/** Alpha-weighted visible area per colour. Averages would turn leaves and red petals into brown. */
public final class ColourSamples {
    private static final BlockColour[] COLOURS = BlockColour.values();
    private final long[] area = new long[COLOURS.length];
    private long total;

    /** Straight ARGB, after applying the model's tint where applicable. */
    public void add(int argb) {
        int alpha = argb >>> 24;
        if (alpha == 0) return;
        int red = argb >>> 16 & 255;
        int green = argb >>> 8 & 255;
        int blue = argb & 255;
        area[classify(red, green, blue).ordinal()] += alpha;
        total += alpha;
    }

    public boolean isEmpty() {
        return total == 0;
    }

    public void merge(ColourSamples other) {
        for (int i = 0; i < area.length; i++) area[i] += other.area[i];
        total += other.total;
    }

    public int mask(String id) {
        String path = id.substring(id.indexOf(':') + 1);
        return mask(id, ConquestNature.isPlant(path));
    }

    public int mask(String id, boolean flora) {
        if (isEmpty()) return namedPalette(id);
        int result = 0;
        int dominant = 0;
        for (BlockColour colour : COLOURS) {
            long visible = area[colour.ordinal()];
            if (visible > area[dominant]) dominant = colour.ordinal();
            // Tiny sparkling highlights, soil, and near-black outlines are poor filter values.
            // A small bright flower head, however, is often the feature the player selected.
            int percent = switch (colour) {
                case BLACK, GREY -> 26;
                case BROWN, BEIGE -> 15;
                case WHITE -> flora ? 5 : 13;
                case GREEN -> 12;
                default -> flora ? 4 : 8;
            };
            if (visible * 100 >= total * percent) result |= colour.bit();
        }
        return result | COLOURS[dominant].bit();
    }

    // Dyed products can still be recognised when a custom renderer supplies no visible sprite.
    // Only use explicit dye + product pairs. "Black knapweed" and "orange tree" are species.
    private static int namedPalette(String id) {
        String path = id.substring(id.indexOf(':') + 1);
        for (String product : DYE_PRODUCTS) {
            if (path.endsWith(product)) {
                String dye = path.substring(0, path.length() - product.length());
                return switch (dye) {
                    case "gray", "light_gray", "light_grey" -> GREY.bit();
                    case "light_blue" -> BLUE.bit();
                    case "lime" -> GREEN.bit();
                    case "magenta" -> PURPLE.bit() | PINK.bit();
                    default -> {
                        BlockColour colour = BlockColour.fromKey(dye);
                        yield colour == null ? 0 : colour.bit();
                    }
                };
            }
        }
        return 0;
    }

    private static final String[] DYE_PRODUCTS = {
            "_wool", "_carpet", "_concrete", "_concrete_powder", "_terracotta", "_stained_glass",
            "_stained_glass_pane", "_candle", "_bed", "_banner", "_shulker_box"
    };

    private static BlockColour classify(int red, int green, int blue) {
        int max = Math.max(red, Math.max(green, blue));
        int min = Math.min(red, Math.min(green, blue));
        int chroma = max - min;
        if (max <= 18 || max <= 42 && chroma <= 18) return BLACK;
        // A few RGB levels of blue in deepslate or grey wool are shading, not blue paint.
        if (chroma <= 7 || max < 105 && chroma <= 16 || chroma * 100 <= max * 11) {
            return max < 51 ? BLACK : max >= 181 ? WHITE : GREY;
        }
        int hue;
        if (max == red) hue = 60 * (green - blue) / chroma;
        else if (max == green) hue = 120 + 60 * (blue - red) / chroma;
        else hue = 240 + 60 * (red - green) / chroma;
        if (hue < 0) hue += 360;

        // Warm and cool casts are common on nominally white petals. Keep pale sand distinct.
        if (max >= 175 && chroma * 100 <= max * 18 && (hue < 20 || hue > 65)) return WHITE;
        if (hue < 16 || hue >= 345) {
            if (max >= 115 && chroma * 100 < max * 40 && (blue >= green - 2 || max >= 180 && hue < 12)) return PINK;
            if (hue >= 12 && hue < 16 && max >= 155 && chroma * 100 >= max * 53) return ORANGE;
            if (hue < 16 && green > blue && chroma * 100 < max * 53) return BROWN;
            return RED;
        }
        if (hue < 62) {
            if (max >= 150 && chroma * 100 <= max * 38) return BEIGE;
            if (hue >= 42 && max >= 125) return YELLOW;
            if (hue < 42 && max >= 155 && chroma * 100 >= max * 53) return ORANGE;
            return BROWN;
        }
        if (hue < 159) return GREEN;
        if (hue < 194) return CYAN;
        if (hue < 246) return BLUE;
        if (hue < 317) {
            if (hue >= 292 && max >= 180 && chroma * 100 < max * 58) return PINK;
            return PURPLE;
        }
        return PINK;
    }
}
