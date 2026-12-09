package io.github.emberbocor.mythbound.core.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterData;
import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.character.PathProgress;
import io.github.emberbocor.mythbound.core.client.ClientState;
import io.github.emberbocor.mythbound.core.client.KeyBindings;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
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
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The character screen: origin and class tabs with level, XP and points, the skill tree (left click unlocks, right
 * click picks an active skill) and the skill slots (left click puts the picked skill in, right click empties).
 */
public class CharacterScreen extends Screen {
    private static final int CELL = 30;
    private static final int NODE = 22;
    private static final int TREE_TOP = 64;
    private static final int SLOT = 20;

    private PathType path = PathType.ORIGIN;
    private String picked = "";
    private int scrollY;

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

    @Override
    protected void init() {
        int x = 10;
        for (PathType type : PathType.values()) {
            Component label = Component.translatable("mythbound.screen." + type.getSerializedName());
            Button tab = addRenderableWidget(Button.builder(type == path ? label.copy().withStyle(ChatFormatting.YELLOW) : label, button -> {
                path = type;
                picked = "";
                scrollY = 0;
                rebuildWidgets();
            }).bounds(x, 8, 70, 20).build());
            tab.active = type != path;
            x += 74;
        }
        PathProgress progress = ClientState.character().path(path);
        if (progress.id().isPresent() && ClientState.definition(path) == null) {
            addRenderableWidget(Button.builder(Component.translatable("mythbound.screen.choose_new_" + path.getSerializedName()),
                    button -> minecraft.setScreen(new CreationScreen(path == PathType.ORIGIN ? CreationScreen.Mode.ORIGIN : CreationScreen.Mode.CLASS, true)))
                    .bounds(width / 2 - 80, height / 2 + 10, 160, 20).build());
        }
    }

    private int treeCenterX() {
        return width / 2;
    }

    private int treeBottom() {
        return height - SLOT - 22;
    }

    private int nodeX(SkillNode node) {
        return treeCenterX() + node.column() * CELL - NODE / 2;
    }

    private int nodeY(SkillNode node) {
        return TREE_TOP + node.row() * CELL - scrollY;
    }

    private int slotX(int index) {
        int count = ClientState.settings().slots(path);
        return width / 2 - (count * (SLOT + 4)) / 2 + index * (SLOT + 4);
    }

    private int slotY() {
        return height - SLOT - 8;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        CharacterData character = ClientState.character();
        PathProgress progress = character.path(path);
        PathDefinition definition = ClientState.definition(path);
        SkillTree tree = ClientState.tree(path);
        CharacterPayload.PathStatus status = ClientState.status(path);
        if (definition == null) {
            Component message = progress.id().isPresent()
                    ? Component.translatable("mythbound.screen.missing_" + path.getSerializedName(), progress.id().get().toString())
                    : Component.translatable("mythbound.screen.none");
            MythDraw.centered(graphics, message, width / 2, height / 2 - 10, 0xFFFF9050);
            return;
        }
        int headerX = 170;
        MythDraw.text(graphics, CharacterLogic.displayName(definition, tree, progress), headerX, 8, 0xFFFFD860);
        Component level = Component.translatable("mythbound.screen.level", progress.level(), ClientState.settings().maxLevel(path));
        MythDraw.text(graphics, level, headerX, 19, 0xFFFFFFFF);
        int barX = headerX + MythDraw.width(level) + 8;
        int barWidth = Math.max(40, width - barX - 120);
        MythDraw.bar(graphics, barX, 21, barWidth, 5, status.xpNeeded() == 0 ? 1 : progress.xp() / (float) status.xpNeeded(), 0xFF7FD34E);
        MythDraw.text(graphics, status.xpNeeded() == 0 ? Component.translatable("mythbound.screen.max_level")
                : Component.literal(progress.xp() + " / " + status.xpNeeded()), barX + barWidth + 6, 19, 0xFFB0B0B0);
        MythDraw.text(graphics, Component.translatable("mythbound.screen.points", status.points()), headerX, 31, 0xFF80D0FF);
        ResourceDefinition resource = ClientState.resource(path);
        if (resource != null) {
            MythDraw.text(graphics, resource.name(), headerX + 90, 31, resource.color());
            MythDraw.bar(graphics, headerX + 90 + MythDraw.width(resource.name()) + 6, 33, 60, 4, progress.resource() / resource.max(), resource.color());
        }
        if (tree == null) {
            return;
        }
        MythDraw.panel(graphics, 6, TREE_TOP - 18, width - 12, treeBottom() - TREE_TOP + 22, 0x70000000, 0xFF404040);
        MythDraw.scissor(graphics, 7, TREE_TOP - 17, width - 7, treeBottom() + 3);
        for (SkillNode node : tree.nodes().values()) {
            for (String required : node.requires()) {
                SkillNode other = tree.node(required);
                if (other != null) {
                    connect(graphics, other, node, progress.nodes().contains(required) ? 0xFFB0A060 : 0xFF505050);
                }
            }
        }
        SkillNode hovered = null;
        String hoveredKey = null;
        for (Map.Entry<String, SkillNode> entry : tree.nodes().entrySet()) {
            SkillNode node = entry.getValue();
            int x = nodeX(node);
            int y = nodeY(node);
            CharacterLogic.UnlockState state = CharacterLogic.unlockState(tree, progress, entry.getKey(), status.points());
            int border = switch (state) {
                case UNLOCKED -> CharacterLogic.revoked(tree, progress).contains(entry.getKey()) ? 0xFF606060 : 0xFF60D060;
                case AVAILABLE -> 0xFFE0D040;
                case REVOKED, EXCLUSIVE -> 0xFF803030;
                default -> 0xFF505050;
            };
            MythDraw.panel(graphics, x, y, NODE, NODE, state == CharacterLogic.UnlockState.UNLOCKED ? 0xC0203020 : 0xC0101010, border);
            if (entry.getKey().equals(picked)) {
                MythDraw.frame(graphics, x - 2, y - 2, NODE + 4, NODE + 4, 0xFFFFFFFF);
            }
            MythDraw.item(graphics, MythDraw.icon(node.icon()), x + 3, y + 3);
            if (state != CharacterLogic.UnlockState.UNLOCKED && state != CharacterLogic.UnlockState.AVAILABLE) {
                MythDraw.fill(graphics, x + 1, y + 1, x + NODE - 1, y + NODE - 1, 0x90000000);
            }
            if (mouseX >= x && mouseX < x + NODE && mouseY >= y && mouseY < y + NODE && mouseY < treeBottom()) {
                hovered = node;
                hoveredKey = entry.getKey();
            }
        }
        MythDraw.endScissor(graphics);
        int slots = ClientState.settings().slots(path);
        for (int i = 0; i < slots; i++) {
            int x = slotX(i);
            int y = slotY();
            MythDraw.panel(graphics, x, y, SLOT, SLOT, 0xA0000000, 0xFF8C7A4E);
            String key = progress.slot(i);
            if (CharacterLogic.isActiveSkill(tree, progress, key)) {
                MythDraw.item(graphics, MythDraw.icon(tree.node(key).icon()), x + 2, y + 2);
                MythDraw.cooldown(graphics, x + 2, y + 2, 16, ClientState.cooldownFraction(CharacterData.cooldownKey(path, key)));
            }
            if (!KeyBindings.slot(path, i).isUnbound()) {
                MythDraw.text(graphics, KeyBindings.slot(path, i).getTranslatedKeyMessage(), x + 1, y - 10, 0xFFB0B0B0);
            }
            if (mouseX >= x && mouseX < x + SLOT && mouseY >= y && mouseY < y + SLOT) {
                MythDraw.tooltip(graphics, List.of(Component.translatable("mythbound.screen.slot_help")), mouseX, mouseY);
            }
        }
        if (slots == 0) {
            MythDraw.centered(graphics, Component.translatable("mythbound.screen.no_slots"), width / 2, slotY() + 6, 0xFFA0A0A0);
        }
        if (hovered != null) {
            MythDraw.tooltip(graphics, tooltip(tree, progress, hoveredKey, hovered, status.points()), mouseX, mouseY);
        }
    }

    private void connect(GuiGraphicsExtractor graphics, SkillNode from, SkillNode to, int color) {
        int x0 = nodeX(from) + NODE / 2;
        int y0 = nodeY(from) + NODE / 2;
        int x1 = nodeX(to) + NODE / 2;
        int y1 = nodeY(to) + NODE / 2;
        int midY = (y0 + y1) / 2;
        MythDraw.fill(graphics, x0, Math.min(y0, midY), x0 + 1, Math.max(y0, midY) + 1, color);
        MythDraw.fill(graphics, Math.min(x0, x1), midY, Math.max(x0, x1) + 1, midY + 1, color);
        MythDraw.fill(graphics, x1, Math.min(midY, y1), x1 + 1, Math.max(midY, y1) + 1, color);
    }

    private List<Component> tooltip(SkillTree tree, PathProgress progress, String key, SkillNode node, int points) {
        List<Component> lines = new ArrayList<>();
        lines.add(node.name().copy().withStyle(ChatFormatting.YELLOW));
        for (var line : MythDraw.wrap(node.description(), 200)) {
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

    private static String toString(net.minecraft.util.FormattedCharSequence sequence) {
        StringBuilder builder = new StringBuilder();
        sequence.accept((index, style, codePoint) -> {
            builder.appendCodePoint(codePoint);
            return true;
        });
        return builder.toString();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        SkillTree tree = ClientState.tree(path);
        if (tree == null) {
            return false;
        }
        PathProgress progress = ClientState.character().path(path);
        double mouseX = event.x();
        double mouseY = event.y();
        boolean right = event.button() == 1;
        for (int i = 0; i < ClientState.settings().slots(path); i++) {
            if (mouseX >= slotX(i) && mouseX < slotX(i) + SLOT && mouseY >= slotY() && mouseY < slotY() + SLOT) {
                if (right) {
                    ClientServices.PLATFORM.sendToServer(new SetSlotPayload(path, i, ""));
                } else if (!picked.isEmpty()) {
                    ClientServices.PLATFORM.sendToServer(new SetSlotPayload(path, i, picked));
                    picked = "";
                }
                return true;
            }
        }
        if (mouseY >= treeBottom()) {
            return false;
        }
        for (Map.Entry<String, SkillNode> entry : tree.nodes().entrySet()) {
            SkillNode node = entry.getValue();
            int x = nodeX(node);
            int y = nodeY(node);
            if (mouseX < x || mouseX >= x + NODE || mouseY < y || mouseY >= y + NODE) {
                continue;
            }
            String key = entry.getKey();
            if (right) {
                picked = CharacterLogic.isActiveSkill(tree, progress, key) ? key : "";
                return true;
            }
            if (CharacterLogic.unlockState(tree, progress, key, ClientState.status(path).points()) == CharacterLogic.UnlockState.AVAILABLE) {
                unlock(key, node);
            }
            return true;
        }
        return false;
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
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        this.scrollY = Math.max(0, this.scrollY - (int) (scrollY * 12));
        return true;
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (KeyBindings.characterScreen() != null && KeyBindings.characterScreen().matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}
