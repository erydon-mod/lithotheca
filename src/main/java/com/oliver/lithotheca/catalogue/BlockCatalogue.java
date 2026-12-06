package com.oliver.lithotheca.catalogue;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourceReloadListenerKeys;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

public final class BlockCatalogue {
    private static final Logger LOGGER = LoggerFactory.getLogger("lithotheca");
    private static final Comparator<Seed> ID_ORDER = Comparator.comparing(Seed::id);

    private static volatile Catalogue catalogue = new Catalogue(List.of(), Map.of(), Set.of());
    private static volatile Map<String, List<Seed>> seedsBySource = Map.of();
    private static volatile String status = "Preparing block catalogue...";
    private static Map<String, List<RegisteredItem>> registered = Map.of();
    private static Map<String, Map<String, CatalogueClassifier.Facts>> factsBySource = Map.of();
    private static boolean initialized;
    private static boolean started;
    private static boolean building;
    private static boolean refreshPending;
    private static boolean useSyncedTags;

    private BlockCatalogue() {
    }

    public static void initialize() {
        if (initialized) return;
        initialized = true;
        BlockColours.initialize();

        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            registered = collectRegisteredItems();
            started = true;
            refresh(client);
        });
        CommonLifecycleEvents.TAGS_LOADED.register((registries, clientSide) -> {
            if (!clientSide) return;
            MinecraftClient client = MinecraftClient.getInstance();
            client.execute(() -> {
                useSyncedTags = true;
                refresh(client);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            useSyncedTags = false;
            refresh(client);
        });
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new NameReloadListener());
    }

    public static List<CatalogueEntry> entries() {
        return catalogue.entries();
    }

    public static CatalogueEntry find(Identifier id) {
        return id == null ? null : catalogue.byId().get(id);
    }

    public static String status() {
        return status;
    }

    static Set<String> sourceIds() {
        return seedsBySource.keySet();
    }

    static List<Seed> seeds(String source) {
        return seedsBySource.getOrDefault(source, List.of());
    }

    static boolean hasActiveProfile(String source) {
        return source != null && catalogue.profileSources().contains(source);
    }

    private static Map<String, List<RegisteredItem>> collectRegisteredItems() {
        Map<String, List<RegisteredItem>> sources = new TreeMap<>();
        for (Item item : Registries.ITEM) {
            Identifier id = Registries.ITEM.getId(item);
            if (!CatalogueItems.includes(item, id)) continue;
            String shapeHint = item instanceof BlockItem blockItem
                    ? CatalogueClassifier.shapeHint(blockItem.getBlock()) : CatalogueClassifier.UNKNOWN;
            sources.computeIfAbsent(id.getNamespace(), namespace -> new ArrayList<>())
                    .add(new RegisteredItem(id, item, shapeHint));
        }
        return sources;
    }

    static void refresh(MinecraftClient client) {
        if (!started) return;
        if (building) {
            refreshPending = true;
            return;
        }
        building = true;
        refreshPending = false;

        Map<String, List<Seed>> sources = new LinkedHashMap<>();
        registered.forEach((namespace, items) -> sources.put(namespace, snapshot(items)));
        seedsBySource = Map.copyOf(sources);
        FamilyFinishes.Snapshot finishes = FamilyFinishes.capture(sources.values().stream()
            .flatMap(List::stream).map(Seed::id).toList());
        Map<String, Map<String, CatalogueClassifier.Facts>> previousFacts = factsBySource;
        CompletableFuture.supplyAsync(() -> build(sources, previousFacts, finishes, CatalogueProfiles.activeProfiles()))
            .whenComplete((result, error) ->
                client.execute(() -> {
                    building = false;
                    if (error == null && !refreshPending) {
                        catalogue = result.catalogue();
                        status = "";
                    } else if (error != null) {
                        LOGGER.error("Could not build the block catalogue", error);
                        status = "Block catalogue unavailable";
                    }
                    if (error == null) factsBySource = result.facts();
                    if (refreshPending) refresh(client);
                })
            );
    }

    private static List<Seed> snapshot(List<RegisteredItem> items) {
        List<Seed> seeds = new ArrayList<>(items.size());
        for (RegisteredItem registeredItem : items) {
            Item item = registeredItem.item();
            List<String> tags = useSyncedTags ? tags(item) : List.of();
            seeds.add(new Seed(registeredItem.id(), registeredItem.shapeHint(), item.getName().getString(), tags));
        }
        seeds.sort(ID_ORDER);
        return List.copyOf(seeds);
    }

    private static List<String> tags(Item item) {
        Stream<TagKey<Block>> blockTags = item instanceof BlockItem blockItem
                ? blockItem.getBlock().getRegistryEntry().streamTags() : Stream.empty();
        return Stream.concat(blockTags, item.getRegistryEntry().streamTags())
                .map(TagKey::id).map(Identifier::toString).distinct().sorted().toList();
    }

    private static BuildResult build(Map<String, List<Seed>> sources,
                                     Map<String, Map<String, CatalogueClassifier.Facts>> previousFacts,
                                     FamilyFinishes.Snapshot finishes,
                                     Map<String, CatalogueProfile> profiles) {
        Map<Identifier, CatalogueEntry> byId = new LinkedHashMap<>();
        Map<String, Map<String, CatalogueClassifier.Facts>> sourceFacts = new LinkedHashMap<>();

        sources.forEach((namespace, seeds) -> {
            Map<String, CatalogueClassifier.Facts> facts = previousFacts.get(namespace);
            if (facts == null) facts = CatalogueCache.facts(namespace, seeds);
            sourceFacts.put(namespace, facts);
            CatalogueProfile profile = profiles.get(namespace);
            for (Seed seed : seeds) {
                CatalogueProfile.Entry override = profile == null ? null : profile.entries().get(seed.id());
                CatalogueEntry entry = CatalogueClassifier.entry(seed.id(), facts.get(seed.id().getPath()),
                        seed.tags(), seed.name(), finishes.resolve(seed.id()), override, profile != null);
                byId.put(seed.id(), entry);
            }
        });
        FamilyDuplicates.mark(byId);
        return new BuildResult(new Catalogue(List.copyOf(byId.values()), Map.copyOf(byId), Set.copyOf(profiles.keySet())),
                sourceFacts);
    }

    record Seed(Identifier id, String shapeHint, String name, List<String> tags) {
    }

    private record RegisteredItem(Identifier id, Item item, String shapeHint) {
    }

    private record Catalogue(List<CatalogueEntry> entries, Map<Identifier, CatalogueEntry> byId, Set<String> profileSources) {
    }

    private record BuildResult(Catalogue catalogue, Map<String, Map<String, CatalogueClassifier.Facts>> facts) {
    }

    private static final class NameReloadListener implements SimpleSynchronousResourceReloadListener {
        @Override
        public Identifier getFabricId() {
            return new Identifier("lithotheca", "catalogue_names");
        }

        @Override
        public List<Identifier> getFabricDependencies() {
            return List.of(ResourceReloadListenerKeys.LANGUAGES);
        }

        @Override
        public void reload(ResourceManager manager) {
            MinecraftClient client = MinecraftClient.getInstance();
            client.execute(() -> refresh(client));
        }
    }
}
