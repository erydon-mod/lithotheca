package com.oliver.lithotheca.client.screen;

import com.oliver.lithotheca.catalogue.BlockCatalogue;
import com.oliver.lithotheca.catalogue.BlockColour;
import com.oliver.lithotheca.catalogue.BlockColours;
import com.oliver.lithotheca.catalogue.BotanikosCatalogue;
import com.oliver.lithotheca.catalogue.CatalogueEntry;
import com.oliver.lithotheca.catalogue.CatalogueItems;
import com.oliver.lithotheca.catalogue.CatalogueOrder;
import com.oliver.lithotheca.catalogue.CatalogueProfiles;
import com.oliver.lithotheca.catalogue.CollectionParts;
import com.oliver.lithotheca.catalogue.DesignParts;
import com.oliver.lithotheca.catalogue.FamilyMatchOrder;
import com.oliver.lithotheca.catalogue.FamilyTextureMatch;
import com.oliver.lithotheca.catalogue.RelatedBlocks;
import com.oliver.lithotheca.client.AxiomCompat;
import com.oliver.lithotheca.client.ClientRack;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BlockState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.ToIntFunction;

public final class LithothecaScreen extends Screen {
    private static final int NORMAL_SLOTS = 9;
    private static final int SLOT_RIM = 3;
    private static final int SCROLLBAR_WIDTH = 10;
    private static final int MENU_ROW = 16;
    private static final int CATEGORY_MENU_ROW = 14;
    private static final int MENU_SEARCH_HEIGHT = 20;
    private static final int BUTTON_HEIGHT = 16;
    private static final int CLEAR_FILTER_WIDTH = 16;
    private static final int NAV_GAP = 8;
    private static final int DONE_WIDTH = 48;
    private static final int PROFILES_WIDTH = 65;
    private static final String CONQUEST = "conquest";
    private static final String MATCHING_MATERIALS = "$matching_materials";
    private static final String ENTASIS_SHAPE = "Entasis Column";
    private static final List<String> FAMILY_SOURCES = List.of("erydon", "themelios", "erydon_themelios", "daedalon", BotanikosCatalogue.SOURCE);
    private static final Set<String> BUILT_IN = Set.of("erydon", "themelios", "daedalon", BotanikosCatalogue.SOURCE, "minecraft", CONQUEST);
    private static final List<String> SURFACE_FINISHES = List.of("honed", "polished", "ganosis", "");

    private enum Mode { MATCH, NEARBY, BROWSE, HOTBAR }
    private enum Pivot { SHAPES, TEXTURES }
    private enum Facet {
        CATEGORY, MATERIAL, TEXTURE, SHAPE, COLOUR, SOURCE;

        String singleValue(CatalogueEntry entry) {
            return switch (this) {
                case CATEGORY -> entry.style();
                case MATERIAL -> entry.material();
                case TEXTURE -> entry.texture();
                case SHAPE -> entry.shape();
                case SOURCE -> entry.source();
                case COLOUR -> throw new IllegalStateException("Blocks can have several colours");
            };
        }
    }

    private static final List<Facet> GENERAL_FACETS = List.of(Facet.MATERIAL, Facet.TEXTURE, Facet.SHAPE, Facet.COLOUR, Facet.SOURCE);
    private static final List<Facet> PROFILE_FACETS = List.of(Facet.CATEGORY, Facet.MATERIAL, Facet.TEXTURE, Facet.COLOUR, Facet.SOURCE);
    private static final List<Facet> GARDEN_FACETS = List.of(Facet.MATERIAL, Facet.SHAPE, Facet.COLOUR, Facet.SOURCE);

    private final Screen parent;
    private final Map<Facet, String> filters = new EnumMap<>(Facet.class);
    private final Set<Facet> automaticFilters = EnumSet.noneOf(Facet.class);
    private final Map<Facet, Set<Identifier>> matchingParts = new EnumMap<>(Facet.class);
    private final Map<Facet, LithothecaTheme.Button> filterButtons = new EnumMap<>(Facet.class);
    private final Map<Facet, ButtonWidget> clearFilterButtons = new EnumMap<>(Facet.class);
    private final Map<Mode, LithothecaTheme.Button> modeButtons = new EnumMap<>(Mode.class);
    private final Map<Pivot, LithothecaTheme.Button> pivotButtons = new EnumMap<>(Pivot.class);
    private final Map<Identifier, ItemStack> icons = new LinkedHashMap<>(128, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Identifier, ItemStack> eldest) {
            return size() > 256;
        }
    };

    private LithothecaTheme theme;
    private TextFieldWidget search;
    private TextFieldWidget facetSearch;
    private LithothecaTheme.Button duplicatesButton;
    private Mode mode = Mode.BROWSE;
    private Pivot pivot = Pivot.SHAPES;
    private Facet openFacet;
    private List<String> menuOptions = List.of();
    private List<String> menuValues = List.of();
    private int menuFirst;
    private int menuSelected;
    private boolean menuPointerDown;
    private boolean menuScrollbarDragging;
    private List<CatalogueEntry> catalogue = List.of();
    private Set<Identifier> nearbyIds;
    private List<CatalogueEntry> nearby = List.of();
    private int hotbarMatchSlot = -1;
    private Identifier hotbarReferenceId;
    private CatalogueEntry hotbarReference;
    private List<CatalogueEntry> results = List.of();
    private Identifier targetId;
    private CatalogueEntry target;
    private CollectionParts.PlacedPart placedPart = CollectionParts.PlacedPart.NONE;
    private ToIntFunction<CatalogueEntry> inferredScore;
    private FamilyTextureMatch textureMatch;
    private boolean defaultStatueShape;
    private BlockPos targetPosition;
    private CatalogueEntry preview;
    private boolean cursorPress;
    private int pressedSlot = -1;
    private boolean dragging;
    private double pressX, pressY;
    private double scrollbarGrab = -1;
    private boolean captured;
    private boolean choseMode;
    private boolean hideDuplicates = true;
    private String query = "";
    private Text baseTextureLabel = tr("base_finish");
    private int searchDelay;
    private int colourRevision;
    private int colourRefreshDelay;
    private int resultRow;
    private int keyboardResult;
    private int keyboardSlot;
    private Header header;
    private int panelLeft, panelTop, panelWidth, panelHeight, contentLeft, contentWidth;
    private int navY, searchY, searchWidth, filterY, gridTop, rackY, previewX;
    private int resultCell, rackCell;
    private int gridColumns, rackColumns, extraSlots;

    public LithothecaScreen(Screen parent) {
        super(tr("title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        theme = new LithothecaTheme(client);
        if (!captured) {
            captured = true;
            catalogue = BlockCatalogue.entries();
            captureTarget();
            if (target != null) setMode(Mode.MATCH);
            ClientRack.refresh();
        }
        layout();
        closeFacet();
        filterButtons.clear();
        clearFilterButtons.clear();
        modeButtons.clear();
        pivotButtons.clear();
        scrollbarGrab = -1;
        menuPointerDown = false;
        cursorPress = false;
        pressedSlot = -1;
        dragging = false;
        header = Header.layout(contentLeft, contentWidth);
        addDrawableChild(theme.new Button(textRenderer, header.doneLeft(), panelTop + 11,
                DONE_WIDTH, BUTTON_HEIGHT, Text.translatable("gui.done"), button -> close())).setHelp(tr("hint.done"));
        Text profiles = tr("profiles.title");
        var profilesButton = addDrawableChild(theme.new Button(textRenderer,
                header.profilesLeft(), panelTop + 11,
                PROFILES_WIDTH, BUTTON_HEIGHT, profiles, button -> {
                    if (client != null) client.setScreen(new LithothecaProfilesScreen(this, filters.get(Facet.SOURCE)));
                }));
        profilesButton.setHelp(tr("hint.profiles"));

        int pivotLeft = contentLeft + searchWidth + NAV_GAP;
        int pivotWidth = contentWidth - searchWidth - NAV_GAP;
        for (Mode value : Mode.values()) {
            modeButtons.put(value, addControl(contentLeft, contentWidth, value.ordinal(), Mode.values().length,
                    navY, modeLabel(value), () -> {
                        choseMode = true;
                        setMode(value);
                    }));
        }
        for (Pivot value : Pivot.values()) {
            pivotButtons.put(value, addControl(pivotLeft, pivotWidth, value.ordinal(), Pivot.values().length,
                    searchY, tr(value), () -> setPivot(value)));
        }
        search = new TextFieldWidget(textRenderer, contentLeft + 5, searchY + 4,
                searchWidth - 10, BUTTON_HEIGHT - 5, tr("search"));
        search.setDrawsBackground(false);
        search.setEditableColor(LithothecaTheme.CONTROL_TEXT);
        search.setPlaceholder(tr("search"));
        search.setTooltip(Tooltip.of(tr("hint.search")));
        search.setTooltipDelay(500);
        search.setMaxLength(120);
        search.setText(query);
        search.setChangedListener(value -> {
            if (!value.equals(query)) preview = null;
            query = value;
            searchDelay = 2;
        });
        addDrawableChild(search);
        facetSearch = new TextFieldWidget(textRenderer, 0, 0, 1, 12, tr("find_filter"));
        facetSearch.setDrawsBackground(false);
        facetSearch.setEditableColor(LithothecaTheme.CONTROL_TEXT);
        facetSearch.setPlaceholder(tr("find_filter"));
        facetSearch.setTooltip(Tooltip.of(tr("hint.find_filter")));
        facetSearch.setTooltipDelay(500);
        facetSearch.setMaxLength(80);
        facetSearch.setVisible(false);
        facetSearch.setChangedListener(this::filterMenuValues);
        addSelectableChild(facetSearch);
        duplicatesButton = addDrawableChild(theme.new Button(textRenderer, header.duplicatesLeft(), panelTop + 11,
                header.duplicatesWidth(), BUTTON_HEIGHT, Text.empty(), button -> {
                    hideDuplicates = !hideDuplicates;
                    updateControls();
                    rebuildResults();
                }));

        for (Facet facet : Facet.values()) {
            LithothecaTheme.Button filter = addDrawableChild(theme.new Button(textRenderer, contentLeft, filterY,
                    1, BUTTON_HEIGHT, facetLabel(facet), button -> toggleFacet(facet)));
            filterButtons.put(facet, filter);
            clearFilterButtons.put(facet, addClearFilterButton(facet, contentLeft));
        }
        updateControls();
        rebuildResults();
    }

    private LithothecaTheme.Button addControl(int left, int width, int index, int count, int y, Text label, Runnable pressedAction) {
        int columnWidth = (width + 3) / count;
        int x = left + index * columnWidth;
        int buttonWidth = index == count - 1 ? width - index * columnWidth : columnWidth - 3;
        return addDrawableChild(theme.new Button(textRenderer, x, y, buttonWidth, BUTTON_HEIGHT, label, button -> pressedAction.run()));
    }

    private ButtonWidget addClearFilterButton(Facet facet, int x) {
        Text label = tr("clear_filter", facetLabel(facet));
        ButtonWidget clear = new ButtonWidget(x, filterY, CLEAR_FILTER_WIDTH, BUTTON_HEIGHT, label,
                button -> clearFilter(facet), text -> text.get()) {
            @Override
            protected void renderButton(DrawContext draw, int mouseX, int mouseY, float delta) {
                theme.control(draw, getX(), getY(), width, height, hovered || isFocused(), false, active);
                int color = active ? LithothecaTheme.CONTROL_TEXT : 0xffa99c85;
                int left = getX() + (width - 5) / 2;
                int top = getY() + (height - 5) / 2;
                for (int offset = 0; offset < 5; offset++) {
                    draw.fill(left + offset, top + offset, left + offset + 1, top + offset + 1, color);
                    draw.fill(left + 4 - offset, top + offset, left + 5 - offset, top + offset + 1, color);
                }
            }
        };
        clear.setTooltip(Tooltip.of(label));
        return addDrawableChild(clear);
    }

    private void clearFilter(Facet facet) {
        automaticFilters.remove(facet);
        matchingParts.remove(facet);
        if (facet == Facet.SHAPE) defaultStatueShape = false;
        if (facet == Facet.SOURCE) changeSource("");
        else filters.remove(facet);
        closeFacet();
        updateControls();
        rebuildResults();
    }

    record Header(int logoLeft, int logoWidth, int profilesLeft, int duplicatesLeft, int duplicatesWidth, int doneLeft) {
        static Header layout(int contentLeft, int contentWidth) {
            int duplicates = Math.min(112, Math.max(70, contentWidth - 142));
            int free = contentWidth - DONE_WIDTH - PROFILES_WIDTH - duplicates;
            // Keep all control widths. Borrow up to eight pixels from each 13px panel inset
            // when the 256 x 80 plaque cannot reach its full height in the 24px header.
            int plaque = 24 * 256 / 80;
            int extra = MathHelper.clamp((plaque + 3 * 4 - free + 1) / 2, 0, 8);
            int gap = MathHelper.clamp((free + extra * 2 - plaque) / 3, 2, 4);
            int doneLeft = contentLeft + contentWidth + extra - DONE_WIDTH;
            int duplicatesLeft = doneLeft - gap - duplicates;
            int profilesLeft = duplicatesLeft - gap - PROFILES_WIDTH;
            int logoLeft = contentLeft - extra;
            return new Header(logoLeft, profilesLeft - gap - logoLeft, profilesLeft,
                    duplicatesLeft, duplicates, doneLeft);
        }
    }

    private static Text modeLabel(Mode value) {
        return value == Mode.HOTBAR ? tr("hotbar_mode") : tr(value);
    }

    private void layout() {
        panelWidth = Math.min(width - 24, 520);
        panelHeight = Math.min(height - 16, 284);
        panelLeft = (width - panelWidth) / 2;
        panelTop = (height - panelHeight) / 2;
        contentLeft = panelLeft + 13;
        contentWidth = panelWidth - 26;
        navY = panelTop + 32;
        searchY = panelTop + 50;
        filterY = panelTop + 68;
        int pivotWidth = Math.min(150, contentWidth / 2);
        searchWidth = contentWidth - pivotWidth - NAV_GAP;
        gridTop = panelTop + 97;
        resultCell = panelHeight < 250 ? 23 : 26;
        rackCell = contentWidth < 280 ? 19 : 20;
        int availableGridWidth = contentWidth - Math.min(contentWidth / 3, 144) - SCROLLBAR_WIDTH - 10;
        gridColumns = Math.max(1, availableGridWidth / resultCell);
        previewX = scrollbarX() + SCROLLBAR_WIDTH + 7;
        layoutRack();
    }

    private void layoutRack() {
        extraSlots = ClientRack.capacity();
        rackColumns = Math.max(1, Math.min(totalSlots(), contentWidth / rackCell));
        rackY = panelBottom() - 28 - rackRows() * rackCell;
        keyboardSlot = Math.min(keyboardSlot, totalSlots() - 1);
        resultRow = Math.min(resultRow, maxResultRow());
    }

    private int panelBottom() {
        return panelTop + panelHeight;
    }

    private int rackRows() {
        return (totalSlots() + rackColumns - 1) / rackColumns;
    }

    private int totalSlots() {
        return NORMAL_SLOTS + extraSlots;
    }

    private int visibleRows() {
        return Math.max(0, (rackY - gridTop - 13) / resultCell);
    }

    private void captureTarget() {
        if (client == null || client.world == null || !(client.crosshairTarget instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return;
        targetPosition = hit.getBlockPos().toImmutable();
        BlockState state = client.world.getBlockState(targetPosition);
        ItemStack picked = state.getBlock().getPickStack(client.world, targetPosition, state);
        if (!picked.isEmpty()) {
            targetId = Registries.ITEM.getId(picked.getItem());
            placedPart = CollectionParts.placedPart(targetId, state, client.world, targetPosition);
            target = BlockCatalogue.find(targetId);
        }
    }

    private void captureNearby() {
        nearbyIds = new LinkedHashSet<>();
        if (client == null || client.world == null || client.player == null) return;
        BlockPos center = targetPosition == null ? client.player.getBlockPos() : targetPosition;
        for (BlockPos pos : BlockPos.iterate(center.add(-4, -2, -4), center.add(4, 2, 4))) {
            if (!client.world.isChunkLoaded(pos)) continue;
            BlockState state = client.world.getBlockState(pos);
            if (!state.isAir()) nearbyIds.add(Registries.ITEM.getId(state.getBlock().asItem()));
        }
        resolveNearby();
    }

    private void resolveNearby() {
        if (nearbyIds == null) return;
        List<CatalogueEntry> resolved = new ArrayList<>();
        for (Identifier id : nearbyIds) {
            CatalogueEntry entry = BlockCatalogue.find(id);
            if (entry != null) resolved.add(entry);
        }
        nearby = resolved;
    }

    private void setMode(Mode value) {
        mode = value;
        if (mode == Mode.HOTBAR) rememberEquippedBlock();
        if (mode == Mode.NEARBY && nearbyIds == null) captureNearby();
        resetMatchFilters();
    }

    private CatalogueEntry matchReference() {
        return switch (mode) {
            case MATCH -> target;
            case HOTBAR -> hotbarReference;
            default -> null;
        };
    }

    private void resetMatchFilters() {
        filters.clear();
        automaticFilters.clear();
        refreshInferredScore();
        textureMatch = null;
        defaultStatueShape = false;
        CatalogueEntry reference = matchReference();
        if (reference != null) {
            if (!inferredMatch()) {
                if (hasCatalogueFilters(reference.source())) {
                    filters.put(Facet.SOURCE, reference.source());
                    if (conquestFilters() && reference.style().equals(CatalogueEntry.CONQUEST_PLANTS_CATEGORY)) {
                        filters.put(Facet.CATEGORY, CatalogueEntry.CONQUEST_PLANTS_CATEGORY);
                    }
                }
                applyMatchFilters(reference);
            }
            preview = reference;
        }
        refreshMatchingParts();
        if (search != null) {
            updateControls();
            rebuildResults();
        }
    }

    private void setPivot(Pivot value) {
        if (pivot == value) {
            if (profileFilters() && !botanikosFilters() && value == Pivot.TEXTURES && filters.containsKey(Facet.SHAPE)) clearFilter(Facet.SHAPE);
            return;
        }
        pivot = value;
        refreshInferredScore();
        CatalogueEntry reference = mode == Mode.MATCH || mode == Mode.HOTBAR ? matchReference() : preview;
        preview = reference;
        textureMatch = null;
        defaultStatueShape = false;
        if (!inferredMatch()) {
            Facet explored = value == Pivot.SHAPES ? Facet.SHAPE : botanikosFilters() ? Facet.MATERIAL : Facet.TEXTURE;
            filters.remove(explored);
            automaticFilters.remove(explored);
            filters.remove(Facet.MATERIAL, MATCHING_MATERIALS);
            if (reference != null && inFilterProfile(reference)) applyMatchFilters(reference);
        }
        refreshMatchingParts();
        updateControls();
        rebuildResults();
    }

    private void applyMatchFilters(CatalogueEntry entry) {
        if (botanikosFilters()) {
            Facet fixed = pivot == Pivot.SHAPES ? Facet.MATERIAL : Facet.SHAPE;
            String value = fixed.singleValue(entry);
            if (!value.equals("Unclassified")) setDefaultFilter(fixed, value);
            return;
        }
        Facet fixed = pivot == Pivot.TEXTURES ? Facet.SHAPE : Facet.TEXTURE;
        textureMatch = pivot == Pivot.TEXTURES && !profileFilters() ? FamilyTextureMatch.forEntry(entry) : null;
        defaultStatueShape = fixed == Facet.SHAPE && entry.source().equals("daedalon") && entry.shape().equals("Statue");
        String value = fixed == Facet.SHAPE && hasEntasisShape(entry) ? ENTASIS_SHAPE : fixed.singleValue(entry);
        if (!profileFilters() || !value.equals("Unclassified")) setDefaultFilter(fixed, value);
        else filters.remove(fixed);
        if (textureMatch != null) {
            filters.put(Facet.MATERIAL, MATCHING_MATERIALS);
        } else if (!profileFilters() || !entry.material().equals("Unclassified")) {
            setDefaultFilter(Facet.MATERIAL, entry.material());
        } else {
            filters.remove(Facet.MATERIAL);
            if (!filters.containsKey(Facet.CATEGORY)) setDefaultFilter(Facet.CATEGORY, entry.style());
        }
    }

    private void setDefaultFilter(Facet facet, String value) {
        filters.put(facet, value);
        automaticFilters.add(facet);
    }

    private void refreshMatchingParts() {
        matchingParts.clear();
        CatalogueEntry reference = matchReference();
        if (reference == null || pivot != Pivot.SHAPES
                || !reference.source().equals(filters.get(Facet.SOURCE)) || !profileFilters() || botanikosFilters()) return;
        // Authored sets can span two profile categories or materials. Only broaden an automatic
        // suggestion, for the specific registered partner IDs. Choosing the value makes it strict.
        for (CatalogueEntry entry : DesignParts.companions(reference, catalogue)) {
            for (Facet facet : automaticFilters) {
                String value = filters.get(facet);
                if (value != null && !value.equals(facet.singleValue(entry))) {
                    matchingParts.computeIfAbsent(facet, ignored -> new HashSet<>()).add(entry.id());
                }
            }
        }
    }

    private boolean conquestFilters() {
        return CONQUEST.equals(filters.get(Facet.SOURCE));
    }

    private static boolean hasCatalogueFilters(String source) {
        return source != null && (CONQUEST.equals(source) || BotanikosCatalogue.SOURCE.equals(source) || CatalogueProfiles.activeProfile(source));
    }

    private boolean botanikosFilters() {
        return BotanikosCatalogue.SOURCE.equals(filters.get(Facet.SOURCE)) && !CatalogueProfiles.activeProfile(BotanikosCatalogue.SOURCE);
    }

    private boolean profileFilters() {
        return hasCatalogueFilters(filters.get(Facet.SOURCE));
    }

    private boolean conquestPlantFilters() {
        return conquestFilters() && CatalogueEntry.CONQUEST_PLANTS_CATEGORY.equals(filters.get(Facet.CATEGORY));
    }

    private boolean inFilterProfile(CatalogueEntry entry) {
        return profileFilters() ? entry.source().equals(filters.get(Facet.SOURCE)) : !entry.source().equals(CONQUEST);
    }

    private Text facetLabel(Facet facet) {
        if (botanikosFilters()) {
            if (facet == Facet.MATERIAL) return tr("botanikos.species");
            if (facet == Facet.SHAPE) return tr("conquest.form");
        }
        if (conquestFilters()) {
            if (facet == Facet.MATERIAL && conquestPlantFilters()) return tr("conquest.plant_group");
            if (facet == Facet.TEXTURE) return tr(conquestPlantFilters() ? "conquest.plant_condition" : "conquest.finish");
        }
        if (profileFilters() && facet == Facet.TEXTURE) return tr("conquest.finish");
        return tr(facet);
    }

    private void updateControls() {
        for (var entry : modeButtons.entrySet()) {
            LithothecaTheme.Button button = entry.getValue();
            button.active = entry.getKey() != Mode.MATCH || target != null;
            button.selected = entry.getKey() == mode;
            button.setHelp(switch (entry.getKey()) {
                case MATCH -> target == null ? tr("no_target") : tr("hint.match", icon(target).getName());
                case NEARBY -> tr("hint.nearby");
                case BROWSE -> tr("hint.browse");
                case HOTBAR -> tr("hotbar_match_hint");
            });
        }
        for (var entry : pivotButtons.entrySet()) {
            entry.getValue().selected = entry.getKey() == pivot;
            Text label = pivotLabel(entry.getKey());
            if (profileFilters() && !botanikosFilters() && entry.getKey() == Pivot.TEXTURES && pivot == Pivot.TEXTURES
                    && filters.containsKey(Facet.SHAPE)) {
                label = tr("facet_value", label, displayFacetValue(Facet.SHAPE, filters.get(Facet.SHAPE)));
                entry.getValue().setMessage(label);
                entry.getValue().setTooltip(Tooltip.of(tr("release_form", label)));
            } else {
                entry.getValue().setMessage(label);
                entry.getValue().setHelp(pivotHelp(entry.getKey()));
            }
        }
        updateFilterControls();
        Text duplicateLabel = tr(hideDuplicates ? "hide_duplicates_on" : "hide_duplicates_off");
        duplicatesButton.setMessage(duplicateLabel);
        duplicatesButton.selected = hideDuplicates;
        duplicatesButton.setHelp(tr(hideDuplicates ? "hint.show_duplicates" : "hint.hide_duplicates"));
    }

    private Text pivotHelp(Pivot value) {
        if (botanikosFilters()) return tr(value == Pivot.SHAPES ? "hint.forms" : "hint.species");
        if (value == Pivot.SHAPES) return tr("hint.shapes");
        if (conquestPlantFilters()) return tr("hint.conditions");
        return tr(profileFilters() ? "hint.finishes" : "hint.textures");
    }

    private Text pivotLabel(Pivot value) {
        if (!profileFilters()) return tr(value);
        if (value == Pivot.SHAPES) return tr("conquest.forms");
        if (botanikosFilters()) return tr("botanikos.species");
        return tr(conquestPlantFilters() ? "conquest.plant_conditions" : "conquest.finishes");
    }

    private void updateFilterControls() {
        List<Facet> visibleFacets = botanikosFilters() ? GARDEN_FACETS : profileFilters() ? PROFILE_FACETS : GENERAL_FACETS;
        int columnWidth = (contentWidth + 3) / visibleFacets.size();
        for (var entry : filterButtons.entrySet()) {
            Facet facet = entry.getKey();
            LithothecaTheme.Button button = entry.getValue();
            ButtonWidget clear = clearFilterButtons.get(facet);
            int index = visibleFacets.indexOf(facet);
            button.active = button.visible = index >= 0;
            clear.visible = button.visible;
            clear.active = clear.visible && filters.containsKey(facet);
            if (index < 0) continue;
            int right = index == visibleFacets.size() - 1 ? contentLeft + contentWidth
                    : contentLeft + (index + 1) * columnWidth - 3;
            button.setX(contentLeft + index * columnWidth);
            clear.setX(right - CLEAR_FILTER_WIDTH);
            button.setWidth(Math.max(1, clear.getX() - button.getX() - 2));
            button.selected = filters.containsKey(facet);
            Text name = facetLabel(facet);
            Text label = filters.containsKey(facet)
                    ? tr("facet_value", name, displayFacetValue(facet, filters.get(facet)))
                    : name;
            if (matchingParts.containsKey(facet)) label = tr("with_parts", label);
            button.setMessage(label);
            if (facet == Facet.MATERIAL && textureMatch != null && MATCHING_MATERIALS.equals(filters.get(facet))) {
                button.setHelp(tr("matching_materials_hint", textureMatch.reference().material()));
            } else if (matchingParts.containsKey(facet)) {
                button.setHelp(tr("hint.parts"));
            } else {
                button.setHelp(facet == Facet.COLOUR ? tr("hint.colour") : tr("hint.filter", tr("all")));
            }
            Text clearLabel = tr("clear_filter", name);
            clear.setMessage(clearLabel);
            clear.setTooltip(Tooltip.of(clearLabel));
        }
    }

    private void rebuildResults() {
        searchDelay = 0;
        resultRow = 0;
        keyboardResult = 0;
        String[] terms = searchTerms();
        refreshBaseTextureLabel(terms);
        List<CatalogueEntry> matching = new ArrayList<>();
        boolean matchingMaterials = MATCHING_MATERIALS.equals(filters.get(Facet.MATERIAL)) && textureMatch != null;
        CatalogueEntry reference = matchingMaterials ? textureMatch.reference() : matchReference();
        if (reference != null && hiddenDuplicate(reference)) {
            CatalogueEntry representative = BlockCatalogue.find(new Identifier(reference.duplicateGroup()));
            if (representative != null) reference = representative;
        }
        Map<Identifier, Integer> inferredRanks = inferredScore == null ? Map.of() : new LinkedHashMap<>();
        for (CatalogueEntry entry : candidates()) {
            if (!matchesFilters(entry) || !matchesTerms(entry, terms)) continue;
            if (hiddenDuplicate(entry)) continue;
            if (inferredScore != null) {
                int score = inferredScore.applyAsInt(entry);
                if (score <= 0) continue;
                inferredRanks.put(entry.id(), score);
            }
            matching.add(entry);
        }
        ToIntFunction<CatalogueEntry> score = null;
        if (inferredScore != null) score = entry -> inferredRanks.get(entry.id());
        else if (reference != null && FamilyMatchOrder.supports(reference)) {
            score = FamilyMatchOrder.scorer(reference, pivot == Pivot.TEXTURES,
                    mode == Mode.MATCH ? placedPart : CollectionParts.PlacedPart.NONE);
        }
        CatalogueOrder.sort(matching, reference, query, score);
        if (matchingMaterials && query.isBlank()) {
            matching.sort(Comparator.comparingInt(textureMatch::materialTier));
        }
        results = matching;
        if (preview == null || !results.contains(preview)) preview = results.isEmpty() ? null : results.get(0);
        if (preview != null) keyboardResult = results.indexOf(preview);
        scrollToResult(keyboardResult);
    }

    private boolean inferredMatch() {
        return inferredScore != null;
    }

    private void refreshInferredScore() {
        CatalogueEntry reference = matchReference();
        inferredScore = reference != null && reference.inferred() ? RelatedBlocks.scorer(reference, pivot == Pivot.TEXTURES) : null;
    }

    private List<CatalogueEntry> candidates() {
        return switch (mode) {
            case NEARBY -> nearby;
            case HOTBAR -> hotbarReference == null ? List.of() : catalogue;
            case MATCH, BROWSE -> catalogue;
        };
    }

    private void chooseHotbarReference(int slot) {
        Identifier previous = hotbarReferenceId;
        if (rememberHotbarBlock(slot) && !hotbarReferenceId.equals(previous)) resetMatchFilters();
    }

    private boolean rememberEquippedBlock() {
        return hotbarReferenceId == null && client != null && !AxiomCompat.builderSlotActive()
                && rememberHotbarBlock(ClientRack.selected());
    }

    private boolean rememberHotbarBlock(int slot) {
        if (slot < 0 || slot >= totalSlots()) return false;
        ItemStack stack = ClientRack.stack(slot);
        if (stack.isEmpty()) return false;
        Identifier id = Registries.ITEM.getId(stack.getItem());
        if (!CatalogueItems.includes(stack.getItem(), id)) return false;
        // Remember the item itself: normal cursor pickup empties its slot before the next tick.
        hotbarMatchSlot = slot;
        hotbarReferenceId = id;
        hotbarReference = BlockCatalogue.find(id);
        return true;
    }

    private boolean hiddenDuplicate(CatalogueEntry entry) {
        return hideDuplicates && entry.source().equals("themelios") && !entry.duplicateGroup().isEmpty();
    }

    private boolean matchesFilters(CatalogueEntry entry) {
        return matchesOtherFilters(entry, null);
    }

    private static boolean hasEntasisShape(CatalogueEntry entry) {
        return !entry.profiled() && CollectionParts.isEntasis(entry.id());
    }

    private boolean matchesOtherFilters(CatalogueEntry entry, Facet ignored) {
        for (var filter : filters.entrySet()) {
            Facet facet = filter.getKey();
            if (facet == ignored) continue;
            if (facet != Facet.SOURCE && facet != Facet.COLOUR && !inFilterProfile(entry)) return false;
            if (!matchesFacet(entry, facet, filter.getValue())) return false;
        }
        return true;
    }

    private boolean matchesFacet(CatalogueEntry entry, Facet facet, String value) {
        if (facet == Facet.COLOUR) {
            BlockColour colour = BlockColour.fromKey(value);
            return colour != null && (BlockColours.mask(entry) & colour.bit()) != 0;
        }
        if (facet == Facet.MATERIAL && value.equals(MATCHING_MATERIALS)) {
            return textureMatch != null && textureMatch.includes(entry);
        }
        if (value.equals(facet.singleValue(entry))) return true;
        if (facet == Facet.SHAPE && ENTASIS_SHAPE.equals(value) && hasEntasisShape(entry)) return true;
        Set<Identifier> partners = matchingParts.get(facet);
        if (partners != null && partners.contains(entry.id())) return true;
        CatalogueEntry reference = matchReference();
        return facet == Facet.SHAPE && defaultStatueShape && value.equals("Statue") && reference != null
                && CatalogueItems.isOlympianSelectorFor(entry.id(), reference.id());
    }

    private boolean inContext(CatalogueEntry entry) {
        return inferredScore == null || inferredScore.applyAsInt(entry) > 0;
    }

    private String[] searchTerms() {
        return query.strip().toLowerCase(Locale.ROOT).split("\\s+");
    }

    private boolean matchesTerms(CatalogueEntry entry, String[] terms) {
        for (String term : terms) {
            if (!entry.searchText().contains(term)) return false;
        }
        return true;
    }

    private void toggleFacet(Facet facet) {
        if (openFacet == facet) {
            closeFacet();
            return;
        }
        cursorPress = false;
        dragging = false;
        pressedSlot = -1;
        scrollbarGrab = -1;
        openFacet = facet;
        if (facet == Facet.TEXTURE) refreshBaseTextureLabel(searchTerms());
        menuOptions = facetValues(facet);
        facetSearch.setX(menuX() + 6);
        facetSearch.setY(menuY() + 5);
        facetSearch.setWidth(menuWidth() - 12);
        facetSearch.setText("");
        filterMenuValues("");
        facetSearch.setVisible(true);
        setInitialFocus(facetSearch);
    }

    private void filterMenuValues(String query) {
        if (openFacet == null) return;
        String text = query.strip().toLowerCase(Locale.ROOT);
        String[] terms = text.split("\\s+");
        menuValues = text.isEmpty() ? menuOptions : menuOptions.stream().filter(value -> {
            if (value.isEmpty()) return false;
            String label = displayFacetValue(openFacet, value).getString();
            String words = (label + " " + value).toLowerCase(Locale.ROOT);
            for (String term : terms) {
                if (!words.contains(term)) return false;
            }
            return true;
        }).toList();
        menuFirst = 0;
        int current = menuValues.indexOf(filters.getOrDefault(openFacet, ""));
        menuSelected = text.isEmpty() && current >= 0 ? current : 0;
        revealSelectedFacetValue();
    }

    private void closeFacet() {
        openFacet = null;
        menuOptions = List.of();
        menuValues = List.of();
        menuScrollbarDragging = false;
        if (facetSearch != null) {
            if (getFocused() == facetSearch) setFocused(null);
            facetSearch.setVisible(false);
        }
    }

    private List<String> facetValues(Facet facet) {
        Set<String> values = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        int colourMask = 0;
        String[] terms = searchTerms();
        for (CatalogueEntry entry : candidates()) {
            // Source can move between profiles even if their filters have no values in common.
            boolean sameProfile = inFilterProfile(entry);
            if (facet != Facet.SOURCE && facet != Facet.COLOUR && !sameProfile) continue;
            if (facet == Facet.SOURCE && !sameProfile) {
                String colour = filters.get(Facet.COLOUR);
                if (colour != null && !matchesFacet(entry, Facet.COLOUR, colour)) continue;
            } else if (!matchesOtherFilters(entry, facet)) continue;
            if (hiddenDuplicate(entry) || !matchesTerms(entry, terms)) continue;
            if (inContext(entry)) {
                if (facet == Facet.COLOUR) colourMask |= BlockColours.mask(entry);
                else values.add(facet.singleValue(entry));
                if (facet == Facet.SHAPE && hasEntasisShape(entry)) values.add(ENTASIS_SHAPE);
                if (facet == Facet.MATERIAL && textureMatch != null && textureMatch.includes(entry)) {
                    values.add(MATCHING_MATERIALS);
                }
            }
        }
        List<String> ordered = new ArrayList<>(values.size() + 1);
        ordered.add("");
        if (facet == Facet.COLOUR) {
            for (BlockColour colour : BlockColour.values()) {
                if ((colourMask & colour.bit()) != 0) ordered.add(colour.key());
            }
            return ordered;
        }
        if (facet == Facet.MATERIAL && values.remove(MATCHING_MATERIALS)) ordered.add(MATCHING_MATERIALS);
        if (facet != Facet.SOURCE) {
            ordered.addAll(values);
            return ordered;
        }
        for (String source : FAMILY_SOURCES) {
            if (values.remove(source)) ordered.add(source);
        }
        Map<String, String> names = new LinkedHashMap<>();
        for (String source : values) names.put(source, display(Facet.SOURCE, source).getString());
        values.stream().sorted(Comparator.<String, String>comparing(names::get, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Comparator.naturalOrder())).forEach(ordered::add);
        return ordered;
    }

    private void reconcileFacets() {
        String source = filters.get(Facet.SOURCE);
        List<CatalogueEntry> remaining = candidates().stream()
                .filter(entry -> (source == null || source.equals(entry.source()))
                        && !hiddenDuplicate(entry) && inContext(entry))
                .toList();
        for (Facet facet : Facet.values()) {
            String value = filters.get(facet);
            if (facet == Facet.SOURCE || value == null) continue;
            List<CatalogueEntry> matching = remaining.stream().filter(entry -> (facet == Facet.COLOUR || inFilterProfile(entry))
                    && matchesFacet(entry, facet, value)).toList();
            if (facet == Facet.COLOUR && matching.isEmpty() && BlockColours.pending()) continue;
            if (matching.isEmpty()) {
                filters.remove(facet);
                automaticFilters.remove(facet);
                matchingParts.remove(facet);
            } else remaining = matching;
        }
    }

    private void changeSource(String source) {
        String previous = filters.get(Facet.SOURCE);
        boolean hadProfile = profileFilters();
        if (source.isEmpty()) filters.remove(Facet.SOURCE);
        else filters.put(Facet.SOURCE, source);
        if (!source.equals(previous) && (hadProfile || profileFilters())) {
            automaticFilters.clear();
            matchingParts.clear();
            textureMatch = null;
            defaultStatueShape = false;
            filters.keySet().removeIf(facet -> facet != Facet.SOURCE && facet != Facet.COLOUR);
        }
        reconcileFacets();
    }

    void browseProfile(String source) {
        choseMode = true;
        setMode(Mode.BROWSE);
        changeSource(source);
        updateControls();
        rebuildResults();
    }

    private int menuX() {
        return Math.max(contentLeft, Math.min(filterButtons.get(openFacet).getX(), contentLeft + contentWidth - menuWidth()));
    }

    private int menuY() {
        return filterY + BUTTON_HEIGHT + 2;
    }

    private int menuWidth() {
        return Math.min(contentWidth, 152);
    }

    private int menuValuesY() {
        return menuY() + MENU_SEARCH_HEIGHT;
    }

    private int menuRowHeight() {
        return openFacet == Facet.CATEGORY ? CATEGORY_MENU_ROW : MENU_ROW;
    }

    private int menuRows() {
        int room = Math.max(1, (panelBottom() - menuValuesY() - 5) / menuRowHeight());
        int count = menuValues.size() + (showColourProgress() ? 1 : 0);
        return Math.min(Math.max(1, count), room);
    }

    private boolean showColourProgress() {
        return openFacet == Facet.COLOUR && BlockColours.pending() && menuValues.size() <= 1;
    }

    private int maxMenuFirst() {
        return Math.max(0, menuValues.size() - menuRows());
    }

    private void scrollMenu(int first) {
        if (menuValues.isEmpty()) return;
        int rows = menuRows();
        menuFirst = MathHelper.clamp(first, 0, maxMenuFirst());
        menuSelected = MathHelper.clamp(menuSelected, menuFirst, menuFirst + rows - 1);
    }

    private void scrollMenuToPointer(double y) {
        int rows = menuRows();
        scrollMenu(LithothecaTheme.dropdownScrollTo(y, menuValuesY(), rows * menuRowHeight(), rows, menuValues.size()));
    }

    private void revealSelectedFacetValue() {
        int rows = menuRows();
        if (menuSelected < menuFirst) menuFirst = menuSelected;
        else if (menuSelected >= menuFirst + rows) menuFirst = menuSelected - rows + 1;
    }

    private void selectFacetValue(int index) {
        String value = menuValues.get(index);
        Facet changed = openFacet;
        automaticFilters.remove(changed);
        matchingParts.remove(changed);
        if (changed == Facet.SHAPE) defaultStatueShape = false;
        if (changed == Facet.SOURCE) changeSource(value);
        else if (value.isEmpty()) filters.remove(changed);
        else filters.put(changed, value);
        closeFacet();
        updateControls();
        rebuildResults();
    }

    @Override
    public void tick() {
        search.tick();
        if (openFacet != null) facetSearch.tick();
        if (ClientRack.capacity() != extraSlots) {
            layoutRack();
            if (mode == Mode.HOTBAR && rememberEquippedBlock()) resetMatchFilters();
        }
        List<CatalogueEntry> updated = BlockCatalogue.entries();
        if (catalogue != updated) {
            catalogue = updated;
            CatalogueEntry previousTarget = target;
            target = BlockCatalogue.find(targetId);
            CatalogueEntry previousHotbarReference = hotbarReference;
            hotbarReference = BlockCatalogue.find(hotbarReferenceId);
            refreshInferredScore();
            if (textureMatch != null) {
                textureMatch = FamilyTextureMatch.forEntry(BlockCatalogue.find(textureMatch.reference().id()));
                if (textureMatch == null) filters.remove(Facet.MATERIAL, MATCHING_MATERIALS);
            }
            closeFacet();
            icons.clear();
            resolveNearby();
            if (mode == Mode.HOTBAR && hotbarReference != null && (previousHotbarReference == null
                    || previousHotbarReference.profiled() != hotbarReference.profiled())) {
                resetMatchFilters();
            } else if (target != null && previousTarget == null && !choseMode && query.isEmpty()) {
                setMode(Mode.MATCH);
            } else {
                if (target == null && mode == Mode.MATCH) {
                    mode = Mode.BROWSE;
                    filters.clear();
                }
                if (!profileFilters() || botanikosFilters()) filters.remove(Facet.CATEGORY);
                if (botanikosFilters()) filters.remove(Facet.TEXTURE);
                refreshMatchingParts();
                reconcileFacets();
                updateControls();
                rebuildResults();
            }
        }
        if (searchDelay > 0 && --searchDelay == 0) rebuildResults();
        if (colourRefreshDelay > 0) colourRefreshDelay--;
        if (BlockColours.revision() != colourRevision && (colourRefreshDelay == 0 || !BlockColours.pending())) {
            colourRevision = BlockColours.revision();
            colourRefreshDelay = 20;
            refreshColourResults();
        }
    }

    private void refreshColourResults() {
        boolean filteringByColour = filters.containsKey(Facet.COLOUR);
        if (filteringByColour) {
            int previousRow = resultRow;
            rebuildResults();
            resultRow = Math.min(previousRow, maxResultRow());
        }
        if (openFacet != null && (filteringByColour || openFacet == Facet.COLOUR)) {
            List<String> options = facetValues(openFacet);
            if (options.equals(menuOptions)) return;
            String selected = menuValues.isEmpty() ? null : menuValues.get(menuSelected);
            menuOptions = options;
            filterMenuValues(facetSearch.getText());
            int index = selected == null ? -1 : menuValues.indexOf(selected);
            if (index >= 0) {
                menuSelected = index;
                revealSelectedFacetValue();
            }
        }
    }

    @Override
    public void render(DrawContext draw, int mouseX, int mouseY, float delta) {
        theme.backdrop(draw, width, height);
        theme.panel(draw, panelLeft, panelTop, panelWidth, panelHeight);
        theme.heading(draw, textRenderer, title, header.logoLeft(), panelTop + 6, header.logoWidth(), 24);
        int divider = contentLeft + searchWidth + NAV_GAP / 2;
        draw.fill(divider, searchY + 1, divider + 1, searchY + BUTTON_HEIGHT - 1, LithothecaTheme.BRONZE);
        theme.control(draw, contentLeft, searchY, searchWidth, BUTTON_HEIGHT,
                search.isFocused() || inside(mouseX, mouseY, contentLeft, searchY, searchWidth, BUTTON_HEIGHT), false, true);
        Text context = switch (mode) {
            case MATCH -> tr(inferredMatch() ? "related_context" : "match_context", icon(target).getName());
            case NEARBY -> tr("nearby_context");
            case BROWSE -> tr("browse_context");
            case HOTBAR -> hotbarReference == null ? modeLabel(Mode.HOTBAR)
                    : tr("hotbar_context", icon(hotbarReference).getName());
        };
        drawText(draw, theme.branded(tr("results", context, results.size())), contentLeft, gridTop - 10, contentWidth, LithothecaTheme.MUTED);

        renderGrid(draw, mouseX, mouseY);
        renderPreview(draw);
        renderRack(draw, mouseX, mouseY);
        renderFooter(draw);
        super.render(draw, mouseX, mouseY, delta);
        if (openFacet != null) {
            renderFacet(draw, mouseX, mouseY);
        } else if (ClientRack.pickerCursor().isEmpty()) {
            CatalogueEntry hovered = resultAt(mouseX, mouseY);
            if (hovered == null && visibleRows() > 0 && inside(mouseX, mouseY, previewX, gridTop,
                    contentLeft + contentWidth - previewX, trackHeight())) {
                hovered = preview;
            }
            if (hovered != null) {
                drawItemHelp(draw, icon(hovered), mouseX, mouseY, sourceLabel(hovered), facetSummary(hovered));
            } else {
                int slot = slotAt(mouseX, mouseY);
                if (slot >= 0) renderSlotHelp(draw, slot, mouseX, mouseY);
            }
        }
        ItemStack held = ClientRack.pickerCursor();
        if (!held.isEmpty()) {
            draw.getMatrices().push();
            draw.getMatrices().translate(0, 0, 450);
            draw.drawItem(held, mouseX - 8, mouseY - 8);
            draw.drawItemInSlot(textRenderer, held, mouseX - 8, mouseY - 8);
            draw.getMatrices().pop();
        }
    }

    private void renderSlotHelp(DrawContext draw, int slot, int mouseX, int mouseY) {
        ItemStack stack = ClientRack.stack(slot);
        if (stack.isEmpty()) {
            draw.drawTooltip(textRenderer, tr(slot < NORMAL_SLOTS ? "hint.empty_slot" : "creative_slot", slot + 1), mouseX, mouseY);
            return;
        }
        String action = "hint.pick_up";
        if (mode == Mode.HOTBAR) {
            boolean canMatch = CatalogueItems.includes(stack.getItem(), Registries.ITEM.getId(stack.getItem()));
            if (onSlotRim(slot, mouseX, mouseY)) action = canMatch ? "match_slot" : "no_slot_matches";
            else if (canMatch) action = "hint.pick_up_match";
        }
        drawItemHelp(draw, stack, mouseX, mouseY, tr(action));
    }

    private void drawItemHelp(DrawContext draw, ItemStack stack, int mouseX, int mouseY, Text... details) {
        // Preserve the item's own placement tips, advanced details and custom tooltip data.
        List<Text> lines = new ArrayList<>(getTooltipFromItem(client, stack));
        for (Text detail : details) lines.add(detail.copy().formatted(Formatting.AQUA));
        draw.drawTooltip(textRenderer, lines, stack.getTooltipData(), mouseX, mouseY);
    }

    private void renderFooter(DrawContext draw) {
        int top = panelBottom() - 25;
        Text rackMessage = ClientRack.message();
        ItemStack held = ClientRack.pickerCursor();
        Text message = !held.isEmpty() ? tr("choose_slot", held.getName())
                : rackMessage != null && !rackMessage.getString().isBlank() ? rackMessage
                : tr(mode == Mode.HOTBAR ? "hotbar_match_hint" : "drag_hint");
        var lines = textRenderer.wrapLines(message, contentWidth);
        for (int line = 0; line < Math.min(2, lines.size()); line++) {
            draw.drawText(textRenderer, lines.get(line), contentLeft, top + line * 9, LithothecaTheme.MUTED, false);
        }
    }

    private void renderGrid(DrawContext draw, int mouseX, int mouseY) {
        int trackHeight = trackHeight();
        if (trackHeight <= 0) return;
        theme.inset(draw, contentLeft - 2, gridTop - 2, scrollbarX() + SCROLLBAR_WIDTH - contentLeft + 4, trackHeight + 4);
        int first = resultRow * gridColumns;
        int count = Math.min(visibleRows() * gridColumns, results.size() - first);
        draw.enableScissor(contentLeft, gridTop, contentLeft + gridColumns * resultCell, gridTop + trackHeight);
        try {
            for (int offset = 0; offset < count; offset++) {
                CatalogueEntry entry = results.get(first + offset);
                int x = contentLeft + (offset % gridColumns) * resultCell;
                int y = gridTop + (offset / gridColumns) * resultCell;
                drawCell(draw, x, y, resultCell, entry == preview || inside(mouseX, mouseY, x, y, resultCell - 1, resultCell - 1));
                drawScaledItem(draw, icon(entry), x + 2, y + 2, resultCell - 5);
            }
            if (results.isEmpty()) {
                Text message = tr(mode == Mode.HOTBAR && hotbarReference == null ? "empty_hotbar" : "no_results");
                if (catalogue.isEmpty() && !BlockCatalogue.status().isBlank()) {
                    message = tr(BlockCatalogue.status().startsWith("Preparing") ? "catalogue_preparing" : "catalogue_unavailable");
                } else if (filters.containsKey(Facet.COLOUR) && BlockColours.pending()) {
                    message = tr("reading_colours");
                }
                drawText(draw, message, contentLeft + 4, gridTop + 6, gridColumns * resultCell - 8, LithothecaTheme.MUTED);
            }
        } finally {
            draw.disableScissor();
        }
        renderScrollbar(draw, mouseX, mouseY);
    }

    private void renderScrollbar(DrawContext draw, int mouseX, int mouseY) {
        int x = scrollbarX();
        int height = trackHeight();
        draw.fill(x, gridTop, x + SCROLLBAR_WIDTH, gridTop + height, 0xff473323);
        draw.drawBorder(x, gridTop, SCROLLBAR_WIDTH, height, 0xff9c7851);
        if (maxResultRow() == 0) return;
        int top = thumbY();
        int thumbHeight = thumbHeight();
        boolean highlighted = scrollbarGrab >= 0 || inside(mouseX, mouseY, x, top, SCROLLBAR_WIDTH, thumbHeight);
        draw.fill(x + 2, top, x + SCROLLBAR_WIDTH - 2, top + thumbHeight, highlighted ? 0xffe4c895 : 0xffb6915d);
        draw.fill(x + 2, top, x + SCROLLBAR_WIDTH - 2, top + 1, 0xffffe3aa);
        draw.fill(x + 3, top + thumbHeight / 2, x + SCROLLBAR_WIDTH - 3, top + thumbHeight / 2 + 1, 0xff795734);
    }

    private int scrollbarX() {
        return contentLeft + gridColumns * resultCell + 2;
    }

    private int trackHeight() {
        return visibleRows() * resultCell;
    }

    private int thumbHeight() {
        int track = trackHeight();
        if (track == 0 || maxResultRow() == 0) return track;
        return Math.min(track - 1, Math.max(8, Math.round(track * (float) visibleRows() / totalResultRows())));
    }

    private int thumbY() {
        int max = maxResultRow();
        if (max == 0) return gridTop;
        return gridTop + Math.round((trackHeight() - thumbHeight()) * (float) resultRow / max);
    }

    private void scrollToPointer(double y) {
        int travel = trackHeight() - thumbHeight();
        if (travel <= 0) return;
        double ratio = (y - gridTop - scrollbarGrab) / travel;
        resultRow = MathHelper.clamp((int) Math.round(ratio * maxResultRow()), 0, maxResultRow());
    }

    private static void drawScaledItem(DrawContext draw, ItemStack item, int x, int y, int size) {
        draw.getMatrices().push();
        try {
            draw.getMatrices().translate(x, y, 0);
            draw.getMatrices().scale(size / 16f, size / 16f, 1);
            draw.drawItem(item, 0, 0);
        } finally {
            draw.getMatrices().pop();
        }
    }

    private void renderPreview(DrawContext draw) {
        if (visibleRows() == 0) return;
        int previewWidth = contentLeft + contentWidth - previewX;
        int previewHeight = trackHeight() + 4;
        theme.inset(draw, previewX, gridTop - 2, previewWidth, previewHeight);
        if (preview == null) return;
        int descriptionHeight = previewHeight >= 76 ? 30 : previewHeight >= 36 ? 10 : 0;
        int size = Math.min(64, Math.min(previewWidth - 10, previewHeight - descriptionHeight - 7));
        if (size < 12) return;
        ItemStack stack = icon(preview);
        draw.enableScissor(previewX + 1, gridTop, previewX + previewWidth - 1, gridTop + previewHeight - 3);
        try {
            drawScaledItem(draw, stack, previewX + (previewWidth - size) / 2, gridTop + 3, size);
            int labelY = gridTop + size + 5;
            if (descriptionHeight > 0) {
                drawText(draw, stack.getName(), previewX + 5, labelY, previewWidth - 10, LithothecaTheme.INK);
            }
            if (descriptionHeight > 10) {
                drawText(draw, sourceLabel(preview), previewX + 5, labelY + 10, previewWidth - 10, LithothecaTheme.MUTED);
                drawText(draw, facetSummary(preview), previewX + 5, labelY + 20, previewWidth - 10, LithothecaTheme.MUTED);
            }
        } finally {
            draw.disableScissor();
        }
    }

    private static Text sourceLabel(CatalogueEntry entry) {
        Text source = display(Facet.SOURCE, entry.source());
        return entry.inferred() ? tr("inferred", source) : source;
    }

    private static Text facetSummary(CatalogueEntry entry) {
        if (!entry.profiled() && BotanikosCatalogue.isGardenPlant(entry.id())) {
            return tr("preview_facets", namedFacetValue(entry.material()), namedFacetValue(entry.shape()));
        }
        if (entry.source().equals(CONQUEST)) {
            boolean plant = entry.style().equals(CatalogueEntry.CONQUEST_PLANTS_CATEGORY);
            return tr("preview_facets", displayConquestValue(Facet.TEXTURE, entry.texture(), plant),
                    displayConquestValue(Facet.SHAPE, entry.shape(), plant));
        }
        Text texture = entry.texture().equals("Standard") ? surfaceFinishLabel(entry.surfaceFinish())
                : display(Facet.TEXTURE, entry.texture());
        return tr("preview_facets", texture, display(Facet.SHAPE, entry.shape()));
    }

    private void renderRack(DrawContext draw, int mouseX, int mouseY) {
        Text label = tr("hotbar", totalSlots());
        if (!ClientRack.available()) label = tr("hotbar_local", totalSlots());
        drawText(draw, theme.branded(label), contentLeft, rackY - 10, contentWidth, LithothecaTheme.INK);
        int hovered = slotAt(mouseX, mouseY);
        int active = ClientRack.selected();
        boolean carrying = !ClientRack.pickerCursor().isEmpty();
        theme.inset(draw, contentLeft - 2, rackY - 2, rackColumns * rackCell + 3, rackRows() * rackCell + 3);
        for (int slot = 0; slot < totalSlots(); slot++) {
            int x = contentLeft + slot % rackColumns * rackCell;
            int y = rackY + slot / rackColumns * rackCell;
            drawCell(draw, x, y, rackCell, slot == hovered || slot == active || carrying && slot == keyboardSlot);
            ItemStack stack = ClientRack.stack(slot);
            if (mode == Mode.HOTBAR && slot == hotbarMatchSlot && hotbarReference != null
                    && stack.isOf(icon(hotbarReference).getItem())) {
                draw.drawBorder(x + 1, y + 1, rackCell - 3, rackCell - 3, LithothecaTheme.BRONZE);
            }
            if (stack.isEmpty()) continue;
            int offset = (rackCell - 16) / 2;
            draw.drawItem(stack, x + offset, y + offset);
            draw.drawItemInSlot(textRenderer, stack, x + offset, y + offset);
        }
    }

    private void renderFacet(DrawContext draw, int mouseX, int mouseY) {
        int x = menuX();
        int w = menuWidth();
        int rows = menuRows();
        int rowHeight = menuRowHeight();
        int valuesTop = menuValuesY();
        int valuesWidth = menuValues.size() > rows ? w - LithothecaTheme.DROPDOWN_SCROLLBAR_WIDTH : w;
        int textOffset = (rowHeight - textRenderer.fontHeight + 1) / 2;
        draw.getMatrices().push();
        draw.getMatrices().translate(0, 0, 400);
        int top = menuY();
        theme.dropdownPanel(draw, x, top, w, MENU_SEARCH_HEIGHT + rows * rowHeight);
        theme.control(draw, x + 2, top + 2, w - 4, MENU_SEARCH_HEIGHT - 4, false, false, true);
        facetSearch.render(draw, mouseX, mouseY, 0);
        if (showColourProgress() && menuValues.size() < rows) {
            drawText(draw, tr("reading_colours"), x + 6, valuesTop + menuValues.size() * rowHeight + textOffset,
                    w - 12, LithothecaTheme.MUTED);
        } else if (menuValues.isEmpty()) {
            drawText(draw, tr("no_filter_values"), x + 6, valuesTop + textOffset, w - 12, LithothecaTheme.INK);
        }
        Text hoveredLabel = null;
        for (int row = 0; row < rows && menuFirst + row < menuValues.size(); row++) {
            int y = valuesTop + row * rowHeight;
            String value = menuValues.get(menuFirst + row);
            boolean family = openFacet == Facet.SOURCE && FAMILY_SOURCES.contains(value);
            boolean hovered = inside(mouseX, mouseY, x, y, valuesWidth, rowHeight);
            if (family) draw.fill(x + 1, y + 1, x + valuesWidth - 1, y + rowHeight - 1, 0xffe7d3ad);
            if (hovered || menuFirst + row == menuSelected) {
                draw.fill(x + 1, y + 1, x + valuesWidth - 1, y + rowHeight - 1, LithothecaTheme.SELECTED);
            }
            if (family) draw.fill(x + 1, y + 2, x + 3, y + rowHeight - 2, LithothecaTheme.BRONZE);
            Text label = value.isEmpty() ? tr("all") : displayFacetValue(openFacet, value);
            int labelX = x + 6;
            BlockColour colour = openFacet == Facet.COLOUR ? BlockColour.fromKey(value) : null;
            if (colour != null) {
                int swatchY = y + (rowHeight - 9) / 2;
                draw.fill(labelX, swatchY, labelX + 9, swatchY + 9, LithothecaTheme.INK);
                draw.fill(labelX + 1, swatchY + 1, labelX + 8, swatchY + 8, colour.swatch());
                labelX += 13;
            }
            Text displayed = family ? theme.branded(label) : label;
            int room = x + valuesWidth - 6 - labelX;
            drawText(draw, displayed, labelX, y + textOffset, room, LithothecaTheme.INK);
            if (hovered && (textRenderer.getWidth(displayed) > room
                    || openFacet == Facet.TEXTURE && value.equals("Standard"))) hoveredLabel = label;
        }
        theme.dropdownScrollbar(draw, x + w, valuesTop, rows * rowHeight, menuFirst, rows, menuValues.size());
        if (hoveredLabel != null) draw.drawTooltip(textRenderer, hoveredLabel, mouseX, mouseY);
        draw.getMatrices().pop();
    }

    private void drawCell(DrawContext draw, int x, int y, int size, boolean active) {
        draw.fill(x, y, x + size - 1, y + size - 1, active ? LithothecaTheme.SELECTED : LithothecaTheme.INSET);
        draw.drawBorder(x, y, size - 1, size - 1, active ? 0xff9a682d : LithothecaTheme.MUTED);
    }

    private void drawText(DrawContext draw, Text text, int x, int y, int room, int color) {
        draw.drawText(textRenderer, fit(text, room), x, y, color, false);
    }

    private Text fit(Text text, int room) {
        return LithothecaTheme.fit(textRenderer, text, room);
    }

    private ItemStack icon(CatalogueEntry entry) {
        return entry == null ? ItemStack.EMPTY : icons.computeIfAbsent(entry.id(), id -> entry.stack());
    }

    private CatalogueEntry resultAt(double x, double y) {
        if (!inside(x, y, contentLeft, gridTop, gridColumns * resultCell, trackHeight())) return null;
        int index = (resultRow + ((int) y - gridTop) / resultCell) * gridColumns + ((int) x - contentLeft) / resultCell;
        return index < results.size() ? results.get(index) : null;
    }

    private int slotAt(double x, double y) {
        if (!inside(x, y, contentLeft, rackY, rackColumns * rackCell, rackRows() * rackCell)) return -1;
        int slot = ((int) y - rackY) / rackCell * rackColumns + ((int) x - contentLeft) / rackCell;
        return slot < totalSlots() ? slot : -1;
    }

    private boolean onSlotRim(int slot, double x, double y) {
        int left = contentLeft + slot % rackColumns * rackCell;
        int top = rackY + slot / rackColumns * rackCell;
        return !inside(x, y, left + SLOT_RIM, top + SLOT_RIM, rackCell - 2 * SLOT_RIM, rackCell - 2 * SLOT_RIM);
    }

    private int maxResultRow() {
        return Math.max(0, totalResultRows() - visibleRows());
    }

    private int totalResultRows() {
        return (results.size() + gridColumns - 1) / gridColumns;
    }

    private void scrollToResult(int index) {
        int row = index / gridColumns;
        if (row < resultRow) resultRow = row;
        else if (visibleRows() > 0 && row >= resultRow + visibleRows()) resultRow = row - visibleRows() + 1;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (openFacet != null) return clickFacet(x, y, button);
        CatalogueEntry item = resultAt(x, y);
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && item != null) {
            cursorPress = false;
            dragging = false;
            pressedSlot = -1;
            focusResult(item);
            if (ClientRack.pickerCursor().isEmpty()) takeItem(item);
            else ClientRack.discardPickerCursor();
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseClicked(x, y, button);
        cursorPress = false;
        dragging = false;
        int slot = slotAt(x, y);
        if (slot >= 0) {
            setFocused(null);
            keyboardSlot = slot;
            if (mode == Mode.HOTBAR && ClientRack.pickerCursor().isEmpty()) {
                chooseHotbarReference(slot);
                if (onSlotRim(slot, x, y)) return true;
            }
            if (!ClientRack.pickerCursor().isEmpty() || !ClientRack.stack(slot).isEmpty()) {
                ClientRack.exchangePickerSlot(slot);
                beginCursorPress(x, y, slot);
            }
            return true;
        }
        boolean wasHolding = !ClientRack.pickerCursor().isEmpty();
        if (wasHolding) ClientRack.discardPickerCursor();
        if (super.mouseClicked(x, y, button)) {
            // Clicking a filter button makes Minecraft focus that button after its callback.
            if (openFacet != null) setInitialFocus(facetSearch);
            return true;
        }
        if (inside(x, y, contentLeft, searchY, searchWidth, BUTTON_HEIGHT)) {
            setInitialFocus(search);
            return true;
        }
        if (maxResultRow() > 0 && inside(x, y, scrollbarX(), gridTop, SCROLLBAR_WIDTH, trackHeight())) {
            int thumb = thumbY();
            int height = thumbHeight();
            scrollbarGrab = y >= thumb && y < thumb + height ? y - thumb : height / 2.0;
            scrollToPointer(y);
            return true;
        }
        if (item != null) {
            focusResult(item);
            if (!wasHolding) {
                takeItem(item);
                beginCursorPress(x, y, -1);
            }
            return true;
        }
        return wasHolding;
    }

    private boolean clickFacet(double x, double y, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return true;
        menuPointerDown = true;
        int left = menuX();
        int width = menuWidth();
        int valuesTop = menuValuesY();
        int rowHeight = menuRowHeight();
        if (inside(x, y, left, menuY(), width, MENU_SEARCH_HEIGHT)) {
            setInitialFocus(facetSearch);
            facetSearch.mouseClicked(x, y, button);
        } else if (inside(x, y, left, valuesTop, width, menuRows() * rowHeight)) {
            if (maxMenuFirst() > 0 && x >= left + width - LithothecaTheme.DROPDOWN_SCROLLBAR_WIDTH) {
                menuScrollbarDragging = true;
                scrollMenuToPointer(y);
            } else {
                int index = menuFirst + ((int) y - valuesTop) / rowHeight;
                if (index < menuValues.size()) selectFacetValue(index);
            }
        } else {
            boolean clickedAnotherFilter = inside(x, y, contentLeft, filterY, contentWidth, BUTTON_HEIGHT)
                    && !filterButtons.get(openFacet).isMouseOver(x, y);
            closeFacet();
            if (clickedAnotherFilter && super.mouseClicked(x, y, button) && openFacet != null) {
                setInitialFocus(facetSearch);
            }
        }
        return true;
    }

    private void beginCursorPress(double x, double y, int slot) {
        cursorPress = true;
        pressedSlot = slot;
        setFocused(null);
        pressX = x;
        pressY = y;
    }

    private void focusResult(CatalogueEntry item) {
        preview = item;
        keyboardResult = results.indexOf(item);
        setFocused(null);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (openFacet != null || menuPointerDown) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && menuScrollbarDragging) scrollMenuToPointer(y);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (scrollbarGrab >= 0) {
                scrollToPointer(y);
                return true;
            }
            if (cursorPress) {
                dragging |= Math.abs(x - pressX) >= 4 || Math.abs(y - pressY) >= 4;
                return true;
            }
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (openFacet != null || menuPointerDown) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                if (menuScrollbarDragging) scrollMenuToPointer(y);
                menuScrollbarDragging = false;
                menuPointerDown = false;
                setDragging(false);
            }
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseReleased(x, y, button);
        if (scrollbarGrab >= 0) {
            scrollToPointer(y);
            scrollbarGrab = -1;
            return true;
        }
        if (!cursorPress) return super.mouseReleased(x, y, button);
        cursorPress = false;
        int destination = slotAt(x, y);
        if (dragging && !ClientRack.pickerCursor().isEmpty()) {
            if (destination >= 0 && destination != pressedSlot) ClientRack.exchangePickerSlot(destination);
            else if (destination < 0) ClientRack.discardPickerCursor();
        }
        dragging = false;
        pressedSlot = -1;
        return true;
    }

    private void takeItem(CatalogueEntry item) {
        ClientRack.takePickerItem(item.id());
        keyboardSlot = MathHelper.clamp(ClientRack.selected(), 0, totalSlots() - 1);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        int step = (int) Math.signum(amount);
        if (openFacet != null) {
            scrollMenu(menuFirst - step);
            return true;
        }
        if (inside(x, y, contentLeft, gridTop, scrollbarX() + SCROLLBAR_WIDTH - contentLeft, trackHeight())) {
            resultRow = MathHelper.clamp(resultRow - step, 0, maxResultRow());
            return true;
        }
        return super.mouseScrolled(x, y, amount);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean carrying = !ClientRack.pickerCursor().isEmpty();
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && (openFacet != null || carrying)) {
            closeFacet();
            ClientRack.discardPickerCursor();
            return true;
        }
        if (openFacet != null) return facetKeyPressed(keyCode, scanCode, modifiers);
        if (keyCode == GLFW.GLFW_KEY_F && hasControlDown()) {
            setInitialFocus(search);
            return true;
        }
        if (getFocused() == search) {
            if (keyCode != GLFW.GLFW_KEY_ENTER) return super.keyPressed(keyCode, scanCode, modifiers);
            if (searchDelay > 0) rebuildResults();
            setFocused(null);
        }
        int step = switch (keyCode) {
            case GLFW.GLFW_KEY_LEFT -> -1;
            case GLFW.GLFW_KEY_RIGHT -> 1;
            case GLFW.GLFW_KEY_UP -> carrying ? -rackColumns : -gridColumns;
            case GLFW.GLFW_KEY_DOWN -> carrying ? rackColumns : gridColumns;
            default -> 0;
        };
        if (step != 0 && (carrying || !results.isEmpty())) {
            if (!carrying) {
                keyboardResult = MathHelper.clamp(keyboardResult + step, 0, results.size() - 1);
                preview = results.get(keyboardResult);
                scrollToResult(keyboardResult);
            } else {
                keyboardSlot = MathHelper.clamp(keyboardSlot + step, 0, totalSlots() - 1);
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER && getFocused() == null) {
            if (carrying) ClientRack.exchangePickerSlot(keyboardSlot);
            else if (preview != null) takeItem(preview);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private boolean facetKeyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_DOWN || keyCode == GLFW.GLFW_KEY_UP) {
            if (menuValues.isEmpty()) return true;
            int step = keyCode == GLFW.GLFW_KEY_DOWN ? 1 : -1;
            menuSelected = MathHelper.clamp(menuSelected + step, 0, menuValues.size() - 1);
            revealSelectedFacetValue();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            if (!menuValues.isEmpty()) selectFacetValue(menuSelected);
            return true;
        }
        return keyCode == GLFW.GLFW_KEY_TAB || facetSearch.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        return openFacet == null ? super.charTyped(chr, modifiers) : facetSearch.charTyped(chr, modifiers);
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static boolean inside(double x, double y, int left, int top, int width, int height) {
        return x >= left && y >= top && x < left + width && y < top + height;
    }

    private void refreshBaseTextureLabel(String[] terms) {
        if (profileFilters()) return;
        Set<String> finishes = new LinkedHashSet<>();
        for (CatalogueEntry entry : candidates()) {
            if (entry.texture().equals("Standard") && !hiddenDuplicate(entry)
                    && matchesOtherFilters(entry, Facet.TEXTURE) && matchesTerms(entry, terms) && inContext(entry)) {
                finishes.add(entry.surfaceFinish());
            }
        }
        var label = Text.empty();
        for (String finish : SURFACE_FINISHES) {
            if (!finishes.contains(finish)) continue;
            if (!label.getSiblings().isEmpty()) label.append(" / ");
            label.append(surfaceFinishLabel(finish));
        }
        baseTextureLabel = label.getSiblings().isEmpty() ? tr("base_finish") : label;
        LithothecaTheme.Button button = filterButtons.get(Facet.TEXTURE);
        if (button != null && "Standard".equals(filters.get(Facet.TEXTURE))) {
            Text text = tr("facet_value", tr(Facet.TEXTURE), baseTextureLabel);
            button.setMessage(text);
            button.setHelp(tr("hint.filter", tr("all")));
        }
    }

    private Text displayFacetValue(Facet facet, String value) {
        if (facet == Facet.COLOUR) return tr("colour." + value);
        if (botanikosFilters() && (facet == Facet.MATERIAL || facet == Facet.SHAPE)) return display(facet, value);
        if (facet == Facet.MATERIAL && value.equals(MATCHING_MATERIALS) && textureMatch != null) {
            return tr("matching_materials", textureMatch.reference().material());
        }
        if (conquestFilters()) return displayConquestValue(facet, value, conquestPlantFilters());
        if (profileFilters() && facet != Facet.SOURCE && !value.equals("Unclassified")) return Text.literal(value);
        return facet == Facet.TEXTURE && value.equals("Standard") ? baseTextureLabel : display(facet, value);
    }

    private static Text displayConquestValue(Facet facet, String value, boolean plant) {
        if (facet == Facet.TEXTURE && plant && value.equals("Unclassified")) return tr("conquest.unspecified_condition");
        String key = switch (facet) {
            case MATERIAL, SHAPE -> "form";
            case TEXTURE -> "condition";
            default -> "";
        };
        if (key.isEmpty() || value.equals("Unclassified")) return display(facet, value);
        return Text.translatableWithFallback("screen.lithotheca.conquest." + key + "."
                + value.toLowerCase(Locale.ROOT).replace(' ', '_'), value);
    }

    private static Text surfaceFinishLabel(String finish) {
        return switch (finish) {
            case "honed" -> Text.translatableWithFallback("option.erydon.polish.honed", "Honed");
            case "polished" -> Text.translatableWithFallback("option.erydon.polish.polished", "Polished");
            case "ganosis" -> Text.translatableWithFallback("option.erydon.polish.mirror", "Ganosis");
            default -> tr("base_finish");
        };
    }

    private static Text display(Facet facet, String value) {
        if (facet == Facet.SOURCE && value.equals("erydon_themelios")) return tr("source.themelios");
        if (facet == Facet.SOURCE && BUILT_IN.contains(value)) return tr("source." + value);
        if (value.equals("Unclassified")) return tr("unclassified");
        if (facet == Facet.CATEGORY) return Text.translatableWithFallback(
                "screen.lithotheca.conquest.category." + value.toLowerCase(Locale.ROOT).replace(' ', '_'), value);
        if (facet == Facet.TEXTURE) {
            return switch (value) {
                case "Standard" -> tr("base_finish");
                case "Aged" -> tr("texture.aged");
                case "Aged Tiled" -> tr("texture.aged_tiled");
                case "Tiled" -> tr("texture.tiled");
                case "Matte / Gloss" -> tr("texture.matte_gloss");
                default -> namedFacetValue(value);
            };
        }
        if (facet == Facet.SOURCE) {
            return FabricLoader.getInstance().getModContainer(value)
                .map(mod -> Text.literal(mod.getMetadata().getName()))
                .orElseGet(() -> Text.literal(value));
        }
        if (facet == Facet.MATERIAL || facet == Facet.SHAPE) return namedFacetValue(value);
        return Text.literal(value);
    }

    private static Text namedFacetValue(String value) {
        return Text.translatableWithFallback("screen.lithotheca.value." + value.toLowerCase(Locale.ROOT).replace(' ', '_'), value);
    }

    private static Text tr(Enum<?> value) {
        return tr(value.name().toLowerCase(Locale.ROOT));
    }

    private static Text tr(String key, Object... args) {
        return Text.translatable("screen.lithotheca." + key, args);
    }
}
