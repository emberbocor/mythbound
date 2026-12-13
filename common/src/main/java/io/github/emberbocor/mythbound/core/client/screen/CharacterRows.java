package io.github.emberbocor.mythbound.core.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.character.PathProgress;
import io.github.emberbocor.mythbound.core.client.ClientState;
import io.github.emberbocor.mythbound.core.client.KeyBindings;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.client.render.Palette;
import io.github.emberbocor.mythbound.core.data.Icon;
import io.github.emberbocor.mythbound.core.data.ResourceDefinition;
import io.github.emberbocor.mythbound.core.data.SkillDefinition;
import io.github.emberbocor.mythbound.core.data.SkillNode;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/** The rows of the character screen: passives, skill slots, slot choices, the node header and node facts. */
final class CharacterRows {
    static final int ROW = 22;
    private static final int TEXT_X = 20;
    private static final int RULE = 0xFF333333;
    private static final int HOVER = 0x22FFFFFF;

    private CharacterRows() {
    }

    // Skill text

    static Component seconds(int ticks) {
        float seconds = ticks / 20.0F;
        String text = seconds == Math.round(seconds) ? Integer.toString(Math.round(seconds)) : String.format(Locale.ROOT, "%.1f", seconds);
        return Component.translatable("mythbound.screen.seconds", text);
    }

    static Component points(int points) {
        return points == 1 ? Component.translatable("mythbound.screen.point_count.one") : Component.translatable("mythbound.screen.point_count", points);
    }

    /** The cost with the server cost multiplier, as {@code 20 Heat}. */
    static Optional<Component> cost(SkillDefinition skill) {
        return skill.cost().map(cost -> {
            ResourceDefinition resource = ClientState.definitions().resources().get(cost.resource());
            int amount = Math.round(cost.amount() * ClientState.settings().costMultiplier());
            return Component.translatable("mythbound.screen.cost", amount, resource == null ? Component.literal(cost.resource().toString()) : resource.name());
        });
    }

    /** {@code Cooldown 10 s · 20 Heat}. */
    static Component meta(SkillDefinition skill) {
        List<Component> parts = new ArrayList<>();
        if (skill.cooldown() > 0) {
            parts.add(Component.translatable("mythbound.screen.cooldown", seconds(skill.cooldown())));
        }
        cost(skill).ifPresent(parts::add);
        if (parts.isEmpty()) {
            return Component.translatable("mythbound.screen.no_cost");
        }
        Component meta = parts.getFirst();
        for (int i = 1; i < parts.size(); i++) {
            meta = Component.empty().append(meta).append(" · ").append(parts.get(i));
        }
        return meta;
    }

    static Component keyLabel(PathType path, int index) {
        KeyMapping mapping = KeyBindings.slot(path, index);
        return mapping == null || mapping.isUnbound() ? Component.literal("—") : mapping.getTranslatedKeyMessage();
    }

    static Component group(PathType path) {
        return Component.translatable("mythbound.screen." + path.getSerializedName());
    }

    // Rows

    private static boolean over(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private static void rule(GuiGraphicsExtractor graphics, int x, int y, int width) {
        MythDraw.fill(graphics, x, y, x + width, y + 1, RULE);
    }

    /** A passive node or a resource: icon, name, a coloured source label and one line of description. */
    record PassiveRow(@Nullable Icon icon, int resourceColor, Component name, Component source, int sourceColor, Component description)
            implements DetailView.Block {
        @Override
        public int height() {
            return ROW;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
            rule(graphics, x, y, width);
            if (icon != null) {
                MythDraw.icon(graphics, icon, x, y + 3, 16);
            } else {
                MythDraw.sprite(graphics, MythDraw.RESOURCE_ICON, x, y + 3, 16, 16, 0xFF000000 | resourceColor);
            }
            int sourceWidth = MythDraw.width(source);
            FormattedCharSequence title = MythDraw.ellipsize(name, width - TEXT_X - sourceWidth - 6);
            MythDraw.line(graphics, title, x + TEXT_X, y + 2, Palette.HEADING, true);
            MythDraw.text(graphics, source, x + TEXT_X + MythDraw.width(title) + 6, y + 2, sourceColor);
            if (!description.getString().isEmpty()) {
                MythDraw.line(graphics, MythDraw.ellipsize(description, width - TEXT_X), x + TEXT_X, y + 12, Palette.MUTED, true);
            }
        }

        @Override
        public List<Component> tooltip(double mouseX, double mouseY, int x, int y, int width) {
            List<Component> lines = new ArrayList<>();
            lines.add(name.copy().withStyle(ChatFormatting.YELLOW));
            for (FormattedCharSequence line : MythDraw.wrap(description, 200)) {
                lines.add(Component.literal(plain(line)).withStyle(ChatFormatting.GRAY));
            }
            return lines;
        }
    }

    /** One skill slot: keybind, skill icon and name, cooldown and cost, and the path on the right. */
    record SlotRow(PathType path, int index, Runnable open) implements DetailView.Block {
        @Override
        public int height() {
            return ROW;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
            rule(graphics, x, y, width);
            if (over(mouseX, mouseY, x, y + 1, width, ROW - 1)) {
                MythDraw.fill(graphics, x, y + 1, x + width, y + ROW, HOVER);
            }
            drawKey(graphics, keyLabel(path, index), x, y + 3);
            Component change = Component.translatable("mythbound.screen.change", group(path));
            int changeWidth = MythDraw.width(change);
            MythDraw.text(graphics, change, x + width - changeWidth - 2, y + 7, Palette.MUTED);
            int textX = x + 20 + TEXT_X;
            int textWidth = x + width - changeWidth - 8 - textX;
            PathProgress progress = ClientState.character().path(path);
            SkillTree tree = ClientState.tree(path);
            String key = progress.slot(index);
            if (CharacterLogic.isActiveSkill(tree, progress, key)) {
                SkillNode node = tree.node(key);
                MythDraw.icon(graphics, node.icon(), x + 20, y + 3, 16);
                MythDraw.line(graphics, MythDraw.ellipsize(node.name(), textWidth), textX, y + 2, Palette.HEADING, true);
                MythDraw.line(graphics, MythDraw.ellipsize(meta(node.skill().orElseThrow()), textWidth), textX, y + 12, Palette.MUTED, true);
            } else {
                MythDraw.dashed(graphics, x + 20, y + 3, 16, 16, 0xFF6A6A6A);
                MythDraw.line(graphics, MythDraw.ellipsize(Component.translatable("mythbound.screen.empty_slot"), textWidth), textX, y + 2, Palette.MUTED, true);
                Component hint = Component.translatable("mythbound.screen.assign_hint." + path.getSerializedName());
                MythDraw.line(graphics, MythDraw.ellipsize(hint, textWidth), textX, y + 12, 0xFF7A7A7A, true);
            }
        }

        @Override
        public boolean click(double mouseX, double mouseY, int x, int y, int width) {
            open.run();
            return true;
        }
    }

    /** The keybind of a slot in a small dark box; long names are drawn at half size. */
    static void drawKey(GuiGraphicsExtractor graphics, Component label, int x, int y) {
        MythDraw.fill(graphics, x - 1, y - 1, x + 17, y + 17, 0xFF000000);
        MythDraw.fill(graphics, x, y, x + 16, y + 16, 0xFF3A3A3A);
        MythDraw.fill(graphics, x, y, x + 16, y + 1, 0xFF5A5A5A);
        MythDraw.fill(graphics, x, y, x + 1, y + 16, 0xFF5A5A5A);
        int width = MythDraw.width(label);
        if (width <= 14) {
            MythDraw.text(graphics, label, x + 8 - width / 2, y + 4, 0xFFFFFFFF);
        } else {
            FormattedCharSequence small = MythDraw.ellipsize(label, 30);
            MythDraw.small(graphics, Component.literal(plain(small)), x + 8 - MythDraw.width(small) / 4.0F, y + 6, 0xFFFFFFFF);
        }
    }

    /** A skill that can go in the slot of the pop-up, with a note when it already sits in a slot. */
    record OptionRow(SkillNode node, Component note, boolean here, Runnable pick) implements DetailView.Block {
        @Override
        public int height() {
            return ROW;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
            if (here) {
                MythDraw.fill(graphics, x, y, x + width, y + ROW - 1, 0x1AFFE45C);
            }
            if (over(mouseX, mouseY, x, y, width, ROW - 1)) {
                MythDraw.fill(graphics, x, y, x + width, y + ROW - 1, HOVER);
            }
            MythDraw.fill(graphics, x, y + ROW - 1, x + width, y + ROW, RULE);
            MythDraw.icon(graphics, node.icon(), x + 2, y + 3, 16);
            int noteWidth = MythDraw.width(note);
            MythDraw.text(graphics, note, x + width - noteWidth - 2, y + 7, here ? Palette.TITLE : Palette.MUTED);
            int textWidth = width - TEXT_X - 2 - noteWidth - 6;
            MythDraw.line(graphics, MythDraw.ellipsize(node.name(), textWidth), x + TEXT_X + 2, y + 2, Palette.HEADING, true);
            MythDraw.line(graphics, MythDraw.ellipsize(meta(node.skill().orElseThrow()), textWidth), x + TEXT_X + 2, y + 12, Palette.MUTED, true);
        }

        @Override
        public boolean click(double mouseX, double mouseY, int x, int y, int width) {
            pick.run();
            return true;
        }
    }

    /** The selected node: its frame and icon (twice the tree size when there is room), name, kind and origin. */
    record NodeHeader(Identifier frame, int frameColor, Icon icon, boolean small, int scale, List<FormattedCharSequence> name,
                      Component kind, int kindColor, Component where) implements DetailView.Block {
        static NodeHeader of(Identifier frame, int frameColor, Icon icon, boolean small, Component name, Component kind, int kindColor,
                             Component where, int width) {
            int scale = width >= 150 ? 2 : 1;
            int box = (small ? 18 : 26) * scale;
            return new NodeHeader(frame, frameColor, icon, small, scale,
                    MythDraw.wrap(name.copy().withStyle(ChatFormatting.BOLD), Math.max(20, width - box - 6)), kind, kindColor, where);
        }

        private int box() {
            return (small ? 18 : 26) * scale;
        }

        @Override
        public int height() {
            return Math.max(box(), (name.size() + 2) * MythDraw.LINE_HEIGHT) + 5;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
            int box = box();
            MythDraw.sprite(graphics, frame, x, y, box, box, frameColor);
            int iconSize = (small ? 12 : 16) * scale;
            MythDraw.icon(graphics, icon, x + (box - iconSize) / 2, y + (box - iconSize) / 2, iconSize);
            int textX = x + box + 6;
            int textWidth = width - box - 6;
            int lineY = y + Math.max(0, (box - (name.size() + 2) * MythDraw.LINE_HEIGHT) / 2);
            for (FormattedCharSequence line : name) {
                MythDraw.line(graphics, line, textX, lineY, Palette.HEADING, true);
                lineY += MythDraw.LINE_HEIGHT;
            }
            MythDraw.line(graphics, MythDraw.ellipsize(kind, textWidth), textX, lineY, kindColor, true);
            MythDraw.line(graphics, MythDraw.ellipsize(where, textWidth), textX, lineY + MythDraw.LINE_HEIGHT, Palette.MUTED, true);
        }
    }

    /** A fact of the selected node: the label on the left, the value right aligned and wrapped when long. */
    record FactRow(Component label, List<FormattedCharSequence> value) implements DetailView.Block {
        static FactRow of(Component label, Component value, int width) {
            return new FactRow(label, MythDraw.wrap(value, Math.max(20, width - MythDraw.width(label) - 8)));
        }

        @Override
        public int height() {
            return Math.max(1, value.size()) * MythDraw.LINE_HEIGHT + 1;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
            MythDraw.text(graphics, label, x, y, Palette.MUTED);
            for (int i = 0; i < value.size(); i++) {
                MythDraw.line(graphics, value.get(i), x + width - MythDraw.width(value.get(i)), y + i * MythDraw.LINE_HEIGHT, Palette.TEXT, true);
            }
        }
    }

    static String plain(FormattedCharSequence sequence) {
        StringBuilder builder = new StringBuilder();
        sequence.accept((index, style, codePoint) -> {
            builder.appendCodePoint(codePoint);
            return true;
        });
        return builder.toString();
    }
}
