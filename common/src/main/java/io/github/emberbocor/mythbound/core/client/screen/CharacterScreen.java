package io.github.emberbocor.mythbound.core.client.screen;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.character.PathProgress;
import io.github.emberbocor.mythbound.core.client.ClientState;
import io.github.emberbocor.mythbound.core.client.KeyBindings;
import io.github.emberbocor.mythbound.core.client.render.appearance.PreviewModel;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.client.render.Palette;
import io.github.emberbocor.mythbound.core.data.Icon;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.ResourceDefinition;
import io.github.emberbocor.mythbound.core.data.SkillNode;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import io.github.emberbocor.mythbound.core.network.SetSlotPayload;
import io.github.emberbocor.mythbound.core.network.UnlockNodePayload;
import io.github.emberbocor.mythbound.core.platform.ClientServices;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

/**
 * The character screen: a window in the middle of the screen with an Overview tab (origin and class, an interactive preview, lore,
 * passives and skill slots, changed through a pop-up) and a skill tree tab for the origin and for the class.
 */
public final class CharacterScreen extends Screen {
    static final int PAD = 7;
    static final int MAX_WIDTH = 480;
    static final int MAX_HEIGHT = 300;
    private static final int TAB_WIDTH = 28;
    private static final int TAB_HEIGHT = 32;
    private static final int TAB_OVERLAP = 4;
    private static final int IDENTITY = 24;
    private static final int POPUP_MAX_WIDTH = 250;

    enum Tab {
        OVERVIEW, ORIGIN, CLASS, APPEARANCE
    }

    private final CharacterPreview preview = new CharacterPreview(PreviewModel.Mode.CHARACTER);
    private Tab tab = Tab.OVERVIEW;
    private final EnumMap<Tab, TabButton> tabs = new EnumMap<>(Tab.class);
    private final AppearancePage appearance = new AppearancePage();
    private GuiEventListener restoreFocus;
    private final java.util.Set<Integer> heldKeys = new java.util.HashSet<>();
    private Component lastNotice = Component.empty();
    private final TreePage originTree = new TreePage(PathType.ORIGIN, this::refresh, this::unlock);
    private final TreePage classTree = new TreePage(PathType.CLASS, this::refresh, this::unlock);
    private final DetailView overview = new DetailView();
    private final DetailView options = new DetailView();
    @Nullable
    private PathType popupPath;
    private int popupSlot;

    public CharacterScreen() {
        super(Component.translatable("mythbound.screen.character"));
    }

    public void refresh() {
        rebuildWidgets();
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

    /** Dims the world as the inventory does, without blur. */
    @Override
    public boolean isInGameUi() {
        return true;
    }

    // Layout

    private int windowWidth() {
        return Math.min(width - 12, MAX_WIDTH);
    }

    private int windowHeight() {
        return Math.min(height - 8 - TAB_HEIGHT + TAB_OVERLAP, MAX_HEIGHT);
    }

    private int windowX() {
        return (width - windowWidth()) / 2;
    }

    private int windowY() {
        return (height - windowHeight() - TAB_HEIGHT + TAB_OVERLAP) / 2 + TAB_HEIGHT - TAB_OVERLAP;
    }

    private int tabX(Tab tab) {
        return tab == Tab.APPEARANCE ? windowX() + windowWidth() - TAB_WIDTH
                : windowX() + tab.ordinal() * (TAB_WIDTH + 4);
    }

    private int tabY() {
        return windowY() - TAB_HEIGHT + TAB_OVERLAP;
    }

    private int bodyTop() {
        return windowY() + PAD + IDENTITY + 5;
    }

    private int bodyBottom() {
        return windowY() + windowHeight() - PAD;
    }

    private int previewWidth() {
        return PreviewLayout.characterWidth(windowWidth() - 2 * PAD - 4);
    }

    private int previewX() {
        return windowX() + PAD;
    }

    private int panelX() {
        return previewX() + previewWidth() + 4;
    }

    private int panelWidth() {
        return windowX() + windowWidth() - PAD - panelX();
    }

    @Nullable
    private TreePage page() {
        return switch (tab) {
            case OVERVIEW, APPEARANCE -> null;
            case ORIGIN -> originTree;
            case CLASS -> classTree;
        };
    }

    // Pop-up layout

    private int popupWidth() {
        return Math.min(windowWidth() - 24, POPUP_MAX_WIDTH);
    }

    private List<FormattedCharSequence> popupHint() {
        return MythDraw.wrap(Component.translatable("mythbound.screen.popup.hint." + popupPath.getSerializedName()), popupWidth() - 14);
    }

    private int popupListHeight() {
        int fixed = 19 + popupHint().size() * MythDraw.LINE_HEIGHT + 4 + 5 + 20 + 7;
        int rows = Math.max(1, popupSkills().size());
        return Math.max(26, Math.min(rows * CharacterRows.ROW + 4, windowHeight() - 16 - fixed));
    }

    private int popupHeight() {
        return 19 + popupHint().size() * MythDraw.LINE_HEIGHT + 4 + popupListHeight() + 5 + 20 + 7;
    }

    private int popupX() {
        return windowX() + (windowWidth() - popupWidth()) / 2;
    }

    private int popupY() {
        return windowY() + (windowHeight() - popupHeight()) / 2;
    }

    private int popupListY() {
        return popupY() + 19 + popupHint().size() * MythDraw.LINE_HEIGHT + 4;
    }

    // Widgets and content

    @Override
    protected void rebuildWidgets() {
        restoreFocus = getFocused();
        super.rebuildWidgets();
        restoreFocus = null;
    }

    @Override
    protected void setInitialFocus() {
        if (restoreFocus != null && children().contains(restoreFocus)
                && restoreFocus instanceof AbstractButton button && button.isActive()) {
            setFocused(restoreFocus);
        } else if (tab == Tab.APPEARANCE && minecraft.getLastInputType().isKeyboard()) {
            setFocused(tabs.get(tab));
        } else {
            super.setInitialFocus();
        }
    }

    @Override
    protected void init() {
        preview.pause();
        if (popupPath == null) {
            for (Tab value : Tab.values()) {
                TabButton button = tabs.computeIfAbsent(value, TabButton::new);
                button.setPosition(tabX(value), tabY());
                button.entered = -1;
                addRenderableWidget(button);
            }
        }
        if (tab == Tab.APPEARANCE) {
            appearance.init(windowX(), windowY(), windowWidth(), windowHeight(), this::addWidget);
            return;
        }
        originTree.bounds(windowX(), windowY(), windowWidth(), windowHeight());
        classTree.bounds(windowX(), windowY(), windowWidth(), windowHeight());
        TreePage page = page();
        if (page != null) {
            PathType path = tab == Tab.ORIGIN ? PathType.ORIGIN : PathType.CLASS;
            page.init(this::addRenderableWidget, () -> minecraft.setScreen(new CreationScreen(
                    path == PathType.ORIGIN ? CreationScreen.Mode.ORIGIN : CreationScreen.Mode.CLASS, true)));
            return;
        }
        preview.init(previewX(), bodyTop(), previewWidth(), bodyBottom() - bodyTop(), this::addWidget, popupPath != null);
        buildOverview();
        if (popupPath != null) {
            buildPopup();
        }
    }

    private void buildOverview() {
        overview.bounds(panelX() + 4, bodyTop() + 4, panelWidth() - 6, bodyBottom() - bodyTop() - 8);
        overview.clear();
        for (PathType path : PathType.values()) {
            PathDefinition definition = ClientState.definition(path);
            if (definition != null && !definition.description().getString().isEmpty()) {
                overview.text(Component.translatable("mythbound.screen.lore", definition.name().copy().withColor(accent(path) & 0xFFFFFF),
                        definition.description()), Palette.SOFT);
                overview.gap(3);
            }
        }
        overview.gap(3);
        overview.heading(Component.translatable("mythbound.screen.passives"), Palette.TITLE);
        overview.gap(2);
        int passives = 0;
        for (PathType path : PathType.values()) {
            passives += addPassives(path);
        }
        if (passives == 0) {
            overview.text(Component.translatable("mythbound.screen.none"), Palette.MUTED);
        }
        overview.gap(6);
        overview.heading(Component.translatable("mythbound.screen.active_skills"), Palette.TITLE);
        overview.gap(2);
        int slots = 0;
        for (PathType path : PathType.values()) {
            for (int i = 0; i < ClientState.settings().slots(path); i++) {
                int index = i;
                overview.add(new CharacterRows.SlotRow(path, i, () -> openPopup(path, index)));
                slots++;
            }
        }
        if (slots == 0) {
            overview.text(Component.translatable("mythbound.screen.no_slots"), Palette.MUTED);
        }
    }

    private static int accent(PathType path) {
        return path == PathType.ORIGIN ? Palette.ORIGIN : Palette.CLASS;
    }

    private TreePage tree(PathType path) {
        return path == PathType.ORIGIN ? originTree : classTree;
    }

    /** The resource of the path and its unlocked passive nodes (no stat nodes, no evolution nodes). */
    private int addPassives(PathType path) {
        PathDefinition definition = ClientState.definition(path);
        if (definition == null) {
            return 0;
        }
        int count = 0;
        Component source = Component.translatable("mythbound.screen." + path.getSerializedName());
        ResourceDefinition resource = ClientState.resource(path);
        if (resource != null) {
            overview.add(new CharacterRows.PassiveRow(null, resource.color(), resource.name(), source, accent(path), resource.description()));
            count++;
        }
        SkillTree tree = ClientState.tree(path);
        PathProgress progress = ClientState.character().path(path);
        for (String key : CharacterLogic.activeNodes(tree, progress)) {
            SkillNode node = tree.node(key);
            if (node.size() == SkillNode.Size.LARGE && node.skill().isEmpty() && node.evolution().isEmpty()) {
                Optional<Component> branch = tree(path).branchName(tree, key);
                overview.add(new CharacterRows.PassiveRow(node.icon(), 0, node.name(), branch.orElse(source),
                        branch.isPresent() ? Palette.BRANCH : accent(path), node.description()));
                count++;
            }
        }
        return count;
    }

    // Pop-up

    private void openPopup(PathType path, int slot) {
        popupPath = path;
        popupSlot = slot;
        options.resetScroll();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        rebuildWidgets();
    }

    private void closePopup() {
        popupPath = null;
        rebuildWidgets();
    }

    /** Unlocked active skills of the pop-up's path, in unlock order. */
    private List<String> popupSkills() {
        SkillTree tree = ClientState.tree(popupPath);
        PathProgress progress = ClientState.character().path(popupPath);
        return CharacterLogic.activeNodes(tree, progress).stream().filter(key -> tree.node(key).skill().isPresent()).toList();
    }

    private void buildPopup() {
        int listY = popupListY();
        options.bounds(popupX() + 9, listY + 2, popupWidth() - 16, popupListHeight() - 4);
        options.clear();
        PathProgress progress = ClientState.character().path(popupPath);
        SkillTree tree = ClientState.tree(popupPath);
        int count = ClientState.settings().slots(popupPath);
        List<String> skills = popupSkills();
        if (skills.isEmpty()) {
            options.text(Component.translatable("mythbound.screen.popup.empty." + popupPath.getSerializedName()), Palette.MUTED);
        }
        for (String key : skills) {
            int in = -1;
            for (int i = 0; i < count; i++) {
                if (progress.slot(i).equals(key)) {
                    in = i;
                }
            }
            Component note = in == popupSlot ? Component.translatable("mythbound.screen.popup.here")
                    : in >= 0 ? Component.translatable("mythbound.screen.popup.in_slot", CharacterRows.keyLabel(popupPath, in)) : Component.empty();
            options.add(new CharacterRows.OptionRow(tree.node(key), note, in == popupSlot, () -> assign(key)));
        }
        int buttonWidth = Math.min(80, (popupWidth() - 18) / 2);
        int buttonY = listY + popupListHeight() + 5;
        int right = popupX() + popupWidth() - 7;
        addRenderableWidget(Button.builder(Component.translatable("mythbound.screen.popup.clear"), button -> clearSlot())
                .bounds(right - 2 * buttonWidth - 4, buttonY, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> closePopup())
                .bounds(right - buttonWidth, buttonY, buttonWidth, 20).build());
    }

    /**
     * Puts {@code key} in the pop-up's slot. The server moves a skill out of its old slot, so a swap is two set_slot
     * payloads: the chosen skill into this slot, then this slot's old skill into the chosen skill's old slot.
     */
    private void assign(String key) {
        PathType path = popupPath;
        PathProgress progress = ClientState.character().path(path);
        String current = progress.slot(popupSlot);
        if (!key.equals(current)) {
            int from = -1;
            for (int i = 0; i < ClientState.settings().slots(path); i++) {
                if (progress.slot(i).equals(key)) {
                    from = i;
                }
            }
            ClientServices.PLATFORM.sendToServer(new SetSlotPayload(path, popupSlot, key));
            if (from >= 0 && !current.isEmpty()) {
                ClientServices.PLATFORM.sendToServer(new SetSlotPayload(path, from, current));
            }
        }
        closePopup();
    }

    private void clearSlot() {
        if (!ClientState.character().path(popupPath).slot(popupSlot).isEmpty()) {
            ClientServices.PLATFORM.sendToServer(new SetSlotPayload(popupPath, popupSlot, ""));
        }
        closePopup();
    }

    private void unlock(String key, SkillNode node) {
        PathType path = tab == Tab.ORIGIN ? PathType.ORIGIN : PathType.CLASS;
        if (node.exclusiveGroup().isEmpty()) {
            ClientServices.PLATFORM.sendToServer(new UnlockNodePayload(path, key));
            return;
        }
        minecraft.setScreen(new EvolutionScreen(this, path, key));
    }

    // Rendering

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        boolean modal = popupPath != null;
        int pointerX = modal ? -1 : mouseX;
        int pointerY = modal ? -1 : mouseY;
        for (Tab other : Tab.values()) {
            if (other != tab) {
                drawTab(graphics, other, false);
            }
        }
        MythDraw.panel(graphics, windowX(), windowY(), windowWidth(), windowHeight());
        drawTab(graphics, tab, true);
        List<Component> tooltip = null;
        TreePage page = page();
        if (page != null) {
            tooltip = page.render(graphics, pointerX, pointerY);
            List<Component> detail = page.detailTooltip(pointerX, pointerY);
            if (detail != null) {
                tooltip = detail;
            }
        } else if (tab == Tab.APPEARANCE) {
            appearance.render(graphics, mouseX, mouseY, a);
            Component notice = appearance.notice();
            if (!notice.equals(lastNotice)) {
                lastNotice = notice;
                triggerImmediateNarration(true);
            }
        } else {
            drawOverview(graphics, pointerX, pointerY, a);
            tooltip = overview.tooltip(pointerX, pointerY);
        }
        if (modal) {
            MythDraw.fill(graphics, windowX(), tabY(), windowX() + windowWidth(), windowY() + windowHeight(), 0xA0000000);
            drawPopup(graphics, mouseX, mouseY);
        }
        super.extractRenderState(graphics, mouseX, mouseY, a);
        for (Tab other : Tab.values()) {
            if (!modal && tabs.get(other).showTip()) {
                tooltip = List.of(tabs.get(other).getMessage());
            }
        }
        if (tooltip != null) {
            MythDraw.tooltip(graphics, tooltip, mouseX, mouseY);
        }
    }

    private void drawTab(GuiGraphicsExtractor graphics, Tab tab, boolean selected) {
        String position = tab == Tab.OVERVIEW ? "left" : tab == Tab.APPEARANCE ? "right" : "middle";
        Identifier sprite = Identifier.withDefaultNamespace("advancements/tab_above_" + position + (selected ? "_selected" : ""));
        int x = tabX(tab);
        int y = tabY();
        MythDraw.sprite(graphics, sprite, x, y, TAB_WIDTH, TAB_HEIGHT);
        if (tab == Tab.APPEARANCE) {
            MythDraw.sprite(graphics, AppearancePage.GEAR, x + 6, y + 9, 16, 16);
            return;
        }
        if (tab == Tab.OVERVIEW) {
            if (minecraft.player != null) {
                MythDraw.face(graphics, minecraft.player.getSkin(), x + 6, y + 9, 16);
            }
            return;
        }
        PathDefinition definition = ClientState.definition(tab == Tab.ORIGIN ? PathType.ORIGIN : PathType.CLASS);
        MythDraw.icon(graphics, definition == null ? Icon.item(Identifier.withDefaultNamespace("barrier")) : definition.icon(), x + 6, y + 9, 16);
    }

    private void drawOverview(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        int top = windowY() + PAD;
        int half = (windowWidth() - 2 * PAD - 9) / 2;
        Component name = drawIdentity(graphics, PathType.ORIGIN, windowX() + PAD, top, half, mouseX, mouseY);
        int split = windowX() + PAD + half + 4;
        MythDraw.fill(graphics, split, top + 2, split + 1, top + IDENTITY - 2, 0xFF8B8B8B);
        drawIdentity(graphics, PathType.CLASS, split + 5, top, half, mouseX, mouseY);

        MythDraw.inset(graphics, previewX(), bodyTop(), previewWidth(), bodyBottom() - bodyTop());
        MythDraw.inset(graphics, panelX(), bodyTop(), panelWidth(), bodyBottom() - bodyTop());
        preview.render(graphics, mouseX, mouseY, partial, popupPath != null, null, name);
        overview.render(graphics, mouseX, mouseY);
    }

    /** Logo, name with the branch, and "Origin · Level 44 / 50" for one path. */
    private Component drawIdentity(GuiGraphicsExtractor graphics, PathType path, int x, int y, int width, int mx, int my) {
        PathDefinition definition = ClientState.definition(path);
        PathProgress progress = ClientState.character().path(path);
        MythDraw.inset(graphics, x, y + 1, 22, 22);
        MutableComponent name;
        if (definition == null) {
            MythDraw.icon(graphics, Icon.item(Identifier.withDefaultNamespace("barrier")), x + 3, y + 4, 16);
            name = progress.id().isPresent() ? Component.literal(progress.id().get().toString()) : Component.translatable("mythbound.screen.none");
        } else {
            SkillTree tree = ClientState.tree(path);
            MythDraw.icon(graphics, definition.icon(), x + 3, y + 4, 16);
            name = Component.empty().append(definition.name().copy().withColor(Palette.LABEL & 0xFFFFFF));
            CharacterLogic.form(tree, progress).flatMap(SkillNode::evolution).ifPresent(evolution ->
                    name.append(Component.literal(" · ").append(evolution.name()).withColor(Palette.BRANCH_ON_PANEL & 0xFFFFFF)));
        }
        graphics.text(MythDraw.font(), MythDraw.ellipsize(name, width - 26), x + 26, y + 2, Palette.LABEL, false);
        Component level = definition == null ? CharacterRows.group(path)
                : Component.translatable("mythbound.screen.identity", CharacterRows.group(path), progress.level(), ClientState.settings().maxLevel(path));
        graphics.text(MythDraw.font(), MythDraw.ellipsize(level, width - 26), x + 26, y + 13, Palette.MUTED_ON_PANEL, false);
        if (popupPath == null && MythDraw.width(name) > width - 26 && mx >= x + 26 && mx < x + width
                && my >= y && my < y + 12) {
            MythDraw.tooltip(graphics, List.of(name), mx, my);
        }
        return name;
    }

    private void drawPopup(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x = popupX();
        int y = popupY();
        int width = popupWidth();
        MythDraw.panel(graphics, x, y, width, popupHeight());
        Component title = Component.translatable("mythbound.screen.popup.title", CharacterRows.keyLabel(popupPath, popupSlot),
                CharacterRows.group(popupPath));
        graphics.text(MythDraw.font(), MythDraw.ellipsize(title, width - 14), x + 7, y + 7, Palette.LABEL, false);
        int lineY = y + 19;
        for (FormattedCharSequence line : popupHint()) {
            MythDraw.line(graphics, line, x + 7, lineY, Palette.MUTED_ON_PANEL, false);
            lineY += MythDraw.LINE_HEIGHT;
        }
        MythDraw.inset(graphics, x + 7, popupListY(), width - 14, popupListHeight());
        options.render(graphics, mouseX, mouseY);
    }

    // Input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        double mouseX = event.x();
        double mouseY = event.y();
        if (popupPath != null) {
            if (event.button() == 0) {
                options.clicked(mouseX, mouseY);
            }
            return true;
        }
        if (tab == Tab.APPEARANCE) return false;
        TreePage page = page();
        if (page != null) {
            return page.mouseClicked(mouseX, mouseY, event.button());
        }
        return event.button() == 0 && overview.clicked(mouseX, mouseY);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (popupPath == null && event.button() == 0) {
            TreePage page = page();
            if (page != null && page.mouseDragged(event.x(), event.y(), dx, dy)) {
                return true;
            }
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0) {
            TreePage page = page();
            if (popupPath == null && page != null && page.mouseReleased(event.x(), event.y())) {
                return true;
            }
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (popupPath != null) {
            return options.contains(mouseX, mouseY) && options.scrolled(scrollY);
        }
        TreePage page = page();
        if (page != null) {
            return page.mouseScrolled(mouseX, mouseY, scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        if (tab == Tab.APPEARANCE) {
            return appearance.scroll(mouseX, mouseY, scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        if (overview.contains(mouseX, mouseY)) {
            return overview.scrolled(scrollY);
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (popupPath != null && event.isEscape()) {
            closePopup();
            return true;
        }
        if (KeyBindings.characterScreen() != null && KeyBindings.characterScreen().matches(event)) {
            onClose();
            return true;
        }
        if (getFocused() instanceof AppearanceControl || getFocused() instanceof TabButton) {
            if (event.isSelection() || event.isLeft() || event.isRight()) {
                if (!heldKeys.add(event.key())) return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        heldKeys.remove(event.key());
        return super.keyReleased(event);
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        super.updateNarrationState(output);
        if (tab == Tab.APPEARANCE) output.add(NarratedElementType.HINT, appearance.notice());
    }

    /** The background and selected tab still draw on opposite sides of the panel. */
    private final class TabButton extends AbstractButton {
        private final Tab target;
        private long entered = -1;

        TabButton(Tab target) {
            super(0, 0, TAB_WIDTH, TAB_HEIGHT - TAB_OVERLAP,
                    Component.translatable("mythbound.screen.tab." + target.name().toLowerCase(Locale.ROOT)));
            this.target = target;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (target != tab) {
                tab = target;
                rebuildWidgets();
            }
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mx, int my, float partial) {
            boolean focused = isFocused() && minecraft.getLastInputType().isKeyboard();
            if (focused) MythDraw.frame(graphics, getX(), getY(), getWidth(), getHeight(), 0xFFFFFFFF);
            if (isHovered() || focused) {
                if (entered < 0) entered = Util.getMillis();
            } else {
                entered = -1;
            }
        }

        boolean showTip() {
            return entered >= 0 && (target != Tab.APPEARANCE || Util.getMillis() - entered >= 300);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
