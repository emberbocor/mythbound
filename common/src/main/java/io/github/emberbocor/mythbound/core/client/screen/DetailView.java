package io.github.emberbocor.mythbound.core.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.client.render.Palette;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * A scrolled column of blocks (text, skill rows, branch buttons, items, stats) in a rectangle, with a small scroll bar
 * when the content is taller than the rectangle. Blocks are laid out for {@link #width()}.
 */
final class DetailView {
    private static final int SCROLLBAR = 4;
    private static final int ROW_GAP = 3;

    interface Block {
        int height();

        void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY);

        default boolean click(double mouseX, double mouseY, int x, int y, int width) {
            return false;
        }
    }

    private final List<Block> blocks = new ArrayList<>();
    private int x;
    private int y;
    private int width;
    private int height;
    private int scroll;

    void bounds(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    /** The width blocks are laid out for: the rectangle without the scroll bar. */
    int width() {
        return width - SCROLLBAR - 3;
    }

    void clear() {
        blocks.clear();
    }

    void resetScroll() {
        scroll = 0;
    }

    private int content() {
        return blocks.stream().mapToInt(Block::height).sum();
    }

    private int maxScroll() {
        return Math.max(0, content() - height);
    }

    // Building

    void add(Block block) {
        blocks.add(block);
    }

    void gap(int pixels) {
        blocks.add(new Gap(pixels));
    }

    void text(Component text, int color) {
        blocks.add(new Lines(MythDraw.wrap(text, width()), color));
    }

    void heading(Component text, int color) {
        text(text.copy().withStyle(ChatFormatting.BOLD), color);
    }

    void rule() {
        blocks.add(new Rule());
    }

    /** A title in bold with a text below, as one entry of a list. */
    void entry(Component title, int titleColor, Component text) {
        heading(title, titleColor);
        if (!text.getString().isEmpty()) {
            text(text, Palette.SOFT);
        }
        gap(3);
    }

    // Input and rendering

    boolean contains(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    boolean scrolled(double scrollY) {
        scroll = Math.clamp(scroll - (int) (scrollY * 12), 0, maxScroll());
        return true;
    }

    boolean clicked(double mouseX, double mouseY) {
        if (!contains(mouseX, mouseY)) {
            return false;
        }
        int blockY = y - scroll;
        for (Block block : blocks) {
            if (mouseY >= blockY && mouseY < blockY + block.height() && block.click(mouseX, mouseY, x, blockY, width())) {
                return true;
            }
            blockY += block.height();
        }
        return false;
    }

    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        scroll = Math.min(scroll, maxScroll());
        boolean inside = contains(mouseX, mouseY);
        MythDraw.scissor(graphics, x, y, x + width, y + height);
        int blockY = y - scroll;
        for (Block block : blocks) {
            if (blockY + block.height() > y && blockY < y + height) {
                block.draw(graphics, x, blockY, width(), inside ? mouseX : -1, inside ? mouseY : -1);
            }
            blockY += block.height();
        }
        MythDraw.endScissor(graphics);
        MythDraw.scrollbar(graphics, x + width - SCROLLBAR, y, SCROLLBAR, height, content(), scroll);
    }

    // Blocks

    record Gap(int height) implements Block {
        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
        }
    }

    record Rule() implements Block {
        @Override
        public int height() {
            return 7;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
            MythDraw.fill(graphics, x, y + 3, x + width, y + 4, Palette.RULE);
        }
    }

    record Lines(List<FormattedCharSequence> lines, int color) implements Block {
        @Override
        public int height() {
            return lines.size() * MythDraw.LINE_HEIGHT;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
            for (int i = 0; i < lines.size(); i++) {
                MythDraw.line(graphics, lines.get(i), x, y + i * MythDraw.LINE_HEIGHT, color, true);
            }
        }
    }

    /** Two blocks side by side, each in half of the width. */
    record Columns(List<Block> left, List<Block> right) implements Block {
        static int columnWidth(int width) {
            return (width - 6) / 2;
        }

        private static int height(List<Block> blocks) {
            return blocks.stream().mapToInt(Block::height).sum();
        }

        @Override
        public int height() {
            return Math.max(height(left), height(right));
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
            int column = columnWidth(width);
            int blockY = y;
            for (Block block : left) {
                block.draw(graphics, x, blockY, column, mouseX, mouseY);
                blockY += block.height();
            }
            blockY = y;
            for (Block block : right) {
                block.draw(graphics, x + width - column, blockY, column, mouseX, mouseY);
                blockY += block.height();
            }
        }
    }

    /** Items with their icon, name and count, flowing over as many rows as needed. */
    record Items(List<ItemStack> stacks, List<Component> labels, int width) implements Block {
        private static final int ROW = 18;

        static Items of(List<ItemStack> stacks, int width) {
            List<Component> labels = stacks.stream().map(stack -> stack.getCount() > 1
                    ? stack.getHoverName().copy().append(" ×" + stack.getCount()) : stack.getHoverName()).toList();
            return new Items(stacks, labels, width);
        }

        private int[] positions() {
            int[] positions = new int[stacks.size() * 2];
            int column = 0;
            int row = 0;
            for (int i = 0; i < stacks.size(); i++) {
                int entry = 18 + MythDraw.width(labels.get(i));
                if (column > 0 && column + entry > width) {
                    column = 0;
                    row++;
                }
                positions[2 * i] = column;
                positions[2 * i + 1] = row;
                column += entry + 8;
            }
            return positions;
        }

        @Override
        public int height() {
            int[] positions = positions();
            return stacks.isEmpty() ? 0 : (positions[positions.length - 1] + 1) * ROW;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
            int[] positions = positions();
            for (int i = 0; i < stacks.size(); i++) {
                int itemX = x + positions[2 * i];
                int itemY = y + positions[2 * i + 1] * ROW;
                MythDraw.item(graphics, stacks.get(i), itemX, itemY);
                MythDraw.text(graphics, labels.get(i), itemX + 18, itemY + 4, Palette.SOFT);
            }
        }
    }

    /**
     * One skill: icon, name and level on the first line, then its kind (active or passive) and description. The name
     * wraps instead of running into the level.
     */
    record SkillRow(ItemStack icon, List<FormattedCharSequence> name, Component level, List<FormattedCharSequence> text) implements Block {
        private static final int TEXT_X = 20;

        static SkillRow of(Identifier icon, Component name, boolean active, int level, Component description, int width) {
            Component levelText = Component.translatable("mythbound.screen.level_short", level);
            int textWidth = width - TEXT_X;
            List<FormattedCharSequence> nameLines = MythDraw.wrap(name.copy().withStyle(ChatFormatting.BOLD),
                    Math.max(20, textWidth - MythDraw.width(levelText) - 6));
            Component kind = Component.translatable(active ? "mythbound.screen.kind.active" : "mythbound.screen.kind.passive")
                    .withColor((active ? Palette.SKILL : Palette.PASSIVE) & 0xFFFFFF);
            Component line = description.getString().isEmpty() ? kind : Component.empty().append(kind).append(" · ").append(description);
            return new SkillRow(MythDraw.icon(icon), nameLines, levelText, MythDraw.wrap(line, textWidth));
        }

        @Override
        public int height() {
            return Math.max(18, (name.size() + text.size()) * MythDraw.LINE_HEIGHT) + ROW_GAP + 2;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
            MythDraw.item(graphics, icon, x, y);
            int lineY = y;
            for (FormattedCharSequence line : name) {
                MythDraw.line(graphics, line, x + TEXT_X, lineY, Palette.HEADING, true);
                lineY += MythDraw.LINE_HEIGHT;
            }
            MythDraw.text(graphics, level, x + width - MythDraw.width(level), y, Palette.MUTED);
            for (FormattedCharSequence line : text) {
                MythDraw.line(graphics, line, x + TEXT_X, lineY, Palette.SOFT, true);
                lineY += MythDraw.LINE_HEIGHT;
            }
        }
    }

    record Branch(String key, Identifier icon, Component name) {
    }

    /** Buttons for the branches of one evolution level, side by side; the selected one is framed. */
    record BranchButtons(List<Branch> branches, String selected, Consumer<String> select, int width) implements Block {
        private static final int HEIGHT = 20;

        /** As many columns as fit the widest name. */
        private int columns() {
            int needed = 26 + branches.stream().mapToInt(branch -> MythDraw.width(branch.name())).max().orElse(0);
            return Math.max(1, Math.min(branches.size(), (width + 4) / (needed + 4)));
        }

        private int buttonWidth() {
            return (width - (columns() - 1) * 4) / columns();
        }

        @Override
        public int height() {
            return ((branches.size() + columns() - 1) / columns()) * (HEIGHT + 4) + 2;
        }

        private int buttonX(int x, int i) {
            return x + (i % columns()) * (buttonWidth() + 4);
        }

        private int buttonY(int y, int i) {
            return y + 1 + (i / columns()) * (HEIGHT + 4);
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
            int buttonWidth = buttonWidth();
            for (int i = 0; i < branches.size(); i++) {
                Branch branch = branches.get(i);
                int bx = buttonX(x, i);
                int by = buttonY(y, i);
                boolean chosen = branch.key().equals(selected);
                boolean hovered = mouseX >= bx && mouseX < bx + buttonWidth && mouseY >= by && mouseY < by + HEIGHT;
                MythDraw.button(graphics, bx, by, buttonWidth, HEIGHT, true, hovered || chosen);
                if (chosen) {
                    MythDraw.frame(graphics, bx, by, buttonWidth, HEIGHT, Palette.TITLE);
                }
                int textWidth = MythDraw.width(branch.name());
                int contentX = bx + Math.max(3, (buttonWidth - 18 - textWidth) / 2);
                MythDraw.item(graphics, MythDraw.icon(branch.icon()), contentX, by + 2);
                MythDraw.text(graphics, branch.name(), contentX + 18, by + 6, chosen ? Palette.TITLE : 0xFFFFFFFF);
            }
        }

        @Override
        public boolean click(double mouseX, double mouseY, int x, int y, int width) {
            for (int i = 0; i < branches.size(); i++) {
                int bx = buttonX(x, i);
                int by = buttonY(y, i);
                if (mouseX >= bx && mouseX < bx + buttonWidth() && mouseY >= by && mouseY < by + HEIGHT) {
                    select.accept(branches.get(i).key());
                    return true;
                }
            }
            return false;
        }
    }

    record Stats(List<StatPreview.Row> rows) implements Block {
        @Override
        public int height() {
            return StatPreview.height();
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
            StatPreview.render(graphics, rows, x, y, width);
        }
    }
}
