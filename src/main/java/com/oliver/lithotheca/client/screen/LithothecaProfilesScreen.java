package com.oliver.lithotheca.client.screen;

import com.oliver.lithotheca.catalogue.CatalogueProfiles;
import com.oliver.lithotheca.catalogue.CatalogueProfiles.Source;
import com.oliver.lithotheca.client.LithothecaProfileClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

final class LithothecaProfilesScreen extends Screen {
    private static final String WEBSITE = "https://www.erydon.co.uk/collection/lithotheca/profiles";
    private static final int PANEL_HEIGHT = 185;
    private static final int SOURCE_ROW_HEIGHT = 16;

    private final LithothecaScreen parent;
    private String requestedSource;
    private List<Source> sources = List.of();
    private Source source;
    private LithothecaTheme theme;
    private LithothecaTheme.Button sourceSelect;
    private int sourceFirst;
    private int sourceHighlight;
    private ButtonWidget apply;
    private ButtonWidget remove;
    private ButtonWidget export;
    private ButtonWidget useCode;
    private ButtonWidget importFile;
    private TextFieldWidget code;
    private Text notice = Text.empty();
    private String availableProfile;
    private int lookupRevision;
    private boolean started;
    private boolean busy;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;

    LithothecaProfilesScreen(LithothecaScreen parent, String requestedSource) {
        super(tr("title"));
        this.parent = parent;
        this.requestedSource = requestedSource;
    }

    @Override
    protected void init() {
        theme = new LithothecaTheme(client);
        panelWidth = Math.min(width - 20, 364);
        panelLeft = (width - panelWidth) / 2;
        panelTop = Math.max(2, (height - PANEL_HEIGHT) / 2);
        int left = panelLeft + 14;
        int innerWidth = panelWidth - 28;
        int half = (innerWidth - 6) / 2;
        int right = left + half + 6;

        sources = CatalogueProfiles.sources();
        source = sources.stream().filter(candidate -> candidate.modId().equals(requestedSource))
                .findFirst().orElse(sources.isEmpty() ? null : sources.get(0));
        sourceSelect = null;
        if (source != null) {
            sourceSelect = addDrawableChild(theme.new Button(textRenderer, left, panelTop + 39, innerWidth, 18,
                    sourceLabel(), button -> toggleSources()));
            sourceSelect.dropdown = true;
            sourceSelect.setHelp(tr("hint.source"));
        }
        apply = action(left, 62, half, "apply", this::applyAvailable);
        remove = action(right, 62, innerWidth - half - 6, "remove", this::removeProfile);
        action(left, 85, half, "create", this::openWebsite);
        export = action(right, 85, innerWidth - half - 6, "export", this::exportManifest);

        String previousCode = code == null ? "" : code.getText();
        code = addDrawableChild(new TextFieldWidget(textRenderer, left, panelTop + 109, half, 18, tr("code")));
        code.setMaxLength(48);
        code.setPlaceholder(tr("code"));
        code.setTooltip(Tooltip.of(tr("hint.code")));
        code.setTooltipDelay(500);
        code.setText(previousCode);
        useCode = action(right, 109, innerWidth - half - 6, "use_code", this::applyCode);
        code.setChangedListener(value -> updateControls());
        importFile = action(left, 133, half, "import_file", this::chooseProfile);
        addDrawableChild(theme.new Button(textRenderer, right, panelTop + 133, innerWidth - half - 6,
                18, Text.translatable("gui.done"), button -> close())).setHelp(tr("hint.done"));
        if (!started) {
            started = true;
            lookUp();
        }
        updateControls();
    }

    private ButtonWidget action(int x, int y, int width, String label, Runnable action) {
        Text translated = tr(label);
        LithothecaTheme.Button button = addDrawableChild(theme.new Button(textRenderer, x, panelTop + y,
                width, 18, translated, ignored -> action.run()));
        button.setHelp(tr("hint." + label));
        return button;
    }

    private Text sourceLabel() {
        return Text.translatable("screen.lithotheca.facet_value", tr("source"), Text.literal(source.displayName()));
    }

    private boolean sourcesOpen() {
        return sourceSelect != null && sourceSelect.selected;
    }

    private void toggleSources() {
        sourceSelect.selected = !sourcesOpen();
        if (!sourcesOpen()) return;
        sourceFirst = 0;
        highlightSource(sources.indexOf(source));
    }

    private void closeSources() {
        if (sourceSelect != null) sourceSelect.selected = false;
    }

    private int sourceMenuY() {
        return sourceSelect.getY() + sourceSelect.getHeight() + 2;
    }

    private int sourceRows() {
        int bottom = Math.min(height - 3, panelTop + PANEL_HEIGHT - 5);
        return Math.min(sources.size(), Math.max(1, (bottom - sourceMenuY()) / SOURCE_ROW_HEIGHT));
    }

    private void scrollSources(int first) {
        int rows = sourceRows();
        sourceFirst = MathHelper.clamp(first, 0, sources.size() - rows);
        sourceHighlight = MathHelper.clamp(sourceHighlight, sourceFirst, sourceFirst + rows - 1);
    }

    private void highlightSource(int index) {
        sourceHighlight = MathHelper.clamp(index, 0, sources.size() - 1);
        if (sourceHighlight < sourceFirst) sourceFirst = sourceHighlight;
        int rows = sourceRows();
        if (sourceHighlight >= sourceFirst + rows) sourceFirst = sourceHighlight - rows + 1;
    }

    private boolean insideSourceMenu(double x, double y) {
        return x >= sourceSelect.getX() && x < sourceSelect.getX() + sourceSelect.getWidth()
                && y >= sourceMenuY() && y < sourceMenuY() + sourceRows() * SOURCE_ROW_HEIGHT;
    }

    private void selectSource(int index) {
        closeSources();
        Source choice = sources.get(index);
        if (choice.equals(source)) return;
        source = choice;
        requestedSource = choice.modId();
        Text label = sourceLabel();
        sourceSelect.setMessage(label);
        sourceSelect.setHelp(tr("hint.source"));
        lookUp();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (!sourcesOpen()) return super.mouseClicked(x, y, button);
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && insideSourceMenu(x, y)) {
            int rows = sourceRows();
            int right = sourceSelect.getX() + sourceSelect.getWidth();
            if (sources.size() > rows && x >= right - LithothecaTheme.DROPDOWN_SCROLLBAR_WIDTH) {
                scrollSources(LithothecaTheme.dropdownScrollTo(y, sourceMenuY() + 1,
                        rows * SOURCE_ROW_HEIGHT - 2, rows, sources.size()));
            } else {
                selectSource(sourceFirst + (int) (y - sourceMenuY()) / SOURCE_ROW_HEIGHT);
            }
        } else {
            closeSources();
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        if (!sourcesOpen()) return super.mouseScrolled(x, y, amount);
        if (amount != 0) scrollSources(sourceFirst + (amount > 0 ? -1 : 1));
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!sourcesOpen()) return super.keyPressed(keyCode, scanCode, modifiers);
        switch (keyCode) {
            case GLFW.GLFW_KEY_UP -> highlightSource(sourceHighlight - 1);
            case GLFW.GLFW_KEY_DOWN -> highlightSource(sourceHighlight + 1);
            case GLFW.GLFW_KEY_HOME -> highlightSource(0);
            case GLFW.GLFW_KEY_END -> highlightSource(sources.size() - 1);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> selectSource(sourceHighlight);
            case GLFW.GLFW_KEY_ESCAPE -> closeSources();
            case GLFW.GLFW_KEY_TAB -> {
                closeSources();
                return super.keyPressed(keyCode, scanCode, modifiers);
            }
            default -> { return false; }
        }
        return true;
    }

    private void lookUp() {
        int revision = ++lookupRevision;
        availableProfile = null;
        if (source == null) {
            notice = tr("no_sources");
        } else if (CatalogueProfiles.status(source.modId()).active()) {
            notice = tr("installed");
        } else {
            notice = tr("checking");
            var game = client;
            LithothecaProfileClient.findByMod(source.modId(), source.modVersion()).whenComplete((result, error) ->
                    game.execute(() -> {
                        if (revision != lookupRevision) return;
                        if (error != null) {
                            notice = tr("unavailable");
                        } else {
                            availableProfile = result.orElse(null);
                            notice = tr(availableProfile == null ? "no_match" : "available");
                        }
                        updateControls();
                    }));
        }
        updateControls();
    }

    private void applyAvailable() {
        String profile = availableProfile;
        Source selected = source;
        if (profile == null || selected == null) return;
        applyProfile(() -> install(profile));
    }

    private void applyCode() {
        String installCode = code.getText().strip().toLowerCase(Locale.ROOT);
        if (!installCode.matches("[a-f0-9]{32}")) return;
        begin("installing");
        code.setText("");
        var game = client;
        LithothecaProfileClient.findByCode(installCode)
                .thenApplyAsync(result -> result.map(this::install))
                .whenComplete((result, error) -> game.execute(() -> {
                    if (error != null) {
                        finish(tr("install_failed"));
                    } else {
                        if (result.isPresent()) finishInstall(result.get());
                        else finish(tr("code_missing"));
                    }
                }));
    }

    private CatalogueProfiles.Status install(String json) {
        try {
            return CatalogueProfiles.importProfile(json);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private void applyProfile(Supplier<CatalogueProfiles.Status> installer) {
        if (busy) return;
        begin("installing");
        var game = client;
        CompletableFuture.supplyAsync(installer).whenComplete((result, error) -> game.execute(() -> {
            if (error == null) finishInstall(result);
            else finish(tr("install_failed"));
        }));
    }

    private void finishInstall(CatalogueProfiles.Status installed) {
        finish(tr("installed"));
        if (client.currentScreen == this) {
            close();
            parent.browseProfile(installed.modId());
        }
    }

    private void chooseProfile() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var filters = stack.pointers(stack.UTF8("*.lithotheca.json"));
            String file = TinyFileDialogs.tinyfd_openFileDialog(tr("import_file").getString(),
                    "", filters, "Lithotheca profile", false);
            if (file != null) importProfileFile(Path.of(file));
        } catch (RuntimeException | LinkageError error) {
            notice = tr("drop_file");
        }
    }

    @Override
    public void filesDragged(List<Path> files) {
        if (files.size() == 1 && files.get(0).getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".lithotheca.json")) {
            importProfileFile(files.get(0));
        } else {
            notice = tr("drop_file");
        }
    }

    private void importProfileFile(Path path) {
        applyProfile(() -> {
            try {
                return CatalogueProfiles.importProfile(path);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private void removeProfile() {
        if (source == null) return;
        try {
            if (CatalogueProfiles.removeProfile(source.modId())) {
                notice = tr("removed");
            }
        } catch (IOException e) {
            notice = tr("remove_failed");
        }
        updateControls();
    }

    private void exportManifest() {
        if (source == null) return;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var filters = stack.pointers(stack.UTF8("*.json"));
            String file = TinyFileDialogs.tinyfd_saveFileDialog(tr("export").getString(),
                    source.modId() + "-block-list.json", filters, "JSON block list");
            if (file != null) {
                exportManifest(source.modId(), Path.of(file));
            }
        } catch (RuntimeException | LinkageError error) {
            notice = tr("export_failed");
        }
    }

    private void exportManifest(String modId, Path file) {
        begin("exporting");
        var game = client;
        CompletableFuture.runAsync(() -> {
            try {
                CatalogueProfiles.exportManifest(modId, file);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }).whenComplete((result, error) -> game.execute(() -> finish(tr(error == null ? "exported" : "export_failed"))));
    }

    private void openWebsite() {
        String suffix = source == null ? "" : "?modId=" + URLEncoder.encode(source.modId(), StandardCharsets.UTF_8)
                + "&modVersion=" + URLEncoder.encode(source.modVersion(), StandardCharsets.UTF_8);
        Util.getOperatingSystem().open(URI.create(WEBSITE + suffix));
    }

    private void begin(String label) {
        ++lookupRevision;
        closeSources();
        busy = true;
        notice = tr(label);
        updateControls();
    }

    private void finish(Text message) {
        busy = false;
        notice = message;
        updateControls();
    }

    private void updateControls() {
        if (sourceSelect != null) sourceSelect.active = !busy;
        apply.active = !busy && availableProfile != null;
        remove.active = !busy && source != null && CatalogueProfiles.status(source.modId()).installed();
        export.active = !busy && source != null;
        useCode.active = !busy && code.getText().strip().toLowerCase(Locale.ROOT).matches("[a-f0-9]{32}");
        importFile.active = !busy;
    }

    @Override
    public void render(DrawContext draw, int mouseX, int mouseY, float delta) {
        theme.backdrop(draw, width, height);
        theme.panel(draw, panelLeft, panelTop, panelWidth, PANEL_HEIGHT);
        theme.heading(draw, textRenderer, title, panelLeft + 14, panelTop + 8, panelWidth - 28, 26);
        draw.drawTextWrapped(textRenderer, notice, panelLeft + 14,
                panelTop + (source == null ? 43 : 158), panelWidth - 28, LithothecaTheme.INK);
        boolean overMenu = sourcesOpen() && insideSourceMenu(mouseX, mouseY);
        super.render(draw, overMenu ? -1 : mouseX, overMenu ? -1 : mouseY, delta);
        if (sourcesOpen()) renderSources(draw, mouseX, mouseY);
    }

    private void renderSources(DrawContext draw, int mouseX, int mouseY) {
        int x = sourceSelect.getX();
        int width = sourceSelect.getWidth();
        int top = sourceMenuY();
        int rows = sourceRows();
        int height = rows * SOURCE_ROW_HEIGHT;
        int contentWidth = width - (sources.size() > rows ? LithothecaTheme.DROPDOWN_SCROLLBAR_WIDTH : 0);
        draw.getMatrices().push();
        draw.getMatrices().translate(0, 0, 400);
        theme.dropdownPanel(draw, x, top, width, height);
        Source hoveredSource = null;
        for (int row = 0; row < rows; row++) {
            int index = sourceFirst + row;
            int y = top + row * SOURCE_ROW_HEIGHT;
            boolean hovered = mouseX >= x && mouseX < x + contentWidth && mouseY >= y && mouseY < y + SOURCE_ROW_HEIGHT;
            if (hovered) hoveredSource = sources.get(index);
            if (hovered || index == sourceHighlight) {
                draw.fill(x + 1, y + 1, x + contentWidth - 1, y + SOURCE_ROW_HEIGHT - 1, LithothecaTheme.SELECTED);
            }
            Text label = LithothecaTheme.fit(textRenderer, Text.literal(sources.get(index).displayName()), contentWidth - 12);
            draw.drawText(textRenderer, label, x + 6, y + 4, LithothecaTheme.INK, false);
        }
        theme.dropdownScrollbar(draw, x + width, top + 1, height - 2, sourceFirst, rows, sources.size());
        if (hoveredSource != null) {
            draw.drawTooltip(textRenderer, List.of(Text.literal(hoveredSource.displayName()),
                    Text.literal(hoveredSource.modId() + " · " + hoveredSource.modVersion())), mouseX, mouseY);
        }
        draw.getMatrices().pop();
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static Text tr(String key) {
        return Text.translatable("screen.lithotheca.profiles." + key);
    }
}
