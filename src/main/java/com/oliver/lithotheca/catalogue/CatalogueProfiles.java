package com.oliver.lithotheca.catalogue;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Formatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** Imports and exports the instance's catalogue metadata without loading mod code from a file. */
public final class CatalogueProfiles {
    private static final Logger LOGGER = LoggerFactory.getLogger("lithotheca");
    private static final Gson GSON = new Gson();
    private static final Object PROFILE_LOCK = new Object();
    private static final int MANIFEST_NAME_LENGTH = 160;
    private static final Pattern WHITESPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    private static volatile Map<String, StoredProfile> storedProfiles = Map.of();
    private static boolean loaded;

    private CatalogueProfiles() {
    }

    public static List<Source> sources() {
        return BlockCatalogue.sourceIds().stream()
                .filter(CatalogueProfile::supportsSource)
                .map(CatalogueProfiles::installedSource)
                .flatMap(Optional::stream)
                .sorted(Comparator.comparing(Source::displayName, String.CASE_INSENSITIVE_ORDER).thenComparing(Source::modId))
                .toList();
    }

    public static Status status(String modId) {
        StoredProfile stored = modId == null ? null : storedProfiles.get(modId);
        return stored == null ? new Status(modId == null ? "" : modId, false, false, "", 0) : stored.status();
    }

    /** Whether the currently published picker entries use a custom profile for this source. */
    public static boolean activeProfile(String modId) {
        return BlockCatalogue.hasActiveProfile(modId);
    }

    public static Status importProfile(Path file) throws IOException {
        return install(readBytes(file));
    }

    public static Status importProfile(String json) throws IOException {
        if (json == null || json.length() > CatalogueProfile.MAX_FILE_BYTES) {
            throw new IOException("Invalid catalogue profile size");
        }
        ByteBuffer encoded = StandardCharsets.UTF_8.newEncoder().encode(CharBuffer.wrap(json));
        if (encoded.remaining() > CatalogueProfile.MAX_FILE_BYTES) throw new IOException("Catalogue profile exceeds 8 MiB");
        byte[] bytes = new byte[encoded.remaining()];
        encoded.get(bytes);
        return install(bytes);
    }

    public static boolean removeProfile(String modId) throws IOException {
        if (!CatalogueProfile.supportsSource(modId)) throw new IOException("Unsupported catalogue source");
        synchronized (PROFILE_LOCK) {
            loadIfNeeded();
            boolean removed = Files.deleteIfExists(profilePath(modId));
            if (!removed && !storedProfiles.containsKey(modId)) return false;
            Map<String, StoredProfile> updated = new HashMap<>(storedProfiles);
            updated.remove(modId);
            storedProfiles = Map.copyOf(updated);
        }
        refreshCatalogue();
        return true;
    }

    /** Exports only the source's registered block items with localized names and known shapes. */
    public static int exportManifest(String modId, Path output) throws IOException {
        if (!CatalogueProfile.supportsSource(modId)) throw new IOException("Unsupported catalogue source");
        Source source = installedSource(modId).orElseThrow(() -> new IOException("The mod is not installed"));
        List<BlockCatalogue.Seed> seeds = BlockCatalogue.seeds(modId);
        if (seeds.isEmpty()) throw new IOException("The mod has no registered block items");
        if (seeds.size() > CatalogueProfile.MAX_ENTRIES) throw new IOException("Catalogue manifest has too many entries");
        if (seeds.stream().anyMatch(seed -> seed.id().toString().length() > CatalogueProfile.MAX_ID_LENGTH)) {
            throw new IOException("Catalogue manifest contains an item ID that is too long");
        }
        List<ManifestEntry> entries = seeds.stream()
                .map(seed -> new ManifestEntry(seed.id().toString(), manifestName(seed),
                        CatalogueClassifier.UNKNOWN.equals(seed.shapeHint()) ? null : seed.shapeHint()))
                .toList();
        Manifest manifest = new Manifest(CatalogueProfile.SCHEMA_VERSION, modId, source.modVersion(),
                CatalogueProfile.MINECRAFT_VERSION, CatalogueProfile.LOADER, entries);
        byte[] bytes = GSON.toJson(manifest).getBytes(StandardCharsets.UTF_8);
        if (bytes.length > CatalogueProfile.MAX_FILE_BYTES) throw new IOException("Catalogue manifest exceeds 8 MiB");
        writeAtomically(output, bytes);
        return entries.size();
    }

    private static String manifestName(BlockCatalogue.Seed seed) {
        String unformatted = Formatting.strip(seed.name());
        String singleLine = WHITESPACE.matcher(unformatted).replaceAll(" ");
        StringBuilder plainText = new StringBuilder();
        singleLine.codePoints().filter(value -> !CatalogueProfile.invalidText(value)).forEach(plainText::appendCodePoint);
        String name = Normalizer.normalize(plainText, Normalizer.Form.NFC).strip();
        if (name.isEmpty()) name = seed.id().getPath();
        if (name.length() <= MANIFEST_NAME_LENGTH) return name;
        int end = Character.isHighSurrogate(name.charAt(MANIFEST_NAME_LENGTH - 1))
                ? MANIFEST_NAME_LENGTH - 1 : MANIFEST_NAME_LENGTH;
        return name.substring(0, end).stripTrailing();
    }

    static Map<String, CatalogueProfile> activeProfiles() {
        synchronized (PROFILE_LOCK) {
            loadIfNeeded();
        }
        Map<String, CatalogueProfile> active = new HashMap<>();
        storedProfiles.forEach((modId, stored) -> {
            if (stored.usableEntries() > 0) active.put(modId, stored.profile());
        });
        return Map.copyOf(active);
    }

    private static Status install(byte[] bytes) throws IOException {
        CatalogueProfile profile = CatalogueProfile.read(bytes);
        String modId = profile.modId();
        Source source = installedSource(modId).orElseThrow(() -> new IOException("The profile's mod is not installed"));
        if (!profile.modVersion().equals(source.modVersion())) {
            throw new IOException("Catalogue profile targets a different version of the installed mod");
        }
        int usableEntries = usableEntries(profile, BlockCatalogue.seeds(modId));
        if (usableEntries == 0) throw new IOException("No matching block items in this catalogue profile");
        StoredProfile stored = new StoredProfile(profile, usableEntries);
        synchronized (PROFILE_LOCK) {
            loadIfNeeded();
            writeAtomically(profilePath(modId), bytes);
            Map<String, StoredProfile> updated = new HashMap<>(storedProfiles);
            updated.put(modId, stored);
            storedProfiles = Map.copyOf(updated);
        }
        refreshCatalogue();
        return stored.status();
    }

    private static void loadIfNeeded() {
        if (loaded || BlockCatalogue.sourceIds().isEmpty()) return;
        Map<String, StoredProfile> profiles = new HashMap<>();
        for (Source source : sources()) {
            Path path = profilePath(source.modId());
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) continue;
            try {
                CatalogueProfile profile = CatalogueProfile.read(readBytes(path));
                if (!profile.modId().equals(source.modId())) throw new IOException("Catalogue file has the wrong mod ID");
                int usableEntries = profile.modVersion().equals(source.modVersion())
                        ? usableEntries(profile, BlockCatalogue.seeds(source.modId())) : 0;
                profiles.put(source.modId(), new StoredProfile(profile, usableEntries));
            } catch (IOException exception) {
                LOGGER.warn("Could not load catalogue profile for {}", source.modId(), exception);
            }
        }
        storedProfiles = Map.copyOf(profiles);
        loaded = true;
    }

    static int usableEntries(CatalogueProfile profile, List<BlockCatalogue.Seed> seeds) {
        int matches = 0;
        for (BlockCatalogue.Seed seed : seeds) {
            CatalogueProfile.Entry entry = profile.entries().get(seed.id());
            if (entry != null && entry.hasMetadata()) matches++;
        }
        return matches;
    }

    private static Optional<Source> installedSource(String modId) {
        return FabricLoader.getInstance().getModContainer(modId).map(container -> {
            var metadata = container.getMetadata();
            return new Source(modId, metadata.getVersion().getFriendlyString(), metadata.getName());
        });
    }

    private static Path profilePath(String modId) {
        return FabricLoader.getInstance().getConfigDir().resolve("lithotheca").resolve("catalogues")
                .resolve("profile-" + modId + ".json");
    }

    private static byte[] readBytes(Path file) throws IOException {
        try (InputStream input = Files.newInputStream(file)) {
            byte[] bytes = input.readNBytes(CatalogueProfile.MAX_FILE_BYTES + 1);
            if (bytes.length > CatalogueProfile.MAX_FILE_BYTES) throw new IOException("Catalogue profile exceeds 8 MiB");
            return bytes;
        }
    }

    private static void writeAtomically(Path path, byte[] bytes) throws IOException {
        Path destination = path.toAbsolutePath().normalize();
        Path directory = destination.getParent();
        if (directory == null) throw new IOException("Choose a file for the catalogue");
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, "lithotheca-catalogue-", ".tmp");
        try {
            Files.write(temporary, bytes);
            Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void refreshCatalogue() {
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> BlockCatalogue.refresh(client));
    }

    public record Source(String modId, String modVersion, String displayName) {
    }

    public record Status(String modId, boolean installed, boolean active, String modVersion, int entries) {
    }

    private record StoredProfile(CatalogueProfile profile, int usableEntries) {
        Status status() {
            return new Status(profile.modId(), true, usableEntries > 0, profile.modVersion(), usableEntries);
        }
    }

    private record Manifest(int schemaVersion, String modId, String modVersion, String minecraftVersion, String loader,
                            List<ManifestEntry> entries) {
    }

    private record ManifestEntry(String id, String name, String hint) {
    }
}
