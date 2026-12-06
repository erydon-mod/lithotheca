package com.oliver.lithotheca.catalogue;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import net.minecraft.util.Identifier;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** The versioned interchange format for a catalogue profile. */
record CatalogueProfile(String modId, String modVersion, Map<Identifier, Entry> entries) {
    static final int SCHEMA_VERSION = 1;
    static final int MAX_FILE_BYTES = 8 * 1024 * 1024;
    static final int MAX_ENTRIES = 50_000;
    static final String MINECRAFT_VERSION = "1.20.1";
    static final String LOADER = "fabric";
    static final int MAX_ID_LENGTH = 256;
    private static final int MAX_VERSION_LENGTH = 128;
    private static final int MAX_LABEL_LENGTH = 80;
    private static final int MAX_SEARCH_TERMS = 16;
    private static final Pattern MOD_ID = Pattern.compile("[a-z][a-z0-9_-]{1,63}");
    private static final Set<String> RESERVED_SOURCES = Set.of(
        "minecraft", "lithotheca", "erydon", "themelios", "erydon_themelios", "daedalon");

    static boolean supportsSource(String modId) {
        return modId != null && MOD_ID.matcher(modId).matches() && !RESERVED_SOURCES.contains(modId);
    }

    static CatalogueProfile read(byte[] bytes) throws IOException {
        if (bytes.length > MAX_FILE_BYTES) throw new IOException("Catalogue profile exceeds 8 MiB");
        try (JsonReader reader = new JsonReader(new InputStreamReader(
                new ByteArrayInputStream(bytes), StandardCharsets.UTF_8.newDecoder()))) {
            Set<String> fields = new HashSet<>();
            String modId = null;
            String modVersion = null;
            String minecraftVersion = null;
            String loader = null;
            Map<Identifier, Entry> entries = null;
            reader.beginObject();
            while (reader.hasNext()) {
                switch (nextField(reader, fields)) {
                    case "schemaVersion" -> {
                        if (reader.peek() != JsonToken.NUMBER || !Integer.toString(SCHEMA_VERSION).equals(reader.nextString())) {
                            throw new IOException("Unsupported catalogue schema version");
                        }
                    }
                    case "modId" -> modId = readText(reader, 64, "mod ID");
                    case "modVersion" -> modVersion = readText(reader, MAX_VERSION_LENGTH, "mod version");
                    case "minecraftVersion" -> minecraftVersion = readText(reader, MAX_VERSION_LENGTH, "Minecraft version");
                    case "loader" -> loader = readText(reader, MAX_LABEL_LENGTH, "mod loader");
                    case "entries" -> entries = readEntries(reader);
                    default -> throw new IOException("Unknown catalogue profile field");
                }
            }
            reader.endObject();
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new IOException("Unexpected text after catalogue profile");
            if (!supportsSource(modId)) throw new IOException("Unsupported catalogue source");
            if (!fields.contains("schemaVersion") || modVersion == null || entries == null) {
                throw new IOException("Catalogue profile header or entries are missing");
            }
            if (!MINECRAFT_VERSION.equals(minecraftVersion) || !LOADER.equals(loader)) {
                throw new IOException("Catalogue profiles must target Fabric Minecraft " + MINECRAFT_VERSION);
            }
            for (Identifier id : entries.keySet()) {
                if (!id.getNamespace().equals(modId)) throw new IOException("Catalogue entry belongs to another mod");
            }
            return new CatalogueProfile(modId, modVersion, Map.copyOf(entries));
        } catch (IllegalStateException exception) {
            throw new IOException("Invalid catalogue profile JSON", exception);
        }
    }

    private static Map<Identifier, Entry> readEntries(JsonReader reader) throws IOException {
        Map<Identifier, Entry> entries = new HashMap<>();
        reader.beginArray();
        while (reader.hasNext()) {
            if (entries.size() >= MAX_ENTRIES) throw new IOException("Catalogue profile has too many entries");
            Set<String> fields = new HashSet<>();
            Identifier id = null;
            String category = null;
            String material = null;
            String finish = null;
            String form = null;
            List<String> searchTerms = List.of();
            reader.beginObject();
            while (reader.hasNext()) {
                switch (nextField(reader, fields)) {
                    case "id" -> id = readId(reader);
                    case "category" -> category = readLabel(reader, "category");
                    case "material" -> material = readLabel(reader, "material");
                    case "finish" -> finish = readLabel(reader, "finish");
                    case "form" -> form = readLabel(reader, "form");
                    case "searchTerms" -> searchTerms = readSearchTerms(reader);
                    default -> throw new IOException("Unknown catalogue entry field");
                }
            }
            reader.endObject();
            if (id == null) throw new IOException("Catalogue entry is missing an ID");
            if (entries.putIfAbsent(id, new Entry(category, material, finish, form, searchTerms)) != null) {
                throw new IOException("Duplicate ID in catalogue profile");
            }
        }
        reader.endArray();
        return entries;
    }

    private static String nextField(JsonReader reader, Set<String> seen) throws IOException {
        String name = reader.nextName();
        if (!seen.add(name)) throw new IOException("Repeated field in catalogue profile");
        return name;
    }

    private static Identifier readId(JsonReader reader) throws IOException {
        String text = readText(reader, MAX_ID_LENGTH, "block item ID");
        Identifier id = Identifier.tryParse(text);
        if (id == null || id.getPath().isEmpty() || !id.toString().equals(text)) {
            throw new IOException("Catalogue entries need fully qualified block item IDs");
        }
        return id;
    }

    private static List<String> readSearchTerms(JsonReader reader) throws IOException {
        Set<String> terms = new LinkedHashSet<>();
        int count = 0;
        reader.beginArray();
        while (reader.hasNext()) {
            if (++count > MAX_SEARCH_TERMS) throw new IOException("Catalogue entry has too many search terms");
            terms.add(readLabel(reader, "search term"));
        }
        reader.endArray();
        return List.copyOf(terms);
    }

    private static String readLabel(JsonReader reader, String field) throws IOException {
        return readText(reader, MAX_LABEL_LENGTH, field).strip();
    }

    private static String readText(JsonReader reader, int maxLength, String field) throws IOException {
        if (reader.peek() != JsonToken.STRING) throw new IOException("Catalogue " + field + " must be text");
        String value = reader.nextString();
        if (value.isBlank() || value.length() > maxLength || value.codePoints().anyMatch(CatalogueProfile::invalidText)) {
            throw new IOException("Invalid catalogue " + field);
        }
        return value;
    }

    static boolean invalidText(int codePoint) {
        int type = Character.getType(codePoint);
        return Character.isISOControl(codePoint) || codePoint == '§' || type == Character.SURROGATE
                || type == Character.LINE_SEPARATOR || type == Character.PARAGRAPH_SEPARATOR
                || codePoint >= 0x202a && codePoint <= 0x202e || codePoint >= 0x2066 && codePoint <= 0x2069;
    }

    record Entry(String category, String material, String finish, String form, List<String> searchTerms) {
        boolean hasMetadata() {
            return category != null || material != null || finish != null || form != null || !searchTerms.isEmpty();
        }
    }
}
