package io.github.emberbocor.mythbound.core.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.client.ClientState;
import io.github.emberbocor.mythbound.core.client.render.EntityPreview;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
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
 * The character creation wizard (Origin, Class, Confirm). In {@link Mode#CREATE} it cannot be closed; the same screen
 * picks a new origin or class for the change items and for replacing a removed origin or class.
 */
public class CreationScreen extends Screen {
    private static final int LIST_WIDTH = 120;
    private static final int PREVIEW_WIDTH = 90;
    private static final int TOP = 32;
    private static final int BOTTOM = 34;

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
    private final List<DetailLine> details = new ArrayList<>();

    /** @param replacing the current origin or class no longer exists; the change needs no item. */
    public CreationScreen(Mode mode, boolean replacing) {
        super(Component.translatable("mythbound.screen.creation." + mode.name().toLowerCase(java.util.Locale.ROOT)));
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

    @Override
    protected void init() {
        Step current = current();
        if (current != Step.CONFIRM) {
            PathType path = current == Step.ORIGIN ? PathType.ORIGIN : PathType.CLASS;
            List<Identifier> ids = defs().sorted(path);
            if (selected(path) == null && !ids.isEmpty()) {
                select(path, ids.getFirst());
            }
            int visible = Math.max(1, (height - TOP - BOTTOM) / 22);
            listScroll = Math.max(0, Math.min(listScroll, ids.size() - visible));
            for (int i = listScroll; i < Math.min(ids.size(), listScroll + visible); i++) {
                Identifier id = ids.get(i);
                PathDefinition definition = defs().paths(path).get(id);
                Component label = id.equals(selected(path)) ? definition.name().copy().withStyle(ChatFormatting.YELLOW) : definition.name();
                addRenderableWidget(Button.builder(label, button -> {
                    select(path, id);
                    rebuildWidgets();
                }).bounds(10, TOP + (i - listScroll) * 22, LIST_WIDTH, 20).build());
            }
        }
        if (step > 0) {
            addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> {
                step--;
                listScroll = 0;
                rebuildWidgets();
            }).bounds(10, height - 26, 80, 20).build());
        } else if (mode != Mode.CREATE) {
            addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose()).bounds(10, height - 26, 80, 20).build());
        }
        boolean last = current == Step.CONFIRM;
        Button next = addRenderableWidget(Button.builder(last ? Component.translatable("mythbound.screen.confirm") : CommonComponents.GUI_CONTINUE,
                button -> next()).bounds(width - 110, height - 26, 100, 20).build());
        next.active = last ? ready() : selected(current == Step.ORIGIN ? PathType.ORIGIN : PathType.CLASS) != null;
        buildDetails();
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
            case CREATE -> ClientServices.PLATFORM.sendToServer(new CreateCharacterPayload(origin, clazz));
            case ORIGIN -> ClientServices.PLATFORM.sendToServer(new ChangeChoicePayload(ScreenKind.CHANGE_ORIGIN, origin.toString()));
            case CLASS -> ClientServices.PLATFORM.sendToServer(new ChangeChoicePayload(ScreenKind.CHANGE_CLASS, clazz.toString()));
        }
        minecraft.setScreen(null);
    }

    // Details

    private record DetailLine(@Nullable FormattedCharSequence text, int color, List<ItemStack> items) {
    }

    private void buildDetails() {
        details.clear();
        int width = detailWidth() - 8;
        if (defs().origins().isEmpty() || defs().classes().isEmpty()) {
            text(Component.translatable("mythbound.screen.no_content"), 0xFFFF7070, width);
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
                text(Component.translatable(replacing ? "mythbound.screen.replace_note" : "mythbound.screen.change_warning"), 0xFFFF9050, width);
            }
            return;
        }
        PathType path = current == Step.ORIGIN ? PathType.ORIGIN : PathType.CLASS;
        Identifier id = selected(path);
        if (id != null) {
            describe(path, id, width, false);
        }
    }

    private void describe(PathType path, Identifier id, int width, boolean summary) {
        PathDefinition definition = defs().paths(path).get(id);
        if (definition == null) {
            return;
        }
        SkillTree tree = defs().trees().get(definition.tree());
        text(Component.translatable("mythbound.screen." + path.getSerializedName()).append(": ").append(definition.name()), 0xFFFFD860, width);
        if (!summary) {
            text(definition.description(), 0xFFE0E0E0, width);
        }
        List<Component> abilities = definition.abilities().stream().flatMap(entry -> entry.description().stream()).toList();
        if (!abilities.isEmpty()) {
            heading("mythbound.screen.abilities");
            abilities.forEach(line -> text(Component.literal("+ ").append(line), 0xFFA0E0A0, width));
        }
        List<Component> weaknesses = definition.weaknesses().stream().map(AbilityEntry::description).flatMap(java.util.Optional::stream).toList();
        heading("mythbound.screen.weaknesses");
        if (weaknesses.isEmpty()) {
            text(Component.translatable("mythbound.screen.none"), 0xFFA0A0A0, width);
        }
        weaknesses.forEach(line -> text(Component.literal("- ").append(line), 0xFFE0A0A0, width));
        ResourceDefinition resource = definition.resource().map(defs().resources()::get).orElse(null);
        if (resource != null) {
            text(Component.translatable("mythbound.screen.resource", resource.name()), resource.color(), width);
        }
        if (!summary && tree != null) {
            List<Component> skills = new ArrayList<>();
            tree.nodes().values().stream().filter(node -> node.skill().isPresent())
                    .forEach(node -> skills.add(Component.translatable("mythbound.screen.skill_level", node.name(), node.level())));
            if (!skills.isEmpty()) {
                heading("mythbound.screen.skills");
                skills.forEach(line -> text(line, 0xFFC0C0FF, width));
            }
            heading("mythbound.screen.evolution");
            Map<Integer, List<SkillNode>> evolutions = CharacterLogic.evolutionsByLevel(tree);
            if (evolutions.isEmpty()) {
                text(Component.translatable("mythbound.screen.none"), 0xFFA0A0A0, width);
            }
            evolutions.forEach((level, nodes) -> {
                Component names = Component.empty();
                for (int i = 0; i < nodes.size(); i++) {
                    names = names.copy().append(i == 0 ? Component.empty() : Component.literal(" / ")).append(nodes.get(i).evolution().orElseThrow().name());
                }
                text(Component.translatable(nodes.size() > 1 ? "mythbound.screen.evolution_choice" : "mythbound.screen.evolution_stage", level, names),
                        0xFFE0C0FF, width);
            });
        }
        List<ItemStack> kit = definition.starterKit().stream().map(ItemStackTemplate::create).toList();
        if (!kit.isEmpty() && (mode == Mode.CREATE || summary)) {
            heading("mythbound.screen.starter_kit");
            for (int i = 0; i < kit.size(); i += 8) {
                details.add(new DetailLine(null, 0, kit.subList(i, Math.min(kit.size(), i + 8))));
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

    private int detailX() {
        return current() == Step.CONFIRM ? 10 + LIST_WIDTH + 10 : 10 + LIST_WIDTH + 10 + PREVIEW_WIDTH + 10;
    }

    private int detailWidth() {
        return Math.max(80, width - detailX() - 10);
    }

    private int lineHeight(DetailLine line) {
        return line.items().isEmpty() ? MythDraw.LINE_HEIGHT : 18;
    }

    // Rendering and input

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        MythDraw.centered(graphics, title, width / 2, 8, 0xFFFFFFFF);
        Component stepLabel = Component.translatable("mythbound.screen.step", step + 1, steps.size(),
                Component.translatable("mythbound.screen.step." + current().name().toLowerCase(java.util.Locale.ROOT)));
        MythDraw.centered(graphics, stepLabel, width / 2, 19, 0xFFB0B0B0);
        if (current() != Step.CONFIRM || mode != Mode.CLASS) {
            int previewX = current() == Step.CONFIRM ? 10 : 10 + LIST_WIDTH + 10;
            if (current() != Step.CONFIRM && minecraft.player != null) {
                MythDraw.panel(graphics, previewX, TOP, PREVIEW_WIDTH, height - TOP - BOTTOM, 0x60000000, 0xFF505050);
                EntityPreview.rotating(graphics, minecraft.player, previewX, TOP, previewX + PREVIEW_WIDTH, height - BOTTOM, 40);
            }
        }
        int x = detailX();
        int bottom = height - BOTTOM;
        MythDraw.panel(graphics, x, TOP, detailWidth(), bottom - TOP, 0x80000000, 0xFF505050);
        MythDraw.scissor(graphics, x + 1, TOP + 1, x + detailWidth() - 1, bottom - 1);
        int y = TOP + 4 - detailScroll;
        for (DetailLine line : details) {
            if (line.text() != null) {
                MythDraw.line(graphics, line.text(), x + 4, y, line.color());
            } else {
                for (int i = 0; i < line.items().size(); i++) {
                    MythDraw.itemWithCount(graphics, line.items().get(i), x + 4 + i * 18, y);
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
            int max = Math.max(0, total - (height - TOP - BOTTOM) + 8);
            detailScroll = Math.max(0, Math.min(max, detailScroll - (int) (scrollY * 12)));
            return true;
        }
        if (mouseX < 10 + LIST_WIDTH && current() != Step.CONFIRM) {
            listScroll = Math.max(0, listScroll - (int) Math.signum(scrollY));
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
