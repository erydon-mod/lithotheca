package com.oliver.lithotheca.catalogue;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourceReloadListenerKeys;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.block.AbstractBannerBlock;
import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.VineBlock;
import net.minecraft.block.entity.BannerPatterns;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.color.item.ItemColorProvider;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.WeightedBakedModel;
import net.minecraft.client.texture.MissingSprite;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.SpriteIdentifier;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.EmptyBlockView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntUnaryOperator;

/** A client-thread index for the effective models and textures of the current resource pack stack. */
public final class BlockColours {
    private static final Logger LOGGER = LoggerFactory.getLogger("lithotheca");
    private static final long TICK_BUDGET_NS = 2_000_000;
    private static final Direction[] FACES = Direction.values();
    private static final int WHITE = 0xffffff;
    private static final Map<Identifier, Integer> masks = new HashMap<>();
    private static SpritePalette sprites = new SpritePalette();
    private static List<CatalogueEntry> indexing;
    private static int cursor;
    private static boolean floraPass;
    private static boolean complete;
    private static boolean modelsApplied;
    private static int revision;
    private static int failures;

    private BlockColours() {}

    static void initialize() {
        ClientTickEvents.END_CLIENT_TICK.register(BlockColours::tick);
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override public Identifier getFabricId() { return new Identifier("lithotheca", "block_colours"); }
            @Override public List<Identifier> getFabricDependencies() { return List.of(ResourceReloadListenerKeys.MODELS); }
            @Override public void reload(ResourceManager manager) {
                reset();
                modelsApplied = true;
            }
        });
    }

    private static void reset() {
        masks.clear();
        sprites = new SpritePalette();
        indexing = null;
        complete = false;
        failures = 0;
        revision++;
    }

    public static int mask(CatalogueEntry entry) {
        return masks.getOrDefault(entry.id(), 0);
    }

    public static int revision() {
        return revision;
    }

    public static boolean pending() {
        return !complete;
    }

    private static void tick(MinecraftClient client) {
        // Client ticks already run behind the initial loading screen. Sampling there would cache
        // every block's map colour before the model manager has installed its atlas and block cache.
        if (!modelsApplied || client.getOverlay() != null || client.getBakedModelManager().getMissingModel() == null) return;
        List<CatalogueEntry> entries = BlockCatalogue.entries();
        if (entries.isEmpty()) return;
        if (indexing != entries) {
            indexing = entries;
            cursor = 0;
            floraPass = true;
            // Tag, language and profile refreshes do not change the registered items or rebake models.
            complete = masks.size() == entries.size();
        }
        if (complete) return;
        long deadline = System.nanoTime() + TICK_BUDGET_NS;
        boolean changed = false;
        do {
            CatalogueEntry entry = entries.get(cursor++);
            if (!masks.containsKey(entry.id())) {
                Item item = Registries.ITEM.get(entry.id());
                boolean flora = isFlora(entry, item);
                if (!floraPass || flora) {
                    masks.put(entry.id(), readMask(client, entry.id(), item, flora));
                    changed = true;
                }
            }
            if (cursor == entries.size()) {
                cursor = 0;
                if (!floraPass || masks.size() == entries.size()) {
                    complete = true;
                    sprites = new SpritePalette(); // only the small per-item masks are needed from now on
                    revision++;
                    return;
                }
                floraPass = false;
            }
        } while (System.nanoTime() < deadline);
        if (changed) revision++;
    }

    private static boolean isFlora(CatalogueEntry entry, Item item) {
        if (CatalogueEntry.CONQUEST_PLANTS_CATEGORY.equals(entry.style()) || BotanikosCatalogue.isGardenPlant(entry.id())) return true;
        return item instanceof BlockItem bi && (bi.getBlock() instanceof PlantBlock
                || bi.getBlock() instanceof LeavesBlock || bi.getBlock() instanceof VineBlock);
    }

    private static int readMask(MinecraftClient client, Identifier id, Item item, boolean flora) {
        ColourSamples samples = new ColourSamples();
        BlockState state = item instanceof BlockItem bi ? bi.getBlock().getDefaultState() : null;
        BakedModel blockModel = null;
        try {
            if (state != null) {
                blockModel = client.getBlockRenderManager().getModel(state);
                blockSurface(client, state, blockModel, samples);
                if (flora) {
                    BlockState mature = matureState(state);
                    if (mature != state) blockSurface(client, mature, client.getBlockRenderManager().getModel(mature), samples);
                    if (mature.contains(Properties.DOUBLE_BLOCK_HALF)) {
                        BlockState upper = mature.with(Properties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
                        if (upper != mature) blockSurface(client, upper, client.getBlockRenderManager().getModel(upper), samples);
                    }
                }
            }
        } catch (RuntimeException error) {
            reportModelError(id, error);
        }
        // Dynamic renderers may supply no ordinary quads, but still have a useful inventory model.
        if (samples.isEmpty()) {
            try {
                ItemStack stack = item.getDefaultStack();
                BakedModel model = client.getItemRenderer().getModel(stack, null, null, 0);
                ItemColorProvider provider = ColorProviderRegistry.ITEM.get(item);
                addModel(model, null, index -> provider == null ? WHITE : provider.getColor(stack, index), samples);
                if (samples.isEmpty() && id.getNamespace().equals("minecraft") && state != null) {
                    addVanillaEntity(state, SpriteIdentifier::getSprite, samples);
                }
                if (samples.isEmpty()) addParticle(model, samples);
                if (samples.isEmpty() && blockModel != null) addParticle(blockModel, samples);
            } catch (RuntimeException error) {
                reportModelError(id, error);
            }
        }
        if (samples.isEmpty() && state != null) {
            try {
                MapColor colour = state.getMapColor(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
                if (colour != MapColor.CLEAR) samples.add(0xff000000 | colour.color);
            } catch (RuntimeException error) {
                reportModelError(id, error);
            }
        }
        return samples.mask(id.toString(), flora);
    }

    private static void reportModelError(Identifier id, RuntimeException error) {
        // A modded model/colour provider can require a live render context. Keep indexing the rest.
        if (failures++ < 3) LOGGER.warn("Could not read one colour source for {}", id, error);
    }

    private static BlockState matureState(BlockState state) {
        if (state.contains(Properties.BERRIES)) return state.with(Properties.BERRIES, true);
        Property<?> age = state.getBlock().getStateManager().getProperty("age");
        if (age instanceof IntProperty years) return state.with(years, Collections.max(years.getValues()));
        return state;
    }

    private static void blockSurface(MinecraftClient client, BlockState state, BakedModel model, ColourSamples samples) {
        // Vanilla and Conquest both supply a stable inventory/default biome tint for a null view and position.
        addModel(model, state, index -> client.getBlockColors().getColor(state, null, null, index), samples);
    }

    private static void addParticle(BakedModel model, ColourSamples samples) {
        Sprite sprite = model.getParticleSprite();
        if (usable(sprite)) samples.merge(sprites.colours(sprite, WHITE, SpritePalette.WHOLE));
    }

    static void addVanillaEntity(BlockState state, Function<SpriteIdentifier, Sprite> lookup, ColourSamples samples) {
        // Their ordinary block/item models only expose the particle (often uncoloured oak).
        SpriteIdentifier texture;
        int tint = WHITE;
        if (state.getBlock() instanceof BedBlock bed) {
            texture = TexturedRenderLayers.BED_TEXTURES[bed.getColor().getId()];
        } else if (state.getBlock() instanceof ShulkerBoxBlock box) {
            texture = box.getColor() == null ? TexturedRenderLayers.SHULKER_TEXTURE_ID
                    : TexturedRenderLayers.COLORED_SHULKER_BOXES_TEXTURES.get(box.getColor().getId());
        } else if (state.getBlock() instanceof AbstractBannerBlock banner) {
            texture = TexturedRenderLayers.getBannerPatternTextureId(BannerPatterns.BASE);
            float[] dye = banner.getColor().getColorComponents();
            tint = Math.round(255 * dye[0]) << 16 | Math.round(255 * dye[1]) << 8 | Math.round(255 * dye[2]);
        } else {
            return;
        }
        Sprite sprite = lookup.apply(texture);
        if (usable(sprite)) samples.merge(sprites.colours(sprite, tint, SpritePalette.WHOLE));
    }

    static void addModel(BakedModel model, BlockState state, IntUnaryOperator tint, ColourSamples samples) {
        Map<Surface, Long> surfaces = new HashMap<>();
        Random random = Random.create(42L);
        collectVariant(model, state, random, 42L, surfaces);
        if (model instanceof WeightedBakedModel) collectVariant(model, state, random, 17L, surfaces);
        for (var surface : surfaces.entrySet()) {
            int index = surface.getKey().colourIndex();
            int rgb = index < 0 ? WHITE : tint.applyAsInt(index) & WHITE;
            samples.merge(sprites.colours(surface.getKey().sprite(), rgb, surface.getValue()));
        }
    }

    private static void collectVariant(BakedModel model, BlockState state, Random random, long seed, Map<Surface, Long> surfaces) {
        // Match Minecraft's fixed seed for all seven calls so a weighted model stays coherent.
        random.setSeed(seed);
        addQuads(model.getQuads(state, null, random), surfaces);
        for (Direction face : FACES) {
            random.setSeed(seed);
            addQuads(model.getQuads(state, face, random), surfaces);
        }
    }

    private static void addQuads(List<BakedQuad> quads, Map<Surface, Long> surfaces) {
        for (BakedQuad quad : quads) {
            Sprite sprite = quad.getSprite();
            if (!usable(sprite)) continue;
            Surface surface = new Surface(sprite, quad.getColorIndex());
            long used = surfaces.getOrDefault(surface, 0L);
            if (used != SpritePalette.WHOLE) surfaces.put(surface, used | SpritePalette.region(quad));
        }
    }

    private static boolean usable(Sprite sprite) {
        return sprite != null && !MissingSprite.getMissingSpriteId().equals(sprite.getContents().getId());
    }

    private record Surface(Sprite sprite, int colourIndex) {}
}
