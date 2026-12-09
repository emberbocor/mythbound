package io.github.emberbocor.mythbound.core.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.character.PathProgress;
import io.github.emberbocor.mythbound.core.client.ClientState;
import io.github.emberbocor.mythbound.core.client.Hud;
import io.github.emberbocor.mythbound.core.client.KeyBindings;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.client.render.Palette;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.ResourceDefinition;
import io.github.emberbocor.mythbound.core.data.SkillDefinition;
import io.github.emberbocor.mythbound.core.data.SkillNode;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import io.github.emberbocor.mythbound.core.network.CharacterPayload;
import io.github.emberbocor.mythbound.core.network.SetSlotPayload;
import io.github.emberbocor.mythbound.core.network.UnlockNodePayload;
import io.github.emberbocor.mythbound.core.platform.ClientServices;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

/**
 * The character screen: a window in the middle of the screen with an Origin and a Class tab, a header with level, XP and
 * skill points, a skill tree canvas that is moved by dragging, and the origin and class skill slots at the bottom.
 */
public class CharacterScreen extends Screen {
    private static final int PAD = 7;
    private static final int TAB_WIDTH = 28;
    private static final int TAB_HEIGHT = 32;
    private static final int TAB_OVERLAP = 4;
    private static final int HEADER = 32;
    private static final int SLOT_AREA = 36;
    private static final int CELL = 32;
    private static final int LARGE = 26;
    private static final int SMALL = 18;
    private static final int GROUP_SPACING = 16;
    private static final int XP_COLOR = 0x80FF20;
    private static final long WRONG_GROUP_MILLIS = 2000;

    private PathType path = PathType.ORIGIN;
    /** The third tab: the stats Mythbound gives the player. */
    private boolean statsTab;
    @Nullable
    private PathType pickedPath;
    private String picked = "";
    private final float[] dragX = new float[PathType.values().length];
    private final float[] dragY = new float[PathType.values().length];
    private final boolean[] centered = new boolean[PathType.values().length];
    private boolean pressedInCanvas;
    private boolean dragging;
    private double pressX;
    private double pressY;
    @Nullable
    private PathType wrongGroup;
    private long wrongGroupUntil;

    public CharacterScreen() {
        super(Component.translatable("mythbound.screen.character"));
    }

    public void refresh() {
        rebuildWidgets();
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
        return Math.min(width - 12, 420);
    }

    private int windowHeight() {
        return Math.min(height - 8 - TAB_HEIGHT + TAB_OVERLAP, 280);
    }

    private int windowX() {
        return (width - windowWidth()) / 2;
    }

    private int windowY() {
        return (height - windowHeight() - TAB_HEIGHT + TAB_OVERLAP) / 2 + TAB_HEIGHT - TAB_OVERLAP;
    }

    private int canvasX0() {
        return windowX() + PAD;
    }

    private int canvasY0() {
        return windowY() + HEADER;
    }

    private int canvasX1() {
        return windowX() + windowWidth() - PAD;
    }

    private int canvasY1() {
        return windowY() + windowHeight() - PAD - SLOT_AREA;
    }

    private int tabX(PathType type) {
        return windowX() + type.ordinal() * (TAB_WIDTH + 4);
    }

    private int statsTabX() {
        return windowX() + PathType.values().length * (TAB_WIDTH + 4);
    }

    private boolean overTab(double mouseX, double mouseY, int tabX) {
        return mouseX >= tabX && mouseX < tabX + TAB_WIDTH && mouseY >= tabY() && mouseY < windowY();
    }

    private int tabY() {
        return windowY() - TAB_HEIGHT + TAB_OVERLAP;
    }

    private int slotGroupX(PathType type) {
        int origin = Hud.groupWidth(Math.max(1, ClientState.settings().slots(PathType.ORIGIN)));
        int clazz = Hud.groupWidth(Math.max(1, ClientState.settings().slots(PathType.CLASS)));
        int spacing = Math.clamp(windowWidth() - 2 * PAD - origin - clazz, 4, GROUP_SPACING);
        int start = windowX() + (windowWidth() - origin - spacing - clazz) / 2;
        return type == PathType.ORIGIN ? start : start + origin + spacing;
    }

    private int slotX(PathType type, int index) {
        return slotGroupX(type) + index * (MythDraw.SLOT + Hud.SLOT_GAP);
    }

    private int slotY() {
        return canvasY1() + 13;
    }

    private static int size(SkillNode node) {
        return node.size() == SkillNode.Size.SMALL ? SMALL : LARGE;
    }

    private int nodeCenterX(SkillNode node) {
        return Math.round((canvasX0() + canvasX1()) / 2.0F + dragX[path.ordinal()] + node.column() * CELL);
    }

    private int nodeCenterY(SkillNode node) {
        return Math.round(canvasY0() + 20 + dragY[path.ordinal()] + node.row() * CELL);
    }

    private int nodeX(SkillNode node) {
        return nodeCenterX(node) - size(node) / 2;
    }

    private int nodeY(SkillNode node) {
        return nodeCenterY(node) - size(node) / 2;
    }

    private boolean inCanvas(double x, double y) {
        return !statsTab && x >= canvasX0() && x < canvasX1() && y >= canvasY0() && y < canvasY1();
    }

    /** Puts the top of the tree in view, horizontally centred, once per tab. */
    private void centerTree(SkillTree tree) {
        int index = path.ordinal();
        if (centered[index] || tree.nodes().isEmpty()) {
            return;
        }
        centered[index] = true;
        float minColumn = Float.MAX_VALUE;
        float maxColumn = -Float.MAX_VALUE;
        float minRow = Float.MAX_VALUE;
        float maxRow = -Float.MAX_VALUE;
        for (SkillNode node : tree.nodes().values()) {
            minColumn = Math.min(minColumn, node.column());
            maxColumn = Math.max(maxColumn, node.column());
            minRow = Math.min(minRow, node.row());
            maxRow = Math.max(maxRow, node.row());
        }
        dragX[index] = -(minColumn + maxColumn) / 2 * CELL;
        float spare = (canvasY1() - canvasY0() - 40) - (maxRow - minRow) * CELL;
        dragY[index] = -minRow * CELL + Math.max(0, spare / 2);
    }

    /** Keeps some of the tree inside the canvas, wherever it is dragged. */
    private void clampDrag(SkillTree tree) {
        int index = path.ordinal();
        float minX = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for (SkillNode node : tree.nodes().values()) {
            minX = Math.min(minX, node.column() * CELL);
            maxX = Math.max(maxX, node.column() * CELL);
            minY = Math.min(minY, node.row() * CELL);
            maxY = Math.max(maxY, node.row() * CELL);
        }
        float halfWidth = (canvasX1() - canvasX0()) / 2.0F - LARGE;
        dragX[index] = Math.clamp(dragX[index], -maxX - halfWidth, -minX + halfWidth);
        dragY[index] = Math.clamp(dragY[index], -maxY - 20 + LARGE, canvasY1() - canvasY0() - 20 - LARGE - minY);
    }

    @Override
    protected void init() {
        PathProgress progress = ClientState.character().path(path);
        if (!statsTab && progress.id().isPresent() && ClientState.definition(path) == null) {
            addRenderableWidget(Button.builder(Component.translatable("mythbound.screen.choose_new_" + path.getSerializedName()),
                    button -> minecraft.setScreen(new CreationScreen(path == PathType.ORIGIN ? CreationScreen.Mode.ORIGIN : CreationScreen.Mode.CLASS, true)))
                    .bounds((canvasX0() + canvasX1()) / 2 - 80, (canvasY0() + canvasY1()) / 2 + 8, 160, 20).build());
        }
    }

    // Rendering

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        for (PathType type : PathType.values()) {
            if (type != path || statsTab) {
                drawTab(graphics, type, false);
            }
        }
        if (!statsTab) {
            drawStatsTab(graphics, false);
        }
        MythDraw.panel(graphics, windowX(), windowY(), windowWidth(), windowHeight());
        if (statsTab) {
            drawStatsTab(graphics, true);
        } else {
            drawTab(graphics, path, true);
        }
        MythDraw.inset(graphics, canvasX0(), canvasY0(), canvasX1() - canvasX0(), canvasY1() - canvasY0());
        if (statsTab) {
            drawStats(graphics);
            renderOverlays(graphics, mouseX, mouseY, a, null);
            return;
        }

        PathProgress progress = ClientState.character().path(path);
        PathDefinition definition = ClientState.definition(path);
        SkillTree tree = ClientState.tree(path);
        CharacterPayload.PathStatus status = ClientState.status(path);
        List<Component> tooltip = null;
        if (definition == null) {
            Component message = progress.id().isPresent()
                    ? Component.translatable("mythbound.screen.missing_" + path.getSerializedName(), progress.id().get().toString())
                    : Component.translatable("mythbound.screen.none");
            int y = (canvasY0() + canvasY1()) / 2 - 14;
            for (FormattedCharSequence line : MythDraw.wrap(message, canvasX1() - canvasX0() - 16)) {
                MythDraw.line(graphics, line, (canvasX0() + canvasX1() - MythDraw.font().width(line)) / 2, y, Palette.WARNING, true);
                y += MythDraw.LINE_HEIGHT;
            }
        } else {
            drawHeader(graphics, definition, tree, progress, status);
            if (tree != null) {
                tooltip = drawTree(graphics, tree, progress, status, mouseX, mouseY);
            }
        }
        renderOverlays(graphics, mouseX, mouseY, a, tooltip);
    }

    private void renderOverlays(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, @Nullable List<Component> tooltip) {
        List<Component> slotTooltip = drawSlots(graphics, mouseX, mouseY);
        super.extractRenderState(graphics, mouseX, mouseY, a);
        for (PathType type : PathType.values()) {
            if (overTab(mouseX, mouseY, tabX(type))) {
                tooltip = List.of(Component.translatable("mythbound.screen." + type.getSerializedName()));
            }
        }
        if (overTab(mouseX, mouseY, statsTabX())) {
            tooltip = List.of(Component.translatable("mythbound.screen.stats"));
        }
        if (slotTooltip != null) {
            tooltip = slotTooltip;
        }
        if (tooltip != null) {
            MythDraw.tooltip(graphics, tooltip, mouseX, mouseY);
        }
    }

    private void drawStatsTab(GuiGraphicsExtractor graphics, boolean selected) {
        int x = statsTabX();
        MythDraw.sprite(graphics, Identifier.withDefaultNamespace("advancements/tab_above_middle" + (selected ? "_selected" : "")), x, tabY(), TAB_WIDTH, TAB_HEIGHT);
        MythDraw.item(graphics, MythDraw.icon(Identifier.withDefaultNamespace("golden_apple")), x + 6, tabY() + 9);
    }

    /** Header with both paths, then the stats Mythbound gives the player (without armor and items). */
    private void drawStats(GuiGraphicsExtractor graphics) {
        int x = windowX() + PAD + 1;
        int right = windowX() + windowWidth() - PAD - 1;
        int y = windowY() + 7;
        MythDraw.label(graphics, Component.translatable("mythbound.screen.stats"), x, y, Palette.LABEL);
        Component note = Component.translatable("mythbound.screen.stats_note");
        MythDraw.label(graphics, note, right - MythDraw.width(note), y, Palette.LABEL);
        int lineY = y + 12;
        for (PathType type : PathType.values()) {
            PathDefinition definition = ClientState.definition(type);
            if (definition != null) {
                Component name = Component.translatable("mythbound.screen.level_named",
                        CharacterLogic.displayName(definition, ClientState.tree(type), ClientState.character().path(type)),
                        ClientState.character().path(type).level());
                MythDraw.label(graphics, name, type == PathType.ORIGIN ? x : right - MythDraw.width(name), lineY, Palette.LABEL);
            }
        }
        int width = Math.min(220, canvasX1() - canvasX0() - 16);
        int top = canvasY0() + Math.max(6, (canvasY1() - canvasY0() - StatPreview.height()) / 2);
        StatPreview.render(graphics, StatPreview.statRows(ClientState.stats()), (canvasX0() + canvasX1() - width) / 2, top, width);
    }

    private void drawTab(GuiGraphicsExtractor graphics, PathType type, boolean selected) {
        String position = type.ordinal() == 0 ? "left" : "middle";
        Identifier sprite = Identifier.withDefaultNamespace("advancements/tab_above_" + position + (selected ? "_selected" : ""));
        int x = tabX(type);
        int y = tabY();
        MythDraw.sprite(graphics, sprite, x, y, TAB_WIDTH, TAB_HEIGHT);
        PathDefinition definition = ClientState.definition(type);
        MythDraw.item(graphics, MythDraw.icon(definition == null ? Identifier.withDefaultNamespace("barrier") : definition.icon()), x + 6, y + 9);
    }

    private void drawHeader(GuiGraphicsExtractor graphics, PathDefinition definition, @Nullable SkillTree tree, PathProgress progress,
                            CharacterPayload.PathStatus status) {
        int x = windowX() + PAD + 1;
        int right = windowX() + windowWidth() - PAD - 1;
        int y = windowY() + 7;
        Component points = Component.translatable("mythbound.screen.points", status.points());
        MythDraw.label(graphics, points, right - MythDraw.width(points), y, Palette.LABEL);
        MythDraw.label(graphics, CharacterLogic.displayName(definition, tree, progress), x, y, Palette.LABEL);
        Component level = Component.translatable("mythbound.screen.level", progress.level(), ClientState.settings().maxLevel(path));
        Component xp = status.xpNeeded() == 0 ? Component.translatable("mythbound.screen.max_level")
                : Component.literal(progress.xp() + " / " + status.xpNeeded());
        int lineY = y + 12;
        MythDraw.label(graphics, level, x, lineY, Palette.LABEL);
        MythDraw.label(graphics, xp, right - MythDraw.width(xp), lineY, Palette.LABEL);
        int barX = x + MythDraw.width(level) + 6;
        int barWidth = right - MythDraw.width(xp) - 6 - barX;
        if (barWidth > 10) {
            MythDraw.bar(graphics, barX, lineY + 2, barWidth, status.xpNeeded() == 0 ? 1 : progress.xp() / (float) status.xpNeeded(), XP_COLOR);
        }
    }

    @Nullable
    private List<Component> drawTree(GuiGraphicsExtractor graphics, SkillTree tree, PathProgress progress, CharacterPayload.PathStatus status,
                                     int mouseX, int mouseY) {
        centerTree(tree);
        MythDraw.scissor(graphics, canvasX0() + 2, canvasY0() + 2, canvasX1() - 2, canvasY1() - 2);
        for (Map.Entry<String, SkillNode> entry : tree.nodes().entrySet()) {
            for (String required : entry.getValue().requires()) {
                SkillNode other = tree.node(required);
                if (other != null) {
                    boolean from = progress.nodes().contains(required);
                    int color = from && progress.nodes().contains(entry.getKey()) ? 0xFFE8C850 : from ? 0xFFE0E0E0 : 0xFF6A6A6A;
                    connect(graphics, other, entry.getValue(), color);
                }
            }
        }
        List<Component> tooltip = null;
        boolean blink = Util.getMillis() / 500 % 2 == 0;
        for (Map.Entry<String, SkillNode> entry : tree.nodes().entrySet()) {
            String key = entry.getKey();
            SkillNode node = entry.getValue();
            int x = nodeX(node);
            int y = nodeY(node);
            int size = size(node);
            CharacterLogic.UnlockState state = CharacterLogic.unlockState(tree, progress, key, status.points());
            boolean revoked = CharacterLogic.revoked(tree, progress).contains(key);
            boolean unlocked = state == CharacterLogic.UnlockState.UNLOCKED && !revoked;
            boolean blocked = state == CharacterLogic.UnlockState.EXCLUSIVE || state == CharacterLogic.UnlockState.REVOKED || revoked;
            MythDraw.sprite(graphics, frame(node, unlocked), x, y, size, size, blocked ? 0xFFC86464 : 0xFFFFFFFF);
            if (node.size() == SkillNode.Size.SMALL) {
                MythDraw.item(graphics, MythDraw.icon(node.icon()), x + 3, y + 3, 0.75F);
            } else {
                MythDraw.item(graphics, MythDraw.icon(node.icon()), x + 5, y + 5);
            }
            if (!unlocked && state != CharacterLogic.UnlockState.AVAILABLE) {
                MythDraw.fill(graphics, x + 2, y + 2, x + size - 2, y + size - 2, 0x90000000);
            }
            if (state == CharacterLogic.UnlockState.AVAILABLE && blink) {
                MythDraw.frame(graphics, x - 1, y - 1, size + 2, size + 2, 0xC0FFFFFF);
            }
            if (path == pickedPath && key.equals(picked)) {
                MythDraw.frame(graphics, x - 2, y - 2, size + 4, size + 4, 0xFFFFFFFF);
            }
            if (inCanvas(mouseX, mouseY) && mouseX >= x && mouseX < x + size && mouseY >= y && mouseY < y + size) {
                tooltip = tooltip(tree, progress, key, node, status.points());
            }
        }
        MythDraw.endScissor(graphics);
        return tooltip;
    }

    private static Identifier frame(SkillNode node, boolean unlocked) {
        if (node.size() == SkillNode.Size.SMALL) {
            return unlocked ? MythDraw.NODE_SMALL_UNLOCKED : MythDraw.NODE_SMALL;
        }
        if (node.evolution().isPresent()) {
            return unlocked ? MythDraw.NODE_EVOLUTION_UNLOCKED : MythDraw.NODE_EVOLUTION;
        }
        if (node.skill().isPresent()) {
            return unlocked ? MythDraw.NODE_SKILL_UNLOCKED : MythDraw.NODE_SKILL;
        }
        return unlocked ? MythDraw.NODE_LARGE_UNLOCKED : MythDraw.NODE_LARGE;
    }

    /** An elbow line from {@code from} down to {@code to}: black outline, coloured core, as the advancement lines. */
    private void connect(GuiGraphicsExtractor graphics, SkillNode from, SkillNode to, int color) {
        int x0 = nodeCenterX(from);
        int y0 = nodeCenterY(from);
        int x1 = nodeCenterX(to);
        int y1 = nodeCenterY(to);
        int midY = (y0 + y1) / 2;
        for (int pass = 0; pass < 2; pass++) {
            int grow = pass == 0 ? 1 : 0;
            int c = pass == 0 ? 0xFF000000 : color;
            MythDraw.fill(graphics, x0 - grow, Math.min(y0, midY) - grow, x0 + 1 + grow, Math.max(y0, midY) + 1 + grow, c);
            MythDraw.fill(graphics, Math.min(x0, x1) - grow, midY - grow, Math.max(x0, x1) + 1 + grow, midY + 1 + grow, c);
            MythDraw.fill(graphics, x1 - grow, Math.min(midY, y1) - grow, x1 + 1 + grow, Math.max(midY, y1) + 1 + grow, c);
        }
    }

    @Nullable
    private List<Component> drawSlots(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        List<Component> tooltip = null;
        for (PathType type : PathType.values()) {
            int count = ClientState.settings().slots(type);
            int groupWidth = Hud.groupWidth(Math.max(1, count));
            Component label = Component.translatable("mythbound.screen." + type.getSerializedName());
            MythDraw.centeredLabel(graphics, label, slotGroupX(type) + groupWidth / 2, canvasY1() + 3, Palette.LABEL);
            if (count == 0) {
                MythDraw.centeredLabel(graphics, Component.literal("—"), slotGroupX(type) + groupWidth / 2, slotY() + 7, Palette.LABEL);
            }
            for (int i = 0; i < count; i++) {
                int x = slotX(type, i);
                Hud.drawSlot(graphics, type, i, x, slotY(), true);
                if (mouseX >= x && mouseX < x + MythDraw.SLOT && mouseY >= slotY() && mouseY < slotY() + MythDraw.SLOT) {
                    boolean wrong = wrongGroup != null && Util.getMillis() < wrongGroupUntil;
                    tooltip = List.of(wrong
                            ? Component.translatable("mythbound.screen.wrong_group." + wrongGroup.getSerializedName()).withStyle(ChatFormatting.RED)
                            : Component.translatable("mythbound.screen.slot_help"));
                }
            }
        }
        return tooltip;
    }

    private List<Component> tooltip(SkillTree tree, PathProgress progress, String key, SkillNode node, int points) {
        List<Component> lines = new ArrayList<>();
        lines.add(node.name().copy().withStyle(ChatFormatting.YELLOW));
        for (FormattedCharSequence line : MythDraw.wrap(node.description(), 200)) {
            lines.add(Component.literal(toString(line)).withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("mythbound.screen.node_level", node.level()).withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("mythbound.screen.node_cost", node.cost()).withStyle(ChatFormatting.DARK_GRAY));
        node.skill().ifPresent(skill -> lines.add(skillLine(skill)));
        node.evolution().ifPresent(evolution -> lines.add(Component.translatable("mythbound.screen.node_evolution", evolution.name()).withStyle(ChatFormatting.LIGHT_PURPLE)));
        if (node.exclusiveGroup().isPresent()) {
            lines.add(Component.translatable("mythbound.screen.node_exclusive").withStyle(ChatFormatting.RED));
        }
        if (node.auto()) {
            lines.add(Component.translatable("mythbound.screen.node_auto").withStyle(ChatFormatting.AQUA));
        }
        CharacterLogic.UnlockState state = CharacterLogic.unlockState(tree, progress, key, points);
        lines.add(Component.translatable("mythbound.screen.state." + state.name().toLowerCase(Locale.ROOT))
                .withStyle(state == CharacterLogic.UnlockState.AVAILABLE ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        if (CharacterLogic.isActiveSkill(tree, progress, key)) {
            lines.add(Component.translatable("mythbound.screen.pick_help").withStyle(ChatFormatting.DARK_AQUA));
        }
        return lines;
    }

    private static Component skillLine(SkillDefinition skill) {
        Component cost = skill.cost().map(c -> {
            ResourceDefinition resource = ClientState.definitions().resources().get(c.resource());
            return (Component) Component.translatable("mythbound.screen.skill_cost", (int) c.amount(),
                    resource == null ? Component.literal(c.resource().toString()) : resource.name());
        }).orElse(Component.empty());
        return Component.translatable("mythbound.screen.skill_info", String.format(Locale.ROOT, "%.1f", skill.cooldown() / 20.0), cost)
                .withStyle(ChatFormatting.BLUE);
    }

    private static String toString(FormattedCharSequence sequence) {
        StringBuilder builder = new StringBuilder();
        sequence.accept((index, style, codePoint) -> {
            builder.appendCodePoint(codePoint);
            return true;
        });
        return builder.toString();
    }

    // Input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        double mouseX = event.x();
        double mouseY = event.y();
        boolean right = event.button() == 1;
        if (overTab(mouseX, mouseY, statsTabX())) {
            if (!statsTab) {
                statsTab = true;
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                rebuildWidgets();
            }
            return true;
        }
        for (PathType type : PathType.values()) {
            if (overTab(mouseX, mouseY, tabX(type))) {
                if (type != path || statsTab) {
                    path = type;
                    statsTab = false;
                    minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    rebuildWidgets();
                }
                return true;
            }
            for (int i = 0; i < ClientState.settings().slots(type); i++) {
                if (mouseX >= slotX(type, i) && mouseX < slotX(type, i) + MythDraw.SLOT && mouseY >= slotY() && mouseY < slotY() + MythDraw.SLOT) {
                    clickSlot(type, i, right);
                    return true;
                }
            }
        }
        if (inCanvas(mouseX, mouseY) && event.button() == 0) {
            pressedInCanvas = true;
            dragging = false;
            pressX = mouseX;
            pressY = mouseY;
            return true;
        }
        if (inCanvas(mouseX, mouseY) && right) {
            String key = nodeAt(mouseX, mouseY);
            SkillTree tree = ClientState.tree(path);
            if (key != null && CharacterLogic.isActiveSkill(tree, ClientState.character().path(path), key)) {
                pickedPath = path;
                picked = key;
            } else {
                pickedPath = null;
                picked = "";
            }
            return true;
        }
        return false;
    }

    private void clickSlot(PathType type, int index, boolean right) {
        if (right) {
            ClientServices.PLATFORM.sendToServer(new SetSlotPayload(type, index, ""));
            return;
        }
        if (picked.isEmpty() || pickedPath == null) {
            return;
        }
        if (pickedPath != type) {
            wrongGroup = pickedPath;
            wrongGroupUntil = Util.getMillis() + WRONG_GROUP_MILLIS;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS, 0.6F));
            return;
        }
        ClientServices.PLATFORM.sendToServer(new SetSlotPayload(type, index, picked));
        picked = "";
        pickedPath = null;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (pressedInCanvas && event.button() == 0) {
            if (!dragging && Math.abs(event.x() - pressX) + Math.abs(event.y() - pressY) > 3) {
                dragging = true;
            }
            if (dragging) {
                dragX[path.ordinal()] += (float) dx;
                dragY[path.ordinal()] += (float) dy;
                SkillTree tree = ClientState.tree(path);
                if (tree != null && !tree.nodes().isEmpty()) {
                    clampDrag(tree);
                }
            }
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (pressedInCanvas && event.button() == 0) {
            pressedInCanvas = false;
            if (!dragging) {
                String key = nodeAt(event.x(), event.y());
                SkillTree tree = ClientState.tree(path);
                if (key != null && CharacterLogic.unlockState(tree, ClientState.character().path(path), key, ClientState.status(path).points())
                        == CharacterLogic.UnlockState.AVAILABLE) {
                    unlock(key, tree.node(key));
                }
            }
            dragging = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Nullable
    private String nodeAt(double mouseX, double mouseY) {
        SkillTree tree = ClientState.tree(path);
        if (tree == null || ClientState.definition(path) == null) {
            return null;
        }
        for (Map.Entry<String, SkillNode> entry : tree.nodes().entrySet()) {
            SkillNode node = entry.getValue();
            int x = nodeX(node);
            int y = nodeY(node);
            if (mouseX >= x && mouseX < x + size(node) && mouseY >= y && mouseY < y + size(node)) {
                return entry.getKey();
            }
        }
        return null;
    }

    private void unlock(String key, SkillNode node) {
        PathType unlockPath = path;
        if (node.exclusiveGroup().isEmpty()) {
            ClientServices.PLATFORM.sendToServer(new UnlockNodePayload(unlockPath, key));
            return;
        }
        minecraft.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                ClientServices.PLATFORM.sendToServer(new UnlockNodePayload(unlockPath, key));
            }
            minecraft.setScreen(this);
        }, Component.translatable("mythbound.screen.confirm_exclusive.title", node.name()),
                Component.translatable("mythbound.screen.confirm_exclusive.message")));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (KeyBindings.characterScreen() != null && KeyBindings.characterScreen().matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}
