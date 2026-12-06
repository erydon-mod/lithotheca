package com.oliver.lithotheca.catalogue;

import java.util.Locale;

/** Stable filter keys shared by every source and resource pack. */
public enum BlockColour {
    WHITE(0xF0EDE6), GREY(0x8B8B88), BLACK(0x292829), BROWN(0x805739), BEIGE(0xD7BD95),
    RED(0xBF4540), ORANGE(0xDD863A), YELLOW(0xE0C84F), GREEN(0x68944F), CYAN(0x4AA9A6),
    BLUE(0x4E7DBF), PURPLE(0x9063AC), PINK(0xDE8CB1);

    private static final BlockColour[] COLOURS = values();
    private final int swatch;
    private final String key;

    BlockColour(int rgb) {
        swatch = 0xFF000000 | rgb;
        key = name().toLowerCase(Locale.ROOT);
    }

    public String key() {
        return key;
    }

    public int bit() {
        return 1 << ordinal();
    }

    public int swatch() {
        return swatch;
    }

    public static BlockColour fromKey(String value) {
        for (BlockColour colour : COLOURS) {
            if (colour.key.equals(value)) return colour;
        }
        return null;
    }
}
