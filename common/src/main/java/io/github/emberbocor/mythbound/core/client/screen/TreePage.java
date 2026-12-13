package io.github.emberbocor.mythbound.core.client.screen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.character.PathProgress;
import io.github.emberbocor.mythbound.core.client.ClientState;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.client.render.Palette;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.SkillNode;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import io.github.emberbocor.mythbound.core.network.CharacterPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

/**
 * One skill tree tab of the character screen: a header with level, XP and skill points, the tree canvas that is moved by
 * dragging, and the details of the selected node with its Unlock button.
 */
final class TreePage {
    static final int HEADER = 32;
    static final int LEGEND = 12;
    static final int CELL = 32;
    static final int LARGE = 26;
    static final int SMALL = 18;
    private static final int XP_COLOR = 0xFF80FF20;

    enum View {
        UNLOCKED, AVAILABLE, LOCKED, NOT_CHOSEN, REPLACED
    }

    private final PathType path;
    private final Runnable rebuild;
    private final BiConsumer<String, SkillNode> unlock;
    private final DetailView details = new DetailView();
    private float dragX;
    private float dragY;
    private boolean centered;
    @Nullable
    private String selected;
    private boolean pressed;
    private boolean dragging;
    private double pressX;
    private double pressY;
    @Nullable
    private SkillTree branchTree;
    private final Map<String, Optional<String>> branches = new HashMap<>();
    private int x;
    private int y;
    private int width;
    private int height;

    TreePage(PathType path, Runnable rebuild, BiConsumer<String, SkillNode> unlock) {
        this.path = path;
        this.rebuild = rebuild;
        this.unlock = unlock;
    }

    // Layout

    void bounds(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    static int detailWidth(int windowWidth) {
        return Math.clamp((windowWidth - 14) * 36 / 100, 128, 172);
    }

    private int bodyTop() {
        return y + 7 + HEADER + 4;
    }

    private int bodyBottom() {
        return y + height - 7;
    }

    private int canvasX0() {
        return x + 7;
    }

    private int canvasX1() {
        return x + width - 7 - detailWidth(width) - 4;
    }

    private int canvasY0() {
        return bodyTop();
    }

    private int canvasY1() {
        return bodyBottom() - LEGEND;
    }

    private int detailX() {
        return canvasX1() + 4;
    }

    private static int size(SkillNode node) {
        return node.size() == SkillNode.Size.SMALL ? SMALL : LARGE;
    }

    private int nodeCenterX(SkillNode node) {
        return Math.round((canvasX0() + canvasX1()) / 2.0F + dragX + node.column() * CELL);
    }

    private int nodeCenterY(SkillNode node) {
        return Math.round((canvasY0() + canvasY1()) / 2.0F + dragY + node.row() * CELL);
    }

    private int nodeX(SkillNode node) {
        return nodeCenterX(node) - size(node) / 2;
    }

    private int nodeY(SkillNode node) {
        return nodeCenterY(node) - size(node) / 2;
    }

    private boolean inCanvas(double mouseX, double mouseY) {
        return mouseX >= canvasX0() && mouseX < canvasX1() && mouseY >= canvasY0() && mouseY < canvasY1();
    }

    // State

    /** The key of the evolution node a node belongs to (itself for an evolution node), found through its requirements. */
    private Optional<String> branch(SkillTree tree, String key) {
        if (branchTree != tree) {
            branchTree = tree;
            branches.clear();
        }
        Optional<String> known = branches.get(key);
        if (known != null) {
            return known;
        }
        branches.put(key, Optional.empty());
        SkillNode node = tree.node(key);
        Optional<String> found = Optional.empty();
        if (node != null && node.evolution().isPresent()) {
            found = Optional.of(key);
        } else if (node != null) {
            for (String required : node.requires()) {
                found = branch(tree, required);
                if (found.isPresent()) {
                    break;
                }
            }
        }
        branches.put(key, found);
        return found;
    }

    /** The branch name a node belongs to, if it is past an evolution or specialization choice. */
    Optional<Component> branchName(SkillTree tree, String key) {
        return branch(tree, key).map(tree::node).flatMap(SkillNode::evolution).map(evolution -> evolution.name());
    }

    View view(SkillTree tree, PathProgress progress, String key, int points) {
        CharacterLogic.UnlockState state = CharacterLogic.unlockState(tree, progress, key, points);
        if (state == CharacterLogic.UnlockState.REVOKED || CharacterLogic.revoked(tree, progress).contains(key)) {
            return View.REPLACED;
        }
        if (state == CharacterLogic.UnlockState.UNLOCKED) {
            return View.UNLOCKED;
        }
        Optional<String> branch = branch(tree, key);
        if (state == CharacterLogic.UnlockState.EXCLUSIVE || branch.isPresent() && CharacterLogic.unlockState(tree, progress, branch.get(), points)
                == CharacterLogic.UnlockState.EXCLUSIVE) {
            return View.NOT_CHOSEN;
        }
        return state == CharacterLogic.UnlockState.AVAILABLE ? View.AVAILABLE : View.LOCKED;
    }

    private static int frameColor(View view) {
        return switch (view) {
            case UNLOCKED, AVAILABLE -> 0xFFFFFFFF;
            case LOCKED -> 0xFF9A9A9A;
            case NOT_CHOSEN, REPLACED -> 0xFF5A5A5A;
        };
    }

    static Identifier frame(SkillNode node, boolean unlocked) {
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

    /** Keeps the selection, or picks the first available large node, else the first node. */
    private void ensureSelection(SkillTree tree, PathProgress progress, int points) {
        if (selected != null && tree.node(selected) != null) {
            return;
        }
        selected = null;
        for (Map.Entry<String, SkillNode> entry : tree.nodes().entrySet()) {
            if (entry.getValue().size() == SkillNode.Size.LARGE && view(tree, progress, entry.getKey(), points) == View.AVAILABLE) {
                selected = entry.getKey();
                break;
            }
        }
        if (selected == null && !tree.nodes().isEmpty()) {
            selected = tree.nodes().keySet().iterator().next();
        }
    }

    /** Selects a node and centres on it again. */
    void select(String key) {
        selected = key;
        centered = false;
    }

    /** Centres the tree horizontally and the selected node vertically, once. */
    private void center(SkillTree tree) {
        if (centered || tree.nodes().isEmpty()) {
            return;
        }
        centered = true;
        float minColumn = Float.MAX_VALUE;
        float maxColumn = -Float.MAX_VALUE;
        for (SkillNode node : tree.nodes().values()) {
            minColumn = Math.min(minColumn, node.column());
            maxColumn = Math.max(maxColumn, node.column());
        }
        dragX = -(minColumn + maxColumn) / 2 * CELL;
        SkillNode focus = selected == null ? null : tree.node(selected);
        dragY = -(focus == null ? 0 : focus.row()) * CELL;
        clampDrag(tree);
    }

    /** Keeps some of the tree inside the canvas, wherever it is dragged. */
    private void clampDrag(SkillTree tree) {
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
        float halfHeight = (canvasY1() - canvasY0()) / 2.0F - LARGE;
        dragX = Math.clamp(dragX, -maxX - halfWidth, -minX + halfWidth);
        dragY = Math.clamp(dragY, -maxY - halfHeight, -minY + halfHeight);
    }

    // Widgets and details

    void init(Consumer<Button> add, Runnable chooseNew) {
        details.bounds(detailX() + 4, bodyTop() + 4, detailWidth(width) - 6, bodyBottom() - bodyTop() - 8 - 24);
        details.clear();
        PathProgress progress = ClientState.character().path(path);
        PathDefinition definition = ClientState.definition(path);
        SkillTree tree = ClientState.tree(path);
        if (definition == null) {
            if (progress.id().isPresent()) {
                add.accept(Button.builder(Component.translatable("mythbound.screen.choose_new_" + path.getSerializedName()), button -> chooseNew.run())
                        .bounds(x + (width - 160) / 2, y + height / 2 + 8, 160, 20).build());
            }
            return;
        }
        if (tree == null || tree.nodes().isEmpty()) {
            return;
        }
        int points = ClientState.status(path).points();
        ensureSelection(tree, progress, points);
        String key = selected;
        SkillNode node = tree.node(key);
        View view = view(tree, progress, key, points);
        int width = details.width();
        Component kind;
        int kindColor;
        if (node.size() == SkillNode.Size.SMALL) {
            kind = Component.translatable("mythbound.screen.kind.stat");
            kindColor = Palette.SOFT;
        } else if (node.evolution().isPresent()) {
            kind = Component.translatable(path == PathType.ORIGIN ? "mythbound.screen.kind.evolution" : "mythbound.screen.kind.specialization");
            kindColor = Palette.EVOLUTION;
        } else if (node.skill().isPresent()) {
            kind = Component.translatable("mythbound.screen.kind.active");
            kindColor = Palette.SKILL;
        } else {
            kind = Component.translatable("mythbound.screen.kind.passive");
            kindColor = Palette.PASSIVE;
        }
        Component where = node.evolution().isPresent() ? Component.translatable("mythbound.screen.node.choice", node.level())
                : branchName(tree, key).map(name -> (Component) Component.translatable("mythbound.screen.node.branch", name))
                .orElse(Component.translatable("mythbound.screen.node.base", definition.name()));
        details.add(CharacterRows.NodeHeader.of(frame(node, view == View.UNLOCKED), frameColor(view), node.icon(), node.size() == SkillNode.Size.SMALL,
                node.name(), kind, kindColor, where, width));
        if (!node.description().getString().isEmpty()) {
            details.text(node.description(), Palette.SOFT);
            details.gap(4);
        }
        Component dash = Component.literal("—");
        details.add(CharacterRows.FactRow.of(Component.translatable("mythbound.screen.fact.level"), Component.literal(Integer.toString(node.level())), width));
        details.add(CharacterRows.FactRow.of(Component.translatable("mythbound.screen.fact.cost"), node.cost() == 0
                ? Component.translatable("mythbound.screen.free") : CharacterRows.points(node.cost()), width));
        details.add(CharacterRows.FactRow.of(Component.translatable("mythbound.screen.fact.cooldown"), node.skill().filter(skill -> skill.cooldown() > 0)
                .map(skill -> CharacterRows.seconds(skill.cooldown())).orElse(dash), width));
        details.add(CharacterRows.FactRow.of(Component.translatable("mythbound.screen.fact.resource"), node.skill().flatMap(CharacterRows::cost).orElse(dash), width));
        details.add(CharacterRows.FactRow.of(Component.translatable("mythbound.screen.fact.requires"), names(tree, node.requires()).orElse(dash), width));
        details.gap(4);
        details.text(status(tree, progress, node, view, points), switch (view) {
            case UNLOCKED -> Palette.GOOD;
            case AVAILABLE -> Palette.AVAILABLE;
            default -> Palette.BAD;
        });
        if (view == View.UNLOCKED && node.skill().isPresent()) {
            details.text(Component.translatable("mythbound.screen.assign_in_overview"), Palette.POINTS);
        }
        Component action = switch (view) {
            case AVAILABLE -> node.cost() == 0 ? Component.translatable("mythbound.screen.unlock_free")
                    : Component.translatable("mythbound.screen.unlock", CharacterRows.points(node.cost()));
            case UNLOCKED -> Component.translatable("mythbound.screen.unlocked");
            default -> Component.translatable("mythbound.screen.locked");
        };
        Button button = Button.builder(action, b -> unlock.accept(key, node))
                .bounds(detailX() + 4, bodyBottom() - 4 - 20, detailWidth(this.width) - 8, 20).build();
        button.active = view == View.AVAILABLE;
        add.accept(button);
    }

    private static Optional<Component> names(SkillTree tree, List<String> keys) {
        List<Component> names = new ArrayList<>();
        for (String key : keys) {
            SkillNode node = tree.node(key);
            names.add(node == null ? Component.literal(key) : node.name());
        }
        return names.isEmpty() ? Optional.empty() : Optional.of(join(names));
    }

    /** {@code A}, {@code A and B}, {@code A, B and C}. */
    private static Component join(List<Component> parts) {
        Component joined = parts.getFirst();
        for (int i = 1; i < parts.size(); i++) {
            joined = Component.translatable(i == parts.size() - 1 ? "mythbound.screen.join_last" : "mythbound.screen.join", joined, parts.get(i));
        }
        return joined;
    }

    private Component status(SkillTree tree, PathProgress progress, SkillNode node, View view, int points) {
        return switch (view) {
            case UNLOCKED -> Component.translatable("mythbound.screen.status.unlocked");
            case AVAILABLE -> Component.translatable("mythbound.screen.status.available", points);
            case NOT_CHOSEN -> Component.translatable("mythbound.screen.status.not_chosen");
            case REPLACED -> Component.translatable("mythbound.screen.status.replaced");
            case LOCKED -> {
                List<Component> needs = new ArrayList<>();
                for (String required : node.requires()) {
                    if (!progress.nodes().contains(required)) {
                        SkillNode other = tree.node(required);
                        needs.add(other == null ? Component.literal(required) : other.name());
                    }
                }
                if (progress.level() < node.level()) {
                    needs.add(Component.translatable("mythbound.screen.need_level", node.level()));
                }
                if (node.cost() > points) {
                    needs.add(CharacterRows.points(node.cost()));
                }
                yield needs.isEmpty() ? Component.translatable("mythbound.screen.status.locked_plain")
                        : Component.translatable("mythbound.screen.status.locked", join(needs));
            }
        };
    }

    // Rendering

    @Nullable
    List<Component> render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        PathProgress progress = ClientState.character().path(path);
        PathDefinition definition = ClientState.definition(path);
        SkillTree tree = ClientState.tree(path);
        if (definition == null) {
            MythDraw.inset(graphics, x + 7, y + 7, width - 14, height - 14);
            Component message = progress.id().isPresent()
                    ? Component.translatable("mythbound.screen.missing_" + path.getSerializedName(), progress.id().get().toString())
                    : Component.translatable("mythbound.screen.none");
            int lineY = y + height / 2 - 14;
            for (var line : MythDraw.wrap(message, width - 30)) {
                MythDraw.line(graphics, line, x + (width - MythDraw.font().width(line)) / 2, lineY, Palette.WARNING, true);
                lineY += MythDraw.LINE_HEIGHT;
            }
            return null;
        }
        CharacterPayload.PathStatus status = ClientState.status(path);
        drawHeader(graphics, definition, tree, progress, status);
        MythDraw.inset(graphics, canvasX0(), canvasY0(), canvasX1() - canvasX0(), canvasY1() - canvasY0());
        MythDraw.inset(graphics, detailX(), bodyTop(), detailWidth(width), bodyBottom() - bodyTop());
        drawLegend(graphics);
        List<Component> tooltip = null;
        if (tree != null && !tree.nodes().isEmpty()) {
            center(tree);
            tooltip = drawTree(graphics, tree, progress, status.points(), mouseX, mouseY);
        }
        details.render(graphics, mouseX, mouseY);
        return tooltip;
    }

    private void drawHeader(GuiGraphicsExtractor graphics, PathDefinition definition, @Nullable SkillTree tree, PathProgress progress,
                            CharacterPayload.PathStatus status) {
        int left = x + 7;
        int right = x + width - 7;
        int top = y + 7;
        Optional<SkillNode> form = CharacterLogic.form(tree, progress);
        MythDraw.inset(graphics, left, top, 30, 30);
        MythDraw.icon(graphics, form.map(SkillNode::icon).orElse(definition.icon()), left + 3, top + 3, 24);

        Component points = Component.literal(Integer.toString(status.points()));
        Component pointsLabel = Component.translatable("mythbound.screen.skill_points");
        int boxWidth = MythDraw.width(points) * 2 + 4 + MythDraw.width(pointsLabel) + 10;
        Component respec = Component.translatable("mythbound.screen.respec_note");
        boolean showRespec = ClientState.settings().respecItem();
        int boxX = right - boxWidth;
        MythDraw.inset(graphics, boxX, top, boxWidth, 20);
        MythDraw.scaled(graphics, points, boxX + 5, top + 3, 2, Palette.TITLE, true);
        MythDraw.text(graphics, pointsLabel, boxX + 5 + MythDraw.width(points) * 2 + 4, top + 8, Palette.TEXT);
        if (showRespec) {
            MythDraw.label(graphics, respec, right - MythDraw.width(respec), top + 23, Palette.MUTED_ON_PANEL);
        }

        int textX = left + 36;
        int textRight = right - boxWidth - 8;
        MutableComponent name = Component.empty().append(definition.name().copy().withColor(Palette.LABEL & 0xFFFFFF));
        form.flatMap(SkillNode::evolution).ifPresent(evolution -> name.append(Component.literal(" · ").append(evolution.name())
                .withColor(Palette.BRANCH_ON_PANEL & 0xFFFFFF)));
        name.append(Component.literal("  ").append(Component.translatable("mythbound.screen." + path.getSerializedName()))
                .withColor(Palette.MUTED_ON_PANEL & 0xFFFFFF));
        graphics.text(MythDraw.font(), MythDraw.ellipsize(name, textRight - textX), textX, top + 2, Palette.LABEL, false);

        Component level = Component.translatable("mythbound.screen.level", progress.level(), ClientState.settings().maxLevel(path));
        MythDraw.label(graphics, level, textX, top + 13, Palette.LABEL);
        int barX = textX + MythDraw.width(level) + 6;
        int barWidth = textRight - barX;
        if (barWidth > 10) {
            int barY = top + 15;
            MythDraw.bar(graphics, barX, barY, barWidth, status.xpNeeded() == 0 ? 1 : progress.xp() / (float) status.xpNeeded(), XP_COLOR & 0xFFFFFF);
            Component xp = status.xpNeeded() == 0 ? Component.translatable("mythbound.screen.max_level")
                    : Component.literal(progress.xp() + " / " + status.xpNeeded());
            if (MythDraw.width(xp) <= barWidth) {
                MythDraw.outlined(graphics, xp, barX + (barWidth - MythDraw.width(xp)) / 2, barY - 2, XP_COLOR);
            }
        }
    }

    private void drawLegend(GuiGraphicsExtractor graphics) {
        Component[] labels = {Component.translatable("mythbound.screen.legend.unlocked"), Component.translatable("mythbound.screen.legend.available"),
                Component.translatable("mythbound.screen.legend.locked")};
        Component pan = Component.translatable("mythbound.screen.drag_to_pan");
        int needed = MythDraw.width(pan) + 8;
        for (Component label : labels) {
            needed += 10 + MythDraw.width(label) + 6;
        }
        boolean half = needed > canvasX1() - canvasX0();
        float scale = half ? 0.5F : 1;
        int legendY = canvasY1() + 2;
        float cursor = canvasX0() + 1;
        for (int i = 0; i < labels.length; i++) {
            int swatch = (int) cursor;
            switch (i) {
                case 0 -> {
                    MythDraw.fill(graphics, swatch, legendY + 1, swatch + 7, legendY + 8, 0xFFFFD86A);
                    MythDraw.fill(graphics, swatch + 1, legendY + 2, swatch + 6, legendY + 7, 0xFFB8862B);
                }
                case 1 -> {
                    MythDraw.fill(graphics, swatch, legendY + 1, swatch + 7, legendY + 8, Palette.AVAILABLE);
                    MythDraw.fill(graphics, swatch + 1, legendY + 2, swatch + 6, legendY + 7, 0xFF2A2A2A);
                }
                default -> {
                    MythDraw.fill(graphics, swatch, legendY + 1, swatch + 7, legendY + 8, 0xFF555555);
                    MythDraw.fill(graphics, swatch + 1, legendY + 2, swatch + 6, legendY + 7, 0xFF8B8B8B);
                }
            }
            cursor += 10;
            MythDraw.scaled(graphics, labels[i], cursor, legendY + (half ? 3 : 1), scale, Palette.LABEL, false);
            cursor += MythDraw.width(labels[i]) * scale + 6;
        }
        MythDraw.scaled(graphics, pan, canvasX1() - 1 - MythDraw.width(pan) * scale, legendY + (half ? 3 : 1), scale, Palette.MUTED_ON_PANEL, false);
    }

    @Nullable
    private List<Component> drawTree(GuiGraphicsExtractor graphics, SkillTree tree, PathProgress progress, int points, int mouseX, int mouseY) {
        MythDraw.scissor(graphics, canvasX0() + 2, canvasY0() + 2, canvasX1() - 2, canvasY1() - 2);
        Map<String, View> views = new HashMap<>();
        for (String key : tree.nodes().keySet()) {
            views.put(key, view(tree, progress, key, points));
        }
        for (Map.Entry<String, SkillNode> entry : tree.nodes().entrySet()) {
            for (String required : entry.getValue().requires()) {
                SkillNode other = tree.node(required);
                if (other != null) {
                    View from = views.get(required);
                    View to = views.get(entry.getKey());
                    int color = to == View.NOT_CHOSEN || to == View.REPLACED ? 0xFF3A3A3A
                            : from == View.UNLOCKED && to == View.UNLOCKED ? 0xFFE8C850 : from == View.UNLOCKED ? 0xFFE0E0E0 : 0xFF6A6A6A;
                    connect(graphics, other, entry.getValue(), color);
                }
            }
        }
        List<Component> tooltip = null;
        float treeCenter = (canvasX0() + canvasX1()) / 2.0F + dragX;
        for (Map.Entry<String, SkillNode> entry : tree.nodes().entrySet()) {
            String key = entry.getKey();
            SkillNode node = entry.getValue();
            View view = views.get(key);
            int nodeX = nodeX(node);
            int nodeY = nodeY(node);
            int size = size(node);
            if (view == View.AVAILABLE) {
                MythDraw.frame(graphics, nodeX - 2, nodeY - 2, size + 4, size + 4, 0x66FFE45C);
                MythDraw.frame(graphics, nodeX - 1, nodeY - 1, size + 2, size + 2, Palette.AVAILABLE);
            }
            MythDraw.sprite(graphics, frame(node, view == View.UNLOCKED), nodeX, nodeY, size, size, frameColor(view));
            if (node.size() == SkillNode.Size.SMALL) {
                MythDraw.icon(graphics, node.icon(), nodeX + 3, nodeY + 3, 12);
            } else {
                MythDraw.icon(graphics, node.icon(), nodeX + 5, nodeY + 5, 16);
            }
            if (view == View.LOCKED) {
                MythDraw.fill(graphics, nodeX + 2, nodeY + 2, nodeX + size - 2, nodeY + size - 2, 0x90000000);
            } else if (view == View.NOT_CHOSEN || view == View.REPLACED) {
                MythDraw.fill(graphics, nodeX + 2, nodeY + 2, nodeX + size - 2, nodeY + size - 2, 0xB0000000);
            }
            if (key.equals(selected)) {
                MythDraw.frame(graphics, nodeX - 3, nodeY - 3, size + 6, size + 6, 0xFFFFFFFF);
            }
            if (view == View.NOT_CHOSEN && node.evolution().isPresent()) {
                Component label = Component.translatable("mythbound.screen.not_chosen", node.evolution().get().name());
                int right = nodeX + size + 5;
                int left = nodeX - 5 - MythDraw.width(label);
                boolean outerRight = nodeCenterX(node) >= treeCenter;
                boolean rightFits = right + MythDraw.width(label) <= canvasX1() - 3;
                boolean leftFits = left >= canvasX0() + 3;
                int labelX = outerRight ? (rightFits || !leftFits ? right : left) : (leftFits || !rightFits ? left : right);
                MythDraw.text(graphics, label, labelX, nodeCenterY(node) - 4, Palette.MUTED);
            }
            if (inCanvas(mouseX, mouseY) && mouseX >= nodeX && mouseX < nodeX + size && mouseY >= nodeY && mouseY < nodeY + size) {
                tooltip = List.of(node.name().copy().withStyle(ChatFormatting.YELLOW));
            }
        }
        MythDraw.endScissor(graphics);
        return tooltip;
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

    // Input

    boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (details.clicked(mouseX, mouseY)) {
            return true;
        }
        if (button == 0 && inCanvas(mouseX, mouseY) && ClientState.definition(path) != null) {
            pressed = true;
            dragging = false;
            pressX = mouseX;
            pressY = mouseY;
            return true;
        }
        return false;
    }

    boolean mouseDragged(double mouseX, double mouseY, double dx, double dy) {
        if (!pressed) {
            return false;
        }
        if (!dragging && Math.abs(mouseX - pressX) + Math.abs(mouseY - pressY) > 3) {
            dragging = true;
        }
        if (dragging) {
            dragX += (float) dx;
            dragY += (float) dy;
            SkillTree tree = ClientState.tree(path);
            if (tree != null && !tree.nodes().isEmpty()) {
                clampDrag(tree);
            }
        }
        return true;
    }

    boolean mouseReleased(double mouseX, double mouseY) {
        if (!pressed) {
            return false;
        }
        pressed = false;
        if (!dragging) {
            String key = nodeAt(mouseX, mouseY);
            if (key != null && !key.equals(selected)) {
                selected = key;
                details.resetScroll();
                rebuild.run();
            }
        }
        dragging = false;
        return true;
    }

    boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        return details.contains(mouseX, mouseY) && details.scrolled(scrollY);
    }

    @Nullable
    List<Component> detailTooltip(double mouseX, double mouseY) {
        return details.tooltip(mouseX, mouseY);
    }

    @Nullable
    private String nodeAt(double mouseX, double mouseY) {
        SkillTree tree = ClientState.tree(path);
        if (tree == null) {
            return null;
        }
        for (Map.Entry<String, SkillNode> entry : tree.nodes().entrySet()) {
            SkillNode node = entry.getValue();
            int nodeX = nodeX(node);
            int nodeY = nodeY(node);
            if (mouseX >= nodeX && mouseX < nodeX + size(node) && mouseY >= nodeY && mouseY < nodeY + size(node)) {
                return entry.getKey();
            }
        }
        return null;
    }
}
