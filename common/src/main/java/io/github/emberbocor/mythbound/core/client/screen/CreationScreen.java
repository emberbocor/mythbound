package io.github.emberbocor.mythbound.core.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.client.ClientState;
import io.github.emberbocor.mythbound.core.client.render.EntityPreview;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.client.render.Palette;
import io.github.emberbocor.mythbound.core.data.AbilityEntry;
import io.github.emberbocor.mythbound.core.data.DefinitionSet;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.ResourceDefinition;
import io.github.emberbocor.mythbound.core.data.SkillNode;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import io.github.emberbocor.mythbound.core.network.ChangeChoicePayload;
import io.github.emberbocor.mythbound.core.network.CreateCharacterPayload;
import io.github.emberbocor.mythbound.core.network.ScreenKind;
import io.github.emberbocor.mythbound.core.platform.ClientServices;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * The character creation wizard (Origin, Class, Confirm) on the old dirt menu background. In {@link Mode#CREATE} it
 * cannot be closed, and after Confirm it stays open until the server answered; the same screen picks a new origin or
 * class for the change items and for replacing a removed origin or class.
 */
public class CreationScreen extends Screen {
    private static final int TOP = 32;
    private static final int BOTTOM = 30;
    private static final int PAD = 7;
    private static final int GAP = 4;
    private static final int LABEL_HEIGHT = 11;
    private static final int ROW = 22;

    public enum Mode {
        CREATE, ORIGIN, CLASS
    }

    private enum Step {
        ORIGIN, CLASS, CONFIRM
    }

    private final Mode mode;
    private final boolean replacing;
    private final List<Step> steps = new ArrayList<>();
    private int step;
    @Nullable
    private Identifier origin;
    @Nullable
    private Identifier clazz;
    private int listScroll;
    private int detailScroll;
    private boolean waiting;
    private final List<DetailLine> details = new ArrayList<>();
    private List<StatPreview.Row> stats = List.of();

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

    @Override
    public boolean shouldCloseOnEsc() {
        return mode != Mode.CREATE || defs().origins().isEmpty() || defs().classes().isEmpty();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // Layout

    private int panelX() {
        return 6;
    }

    private int panelWidth() {
        return width - 12;
    }

    private int contentX() {
        return panelX() + PAD;
    }

    private int contentWidth() {
        return panelWidth() - 2 * PAD;
    }

    private int insetTop() {
        return TOP + PAD + LABEL_HEIGHT;
    }

    private int insetBottom() {
        return height - BOTTOM - PAD;
    }

    private int listWidth() {
        return Math.clamp(contentWidth() * 22 / 100, 72, 140);
    }

    private int middleWidth() {
        return Math.clamp(contentWidth() * 34 / 100, 126, 180);
    }

    /** The column with the preview and the stats: in the middle, or on the left for the confirm step. */
    private int middleX() {
        return current() == Step.CONFIRM ? contentX() : contentX() + listWidth() + GAP;
    }

    private int detailX() {
        return middleX() + middleWidth() + GAP;
    }

    private int detailWidth() {
        return contentX() + contentWidth() - detailX();
    }

    private int statsHeight() {
        return StatPreview.height() + 8;
    }

    private int statsTop() {
        return insetBottom() - statsHeight();
    }

    private int previewBottom() {
        return statsTop() - LABEL_HEIGHT;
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
            int visible = Math.max(1, (insetBottom() - insetTop() - 8 + 2) / ROW);
            listScroll = Math.max(0, Math.min(listScroll, ids.size() - visible));
            for (int i = listScroll; i < Math.min(ids.size(), listScroll + visible); i++) {
                Identifier id = ids.get(i);
                PathDefinition definition = defs().paths(path).get(id);
                Component label = id.equals(selected(path)) ? definition.name().copy().withStyle(ChatFormatting.YELLOW) : definition.name();
                Button button = addRenderableWidget(Button.builder(label, pressed -> {
                    select(path, id);
                    rebuildWidgets();
                }).bounds(contentX() + 4, insetTop() + 4 + (i - listScroll) * ROW, listWidth() - 8, 20).build());
                button.active = !waiting;
            }
        }
        int buttonY = height - BOTTOM + 5;
        if (step > 0) {
            Button back = addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> {
                step--;
                listScroll = 0;
                detailScroll = 0;
                rebuildWidgets();
            }).bounds(panelX(), buttonY, 80, 20).build());
            back.active = !waiting;
        } else if (mode != Mode.CREATE) {
            addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose()).bounds(panelX(), buttonY, 80, 20).build());
        }
        boolean last = current == Step.CONFIRM;
        Button next = addRenderableWidget(Button.builder(last ? Component.translatable("mythbound.screen.confirm") : CommonComponents.GUI_CONTINUE,
                button -> next()).bounds(panelX() + panelWidth() - 100, buttonY, 100, 20).build());
        next.active = !waiting && (last ? ready() : selected(path(current)) != null);
        buildDetails();
        stats = StatPreview.rows(previewPassives());
    }

    private static PathType path(Step step) {
        return step == Step.ORIGIN ? PathType.ORIGIN : PathType.CLASS;
    }

    @Nullable
    private Identifier selected(PathType path) {
        return path == PathType.ORIGIN ? origin : clazz;
    }

    private void select(PathType path, Identifier id) {
        if (path == PathType.ORIGIN) {
            origin = id;
        } else {
            clazz = id;
        }
        detailScroll = 0;
    }

    private boolean ready() {
        return switch (mode) {
            case CREATE -> origin != null && clazz != null;
            case ORIGIN -> origin != null;
            case CLASS -> clazz != null;
        };
    }

    private void next() {
        if (current() != Step.CONFIRM) {
            step++;
            listScroll = 0;
            detailScroll = 0;
            rebuildWidgets();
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

    // Stats

    /**
     * Origin and class as the stats show them: the chosen or viewed one at level 1; on step 1 of the creation the class
     * is not counted yet; when changing one path the other counts as the player has it now.
     */
    private List<PassiveAbility> previewPassives() {
        List<PassiveAbility> passives = new ArrayList<>();
        for (PathType path : PathType.values()) {
            boolean changing = mode == Mode.CREATE || (mode == Mode.ORIGIN) == (path == PathType.ORIGIN);
            if (changing) {
                Identifier id = selected(path);
                boolean counted = path == PathType.ORIGIN || current() != Step.ORIGIN;
                PathDefinition definition = id == null ? null : defs().paths(path).get(id);
                if (counted && definition != null) {
                    passives.addAll(StatPreview.levelOne(definition, defs().trees().get(definition.tree())));
                }
            } else {
                passives.addAll(CharacterLogic.passives(ClientState.definition(path), ClientState.tree(path), ClientState.character().path(path)));
            }
        }
        return passives;
    }

    // Details

    private record DetailLine(@Nullable FormattedCharSequence text, int color, List<ItemStack> items) {
    }

    private void buildDetails() {
        details.clear();
        int width = detailWidth() - 10;
        if (defs().origins().isEmpty() || defs().classes().isEmpty()) {
            text(Component.translatable("mythbound.screen.no_content"), Palette.BAD, width);
            return;
        }
        Step current = current();
        if (current == Step.CONFIRM) {
            if (mode != Mode.CLASS && origin != null) {
                describe(PathType.ORIGIN, origin, width, true);
            }
            if (mode != Mode.ORIGIN && clazz != null) {
                describe(PathType.CLASS, clazz, width, true);
            }
            if (mode != Mode.CREATE) {
                text(Component.translatable(replacing ? "mythbound.screen.replace_note" : "mythbound.screen.change_warning"), Palette.WARNING, width);
            }
            return;
        }
        Identifier id = selected(path(current));
        if (id != null) {
            describe(path(current), id, width, false);
        }
    }

    private void describe(PathType path, Identifier id, int width, boolean summary) {
        PathDefinition definition = defs().paths(path).get(id);
        if (definition == null) {
            return;
        }
        SkillTree tree = defs().trees().get(definition.tree());
        text(Component.translatable("mythbound.screen." + path.getSerializedName()).append(": ").append(definition.name()), Palette.TITLE, width);
        if (!summary) {
            text(definition.description(), Palette.TEXT, width);
        }
        List<Component> abilities = definition.abilities().stream().flatMap(entry -> entry.description().stream()).toList();
        if (!abilities.isEmpty()) {
            heading("mythbound.screen.abilities");
            abilities.forEach(line -> text(Component.literal("+ ").append(line), Palette.GOOD, width));
        }
        List<Component> weaknesses = definition.weaknesses().stream().map(AbilityEntry::description).flatMap(Optional::stream).toList();
        heading("mythbound.screen.weaknesses");
        if (weaknesses.isEmpty()) {
            text(Component.translatable("mythbound.screen.none"), Palette.MUTED, width);
        }
        weaknesses.forEach(line -> text(Component.literal("− ").append(line), Palette.BAD, width));
        ResourceDefinition resource = definition.resource().map(defs().resources()::get).orElse(null);
        if (resource != null) {
            text(Component.translatable("mythbound.screen.resource", resource.name()), Palette.TEXT, width);
        }
        if (!summary && tree != null) {
            List<Component> skills = new ArrayList<>();
            tree.nodes().values().stream().filter(node -> node.skill().isPresent())
                    .forEach(node -> skills.add(Component.translatable("mythbound.screen.skill_level", node.name(), node.level())));
            if (!skills.isEmpty()) {
                heading("mythbound.screen.skills");
                skills.forEach(line -> text(line, Palette.SKILL, width));
            }
            heading("mythbound.screen.evolution");
            Map<Integer, List<SkillNode>> evolutions = CharacterLogic.evolutionsByLevel(tree);
            if (evolutions.isEmpty()) {
                text(Component.translatable("mythbound.screen.none"), Palette.MUTED, width);
            }
            evolutions.forEach((level, nodes) -> {
                Component names = Component.empty();
                for (int i = 0; i < nodes.size(); i++) {
                    names = names.copy().append(i == 0 ? Component.empty() : Component.literal(" / ")).append(nodes.get(i).evolution().orElseThrow().name());
                }
                text(Component.translatable(nodes.size() > 1 ? "mythbound.screen.evolution_choice" : "mythbound.screen.evolution_stage", level, names),
                        Palette.EVOLUTION, width);
            });
        }
        List<ItemStack> kit = definition.starterKit().stream().map(ItemStackTemplate::create).toList();
        if (!kit.isEmpty() && (mode == Mode.CREATE || summary)) {
            heading("mythbound.screen.starter_kit");
            int perRow = Math.max(1, width / 18);
            for (int i = 0; i < kit.size(); i += perRow) {
                details.add(new DetailLine(null, 0, kit.subList(i, Math.min(kit.size(), i + perRow))));
            }
        }
        details.add(new DetailLine(FormattedCharSequence.EMPTY, 0, List.of()));
    }

    private void heading(String key) {
        details.add(new DetailLine(Component.translatable(key).withStyle(ChatFormatting.UNDERLINE).getVisualOrderText(), 0xFFFFFFFF, List.of()));
    }

    private void text(Component text, int color, int width) {
        for (FormattedCharSequence line : MythDraw.wrap(text, width)) {
            details.add(new DetailLine(line, color, List.of()));
        }
    }

    private int lineHeight(DetailLine line) {
        return line.items().isEmpty() ? MythDraw.LINE_HEIGHT : 18;
    }

    // Rendering and input

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        MythDraw.dirtBackground(graphics, width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        MythDraw.centered(graphics, title, width / 2, 8, 0xFFFFFFFF);
        Component stepLabel = Component.translatable("mythbound.screen.step", step + 1, steps.size(),
                Component.translatable("mythbound.screen.step." + current().name().toLowerCase(Locale.ROOT)));
        MythDraw.centered(graphics, stepLabel, width / 2, 19, 0xFFB0B0B0);
        MythDraw.panel(graphics, panelX(), TOP, panelWidth(), height - TOP - BOTTOM);
        int labelY = TOP + PAD + 1;
        if (current() != Step.CONFIRM) {
            MythDraw.label(graphics, Component.translatable("mythbound.screen.list." + path(current()).getSerializedName()), contentX() + 1, labelY, Palette.LABEL);
            MythDraw.inset(graphics, contentX(), insetTop(), listWidth(), insetBottom() - insetTop());
        }
        int middle = middleX();
        MythDraw.label(graphics, Component.translatable("mythbound.screen.preview"), middle + 1, labelY, Palette.LABEL);
        MythDraw.inset(graphics, middle, insetTop(), middleWidth(), previewBottom() - GAP - insetTop());
        MythDraw.label(graphics, Component.translatable("mythbound.screen.stats"), middle + 1, statsTop() - LABEL_HEIGHT + 2, Palette.LABEL);
        MythDraw.inset(graphics, middle, statsTop(), middleWidth(), statsHeight());
        MythDraw.label(graphics, Component.translatable(current() == Step.CONFIRM ? "mythbound.screen.summary" : "mythbound.screen.details"),
                detailX() + 1, labelY, Palette.LABEL);
        MythDraw.inset(graphics, detailX(), insetTop(), detailWidth(), insetBottom() - insetTop());

        super.extractRenderState(graphics, mouseX, mouseY, a);

        if (minecraft.player != null) {
            int previewTop = insetTop() + 2;
            int previewHeight = previewBottom() - GAP - 2 - previewTop;
            int size = (int) Math.max(8, Math.min((previewHeight - 6) / 2.1, (middleWidth() - 8) / 1.2));
            EntityPreview.rotating(graphics, minecraft.player, middle + 2, previewTop, middle + middleWidth() - 2, previewTop + previewHeight, size);
        }
        StatPreview.render(graphics, stats, middle + 5, statsTop() + 5, middleWidth() - 10);
        int x = detailX();
        int top = insetTop();
        int bottom = insetBottom();
        MythDraw.scissor(graphics, x + 2, top + 2, x + detailWidth() - 2, bottom - 2);
        int y = top + 5 - detailScroll;
        for (DetailLine line : details) {
            if (line.text() != null) {
                MythDraw.line(graphics, line.text(), x + 5, y, line.color(), true);
            } else {
                for (int i = 0; i < line.items().size(); i++) {
                    MythDraw.itemWithCount(graphics, line.items().get(i), x + 5 + i * 18, y);
                }
            }
            y += lineHeight(line);
        }
        MythDraw.endScissor(graphics);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= detailX()) {
            int total = details.stream().mapToInt(this::lineHeight).sum();
            int max = Math.max(0, total - (insetBottom() - insetTop()) + 10);
            detailScroll = Math.max(0, Math.min(max, detailScroll - (int) (scrollY * 12)));
            return true;
        }
        if (current() != Step.CONFIRM && mouseX < contentX() + listWidth()) {
            listScroll = Math.max(0, listScroll - (int) Math.signum(scrollY));
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
