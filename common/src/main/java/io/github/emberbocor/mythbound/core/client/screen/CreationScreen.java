package io.github.emberbocor.mythbound.core.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.client.ClientState;
import io.github.emberbocor.mythbound.core.client.render.appearance.PreviewModel;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.client.render.Palette;
import io.github.emberbocor.mythbound.core.data.DefinitionSet;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import io.github.emberbocor.mythbound.core.network.ChangeChoicePayload;
import io.github.emberbocor.mythbound.core.network.CreateCharacterPayload;
import io.github.emberbocor.mythbound.core.network.ScreenKind;
import io.github.emberbocor.mythbound.core.platform.ClientServices;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

/**
 * The character creation wizard (Origin, Class, Confirm) on the old dirt menu background: a row of choices on top,
 * the player model on the left and the details of the selected choice in tabs on the right, buttons below. In {@link Mode#CREATE} it
 * cannot be closed, and after Confirm it stays open until the server answered; the same screen picks a new origin or
 * class for the change items and for replacing a removed origin or class.
 */
public class CreationScreen extends Screen {
    private static final int MAX_WIDTH = 520;
    private static final int MAX_HEIGHT = 300;
    private static final int HEADER = 24;
    private static final int FOOTER = 20;
    private static final int PAD = 7;
    private static final int GAP = 5;
    private static final int TILE_HEIGHT = 24;
    private static final int TILE_GAP = 3;
    private static final int ARROW = 12;
    private static final int TAB_GAP = 8;
    private static final int TAB_HEIGHT = 13;
    private static final float NAME_SCALE = 1.5F;
    /** Below this model column width the Specialization tab is labelled with its short form. */
    private static final int MIN_PREVIEW = 120;

    public enum Mode {
        CREATE, ORIGIN, CLASS
    }

    private enum Step {
        ORIGIN, CLASS, CONFIRM
    }

    private enum Tab {
        OVERVIEW, SKILLS, EVOLUTION, ORIGIN, CLASS
    }

    /** A choice in the top row; on the confirm step a card without an id that cannot be clicked. */
    private record Tile(@Nullable Identifier id, PathDefinition definition) {
    }

    private final CharacterPreview preview = new CharacterPreview(PreviewModel.Mode.WIZARD);
    private final Mode mode;
    private final boolean replacing;
    private final List<Step> steps = new ArrayList<>();
    private final DetailView details = new DetailView();
    private int step;
    @Nullable
    private Identifier origin;
    @Nullable
    private Identifier clazz;
    private Tab tab = Tab.OVERVIEW;
    @Nullable
    private String branch;
    private int rowScroll;
    /** The next layout scrolls the row to the selected choice: after a selection or a step change, not after scrolling. */
    private boolean revealSelected = true;
    private boolean waiting;
    private List<Tile> tiles = List.of();

    /** @param replacing the current origin or class no longer exists; the change needs no item. */
    public CreationScreen(Mode mode, boolean replacing) {
        super(Component.translatable("mythbound.screen.creation." + mode.name().toLowerCase(Locale.ROOT)));
        this.mode = mode;
        this.replacing = replacing;
        if (mode != Mode.CLASS) {
            steps.add(Step.ORIGIN);
        }
        if (mode != Mode.ORIGIN) {
            steps.add(Step.CLASS);
        }
        steps.add(Step.CONFIRM);
    }

    public Mode mode() {
        return mode;
    }

    /** The server sent the character: after Confirm the wizard closes once the character exists, else it can be used again. */
    public void characterUpdated() {
        if (!waiting) {
            return;
        }
        waiting = false;
        if (ClientState.character().created()) {
            onClose();
        } else {
            rebuildWidgets();
        }
    }

    private Step current() {
        return steps.get(step);
    }

    private DefinitionSet defs() {
        return ClientState.definitions();
    }

    private boolean noContent() {
        return defs().origins().isEmpty() || defs().classes().isEmpty();
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return mode != Mode.CREATE || noContent();
    }

    @Override
    public void tick() {
        super.tick();
        preview.tick();
    }

    @Override
    public void removed() {
        preview.close();
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // Layout: header (title, step), panel (choice row, preview and details), footer (evolution link, buttons)

    private int frameWidth() {
        return Math.min(width - 12, MAX_WIDTH);
    }

    private int frameX() {
        return (width - frameWidth()) / 2;
    }

    private int frameHeight() {
        return Math.min(height - 8, MAX_HEIGHT);
    }

    private int frameY() {
        return (height - frameHeight()) / 2;
    }

    private int panelY() {
        return frameY() + HEADER;
    }

    private int footerY() {
        return frameY() + frameHeight() - FOOTER;
    }

    private int panelBottom() {
        return footerY() - 4;
    }

    private int innerX() {
        return frameX() + PAD;
    }

    private int innerWidth() {
        return frameWidth() - 2 * PAD;
    }

    private int rowY() {
        return panelY() + PAD;
    }

    private int mainY() {
        return rowY() + TILE_HEIGHT + GAP;
    }

    private int mainBottom() {
        return panelBottom() - PAD;
    }

    /**
     * About 36 % for the model, less when the widest tab row would not fit the details otherwise; the same on every
     * step. On narrow screens the short Specialization label keeps the model column from shrinking.
     */
    private int previewWidth() {
        return previewWidth(specializationLabel());
    }

    private int previewWidth(Component specialization) {
        int tabs = 2 * TAB_GAP + MythDraw.width(tabLabel(Tab.OVERVIEW)) + MythDraw.width(tabLabel(Tab.SKILLS))
                + Math.max(MythDraw.width(Component.translatable("mythbound.screen.tab.evolution")), MythDraw.width(specialization));
        return PreviewLayout.wizardWidth(innerWidth() - GAP, tabs);
    }

    private Component specializationLabel() {
        Component full = Component.translatable("mythbound.screen.tab.specialization");
        return previewWidth(full) >= MIN_PREVIEW ? full : Component.translatable("mythbound.screen.tab.specialization.short");
    }

    private int detailX() {
        return innerX() + previewWidth() + GAP;
    }

    private int detailWidth() {
        return innerX() + innerWidth() - detailX();
    }

    private boolean hasName() {
        return current() != Step.CONFIRM;
    }

    private int tabsY() {
        return mainY() + (hasName() ? 33 : 6);
    }

    private int contentY() {
        return tabsY() + TAB_HEIGHT + 4;
    }

    private int nextWidth() {
        return Math.clamp(frameWidth() / 5, 70, 100);
    }

    private int backWidth() {
        return Math.clamp(frameWidth() / 6, 60, 80);
    }

    // Tabs

    private List<Tab> tabs() {
        if (current() != Step.CONFIRM) {
            return List.of(Tab.OVERVIEW, Tab.SKILLS, Tab.EVOLUTION);
        }
        List<Tab> tabs = new ArrayList<>();
        if (mode != Mode.CLASS) {
            tabs.add(Tab.ORIGIN);
        }
        if (mode != Mode.ORIGIN) {
            tabs.add(Tab.CLASS);
        }
        return tabs;
    }

    private Component tabLabel(Tab tab) {
        if (tab == Tab.EVOLUTION && current() == Step.CLASS) {
            return specializationLabel();
        }
        return Component.translatable("mythbound.screen.tab." + tab.name().toLowerCase(Locale.ROOT));
    }

    // Share the same truncated width between paint and hit testing on narrow translations.
    private int tabWidth(Tab target) {
        int available = detailWidth() - 14 - (tabs().size() - 1) * TAB_GAP;
        int total = 0;
        for (Tab each : tabs()) total += MythDraw.width(tabLabel(each));
        int actual = MythDraw.width(tabLabel(target));
        return total <= available ? actual : actual * available / total;
    }

    private void leaveEvolution() {
        if (current() == Step.ORIGIN && tab == Tab.EVOLUTION) {
            PathDefinition chosen = definition(PathType.ORIGIN);
            preview.leaveEvolution(chosen == null ? null : origin, chosen, tree(chosen), branch);
        }
    }

    private void selectTab(Tab selected) {
        if (tab != selected) {
            leaveEvolution();
            tab = selected;
            details.resetScroll();
            click();
            rebuildWidgets();
        }
    }

    // Choices

    private static PathType path(Step step) {
        return step == Step.ORIGIN ? PathType.ORIGIN : PathType.CLASS;
    }

    @Nullable
    private Identifier selected(PathType path) {
        return path == PathType.ORIGIN ? origin : clazz;
    }

    @Nullable
    private PathDefinition definition(PathType path) {
        Identifier id = selected(path);
        return id == null ? null : defs().paths(path).get(id);
    }

    @Nullable
    private SkillTree tree(@Nullable PathDefinition definition) {
        return definition == null ? null : defs().trees().get(definition.tree());
    }

    private void select(PathType path, Identifier id) {
        if (path == PathType.ORIGIN) {
            origin = id;
        } else {
            clazz = id;
        }
        branch = null;
        revealSelected = true;
        details.resetScroll();
    }

    private boolean ready() {
        return switch (mode) {
            case CREATE -> origin != null && clazz != null;
            case ORIGIN -> origin != null;
            case CLASS -> clazz != null;
        };
    }

    private void changeStep(int delta) {
        leaveEvolution();
        step += delta;
        rowScroll = 0;
        revealSelected = true;
        tab = tabs().getFirst();
        branch = null;
        details.resetScroll();
        rebuildWidgets();
    }

    private void next() {
        if (current() != Step.CONFIRM) {
            changeStep(1);
            return;
        }
        if (!ready()) {
            return;
        }
        switch (mode) {
            case CREATE -> {
                waiting = true;
                ClientServices.PLATFORM.sendToServer(new CreateCharacterPayload(origin, clazz));
                rebuildWidgets();
            }
            case ORIGIN -> {
                ClientServices.PLATFORM.sendToServer(new ChangeChoicePayload(ScreenKind.CHANGE_ORIGIN, origin.toString()));
                onClose();
            }
            case CLASS -> {
                ClientServices.PLATFORM.sendToServer(new ChangeChoicePayload(ScreenKind.CHANGE_CLASS, clazz.toString()));
                onClose();
            }
        }
    }

    private void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    // Choice row

    private static int tileWidth(PathDefinition definition) {
        int name = MythDraw.width(definition.name()) + 12;
        return 26 + Math.max(name, MythDraw.width(definition.subtitle())) + 6;
    }

    private boolean rowOverflows() {
        int total = -TILE_GAP;
        for (Tile tile : tiles) {
            total += tileWidth(tile.definition()) + TILE_GAP;
        }
        return total > innerWidth();
    }

    private int tilesX() {
        return innerX() + (rowOverflows() ? ARROW + TILE_GAP : 0);
    }

    private int tilesRight() {
        return innerX() + innerWidth() - (rowOverflows() ? ARROW + TILE_GAP : 0);
    }

    /** The x of each tile from {@link #rowScroll} on, or -1 when it is scrolled away or does not fit completely. */
    private int[] tileXs() {
        int[] xs = new int[tiles.size()];
        int x = tilesX();
        for (int i = 0; i < tiles.size(); i++) {
            int tileWidth = tileWidth(tiles.get(i).definition());
            xs[i] = i < rowScroll || x + tileWidth > tilesRight() ? -1 : x;
            if (i >= rowScroll) {
                x += tileWidth + TILE_GAP;
            }
        }
        return xs;
    }

    private boolean lastTileVisible() {
        int[] xs = tileXs();
        return xs.length == 0 || xs[xs.length - 1] >= 0;
    }

    private void scrollRow(int delta) {
        if (delta < 0 && rowScroll > 0 || delta > 0 && !lastTileVisible()) {
            rowScroll += delta;
            rebuildWidgets();
        }
    }

    private List<Tile> buildTiles() {
        if (current() != Step.CONFIRM) {
            PathType path = path(current());
            return defs().sorted(path).stream().map(id -> new Tile(id, defs().paths(path).get(id))).toList();
        }
        List<Tile> cards = new ArrayList<>();
        for (PathType path : PathType.values()) {
            PathDefinition definition = definition(path);
            if (definition != null && (mode == Mode.CREATE || (mode == Mode.ORIGIN) == (path == PathType.ORIGIN))) {
                cards.add(new Tile(null, definition));
            }
        }
        return cards;
    }

    /** Keeps the scroll in range and, when {@link #revealSelected}, scrolls the row so that the selected choice is completely visible. */
    private void layoutRow() {
        if (!rowOverflows()) {
            rowScroll = 0;
            return;
        }
        rowScroll = Math.clamp(rowScroll, 0, tiles.size() - 1);
        if (!revealSelected) {
            return;
        }
        Identifier chosen = current() == Step.CONFIRM ? null : selected(path(current()));
        for (int i = 0; i < tiles.size(); i++) {
            if (tiles.get(i).id() != null && tiles.get(i).id().equals(chosen)) {
                rowScroll = Math.min(rowScroll, i);
                while (tileXs()[i] < 0 && rowScroll < i) {
                    rowScroll++;
                }
            }
        }
    }

    @Override
    protected void init() {
        Step current = current();
        if (current != Step.CONFIRM) {
            PathType path = path(current);
            List<Identifier> ids = defs().sorted(path);
            if (selected(path) == null && !ids.isEmpty()) {
                select(path, ids.getFirst());
            }
        }
        if (!tabs().contains(tab)) {
            tab = tabs().getFirst();
        }
        tiles = buildTiles();
        layoutRow();
        revealSelected = false;
        if (rowOverflows()) {
            Button left = addRenderableWidget(Button.builder(Component.literal("<"), button -> scrollRow(-1))
                    .bounds(innerX(), rowY(), ARROW, TILE_HEIGHT).build());
            left.active = rowScroll > 0;
            Button right = addRenderableWidget(Button.builder(Component.literal(">"), button -> scrollRow(1))
                    .bounds(innerX() + innerWidth() - ARROW, rowY(), ARROW, TILE_HEIGHT).build());
            right.active = !lastTileVisible();
        }

        int right = frameX() + frameWidth();
        boolean last = current == Step.CONFIRM;
        Button next = addRenderableWidget(Button.builder(last ? Component.translatable("mythbound.screen.confirm") : CommonComponents.GUI_CONTINUE,
                button -> next()).bounds(right - nextWidth(), footerY(), nextWidth(), FOOTER).build());
        next.active = !waiting && (last ? ready() : selected(path(current)) != null);
        if (step > 0) {
            Button back = addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> changeStep(-1))
                    .bounds(right - nextWidth() - 4 - backWidth(), footerY(), backWidth(), FOOTER).build());
            back.active = !waiting;
        } else if (mode != Mode.CREATE) {
            addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose())
                    .bounds(right - nextWidth() - 4 - backWidth(), footerY(), backWidth(), FOOTER).build());
        }
        preview.init(innerX(), mainY(), previewWidth(), mainBottom() - mainY(), this::addWidget, waiting);
        buildDetails();
    }

    // Details

    private void buildDetails() {
        details.bounds(detailX() + 6, contentY(), detailWidth() - 9, mainBottom() - 4 - contentY());
        details.clear();
        if (noContent()) {
            details.text(Component.translatable("mythbound.screen.no_content"), Palette.BAD);
            return;
        }
        Step current = current();
        if (current != Step.CONFIRM) {
            PathDefinition definition = definition(path(current));
            if (definition == null) {
                return;
            }
            SkillTree tree = tree(definition);
            switch (tab) {
                case SKILLS -> PathPages.skills(details, tree);
                case EVOLUTION -> PathPages.evolution(details, definition, tree, branch, this::selectBranch);
                default -> PathPages.overview(details, definition, mode == Mode.CREATE);
            }
            return;
        }
        if (mode != Mode.CREATE) {
            details.text(Component.translatable(replacing ? "mythbound.screen.replace_note" : "mythbound.screen.change_warning"), Palette.WARNING);
            details.gap(4);
        }
        PathDefinition definition = definition(tab == Tab.ORIGIN ? PathType.ORIGIN : PathType.CLASS);
        if (definition != null) {
            PathPages.overview(details, definition, true);
        }
    }

    private void selectBranch(String key) {
        if (!key.equals(branch)) {
            branch = key;
            click();
            rebuildWidgets();
        }
    }

    // Rendering

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        MythDraw.dirtBackground(graphics, width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        MythDraw.centered(graphics, title, width / 2, frameY(), 0xFFFFFFFF);
        Component stepLabel = Component.translatable("mythbound.screen.step", step + 1, steps.size(),
                Component.translatable("mythbound.screen.step." + current().name().toLowerCase(Locale.ROOT)));
        MythDraw.centered(graphics, stepLabel, width / 2, frameY() + 11, 0xFFB0B0B0);
        MythDraw.panel(graphics, frameX(), panelY(), frameWidth(), panelBottom() - panelY());
        MythDraw.inset(graphics, innerX(), mainY(), previewWidth(), mainBottom() - mainY());
        MythDraw.inset(graphics, detailX(), mainY(), detailWidth(), mainBottom() - mainY());

        super.extractRenderState(graphics, mouseX, mouseY, a);

        drawTiles(graphics, mouseX, mouseY);
        Identifier candidate = mode == Mode.CLASS ? ClientState.character().path(PathType.ORIGIN).id().orElse(null) : origin;
        PathDefinition chosen = candidate == null ? null : defs().origins().get(candidate);
        preview.wizard(chosen == null ? null : candidate, chosen, tree(chosen),
                current() == Step.ORIGIN && tab == Tab.EVOLUTION, branch);
        preview.render(graphics, mouseX, mouseY, a, waiting,
                chosen == null ? Component.translatable("mythbound.screen.none") : chosen.name());
        drawDetailHeader(graphics, mouseX, mouseY);
        details.render(graphics, mouseX, mouseY);
    }

    private void drawTiles(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int[] xs = tileXs();
        Identifier chosen = current() == Step.CONFIRM ? null : selected(path(current()));
        for (int i = 0; i < tiles.size(); i++) {
            if (xs[i] < 0) {
                continue;
            }
            Tile tile = tiles.get(i);
            int x = xs[i];
            int y = rowY();
            int tileWidth = tileWidth(tile.definition());
            boolean selected = tile.id() != null && tile.id().equals(chosen);
            boolean hovered = tile.id() != null && !waiting && mouseX >= x && mouseX < x + tileWidth && mouseY >= y && mouseY < y + TILE_HEIGHT;
            MythDraw.choice(graphics, x, y, tileWidth, TILE_HEIGHT, !waiting || selected, hovered, selected);
            MythDraw.icon(graphics, tile.definition().icon(), x + 4, y + 4, 16);
            boolean subtitle = !tile.definition().subtitle().getString().isEmpty();
            int nameY = subtitle ? y + 3 : y + 8;
            MythDraw.text(graphics, tile.definition().name(), x + 24, nameY, selected ? Palette.TITLE : 0xFFFFFFFF);
            if (subtitle) {
                MythDraw.text(graphics, tile.definition().subtitle(), x + 24, y + 13, 0xFFC8C8C8);
            }
            if (selected) {
                MythDraw.text(graphics, Component.literal("✔"), x + tileWidth - 11, nameY, Palette.TITLE);
            }
        }
    }

    private void drawDetailHeader(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x = detailX() + 6;
        int right = detailX() + detailWidth() - 6;
        if (hasName() && !noContent()) {
            PathDefinition definition = definition(path(current()));
            if (definition != null) {
                float scale = Math.min(NAME_SCALE, (right - x) / (float) Math.max(1, MythDraw.width(definition.name())));
                MythDraw.scaled(graphics, definition.name(), x, mainY() + 6, scale, Palette.TITLE, true);
                MythDraw.line(graphics, MythDraw.ellipsize(definition.subtitle(), right - x), x, mainY() + 20, Palette.SOFT, true);
            }
        }
        int tabX = x;
        int y = tabsY();
        for (Tab each : tabs()) {
            Component label = tabLabel(each);
            int labelWidth = tabWidth(each);
            boolean active = each == tab;
            boolean hovered = !waiting && mouseX >= tabX - 2 && mouseX < tabX + labelWidth + 2 && mouseY >= y - 2 && mouseY < y + TAB_HEIGHT;
            MythDraw.line(graphics, MythDraw.ellipsize(label, labelWidth), tabX, y + 1,
                    active ? Palette.TITLE : hovered ? 0xFFFFFFFF : Palette.MUTED, true);
            if (hovered && labelWidth < MythDraw.width(label)) MythDraw.tooltip(graphics, List.of(label), mouseX, mouseY);
            if (active) {
                MythDraw.fill(graphics, tabX - 1, y + TAB_HEIGHT - 2, tabX + labelWidth + 1, y + TAB_HEIGHT, Palette.TITLE);
            }
            tabX += labelWidth + TAB_GAP;
        }
        MythDraw.fill(graphics, x, y + TAB_HEIGHT, right, y + TAB_HEIGHT + 1, Palette.RULE);
    }

    // Input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() != 0 || waiting) {
            return false;
        }
        double mouseX = event.x();
        double mouseY = event.y();
        if (current() != Step.CONFIRM && mouseY >= rowY() && mouseY < rowY() + TILE_HEIGHT) {
            int[] xs = tileXs();
            for (int i = 0; i < tiles.size(); i++) {
                Tile tile = tiles.get(i);
                if (tile.id() != null && xs[i] >= 0 && mouseX >= xs[i] && mouseX < xs[i] + tileWidth(tile.definition())) {
                    if (!tile.id().equals(selected(path(current())))) {
                        select(path(current()), tile.id());
                        click();
                        rebuildWidgets();
                    }
                    return true;
                }
            }
        }
        int tabX = detailX() + 6;
        for (Tab each : tabs()) {
            int labelWidth = tabWidth(each);
            if (mouseX >= tabX - 2 && mouseX < tabX + labelWidth + 2 && mouseY >= tabsY() - 2 && mouseY < tabsY() + TAB_HEIGHT) {
                selectTab(each);
                return true;
            }
            tabX += labelWidth + TAB_GAP;
        }
        return details.clicked(mouseX, mouseY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (details.contains(mouseX, mouseY)) {
            return details.scrolled(scrollY);
        }
        if (rowOverflows() && mouseY >= rowY() && mouseY < rowY() + TILE_HEIGHT) {
            scrollRow(scrollY > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
