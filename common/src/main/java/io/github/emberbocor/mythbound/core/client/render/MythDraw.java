package io.github.emberbocor.mythbound.core.client.render;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The thin render module: every GUI drawing call of the mod goes through here, so a new render API only changes this
 * package.
 */
public final class MythDraw {
    public static final int LINE_HEIGHT = 10;

    private MythDraw() {
    }

    public static Font font() {
        return Minecraft.getInstance().font;
    }

    public static void fill(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color) {
        graphics.fill(x0, y0, x1, y1, color);
    }

    public static void frame(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
        graphics.outline(x, y, width, height, color);
    }

    /** A filled box with a border. */
    public static void panel(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int background, int border) {
        graphics.fill(x, y, x + width, y + height, background);
        graphics.outline(x, y, width, height, border);
    }

    public static void text(GuiGraphicsExtractor graphics, Component text, int x, int y, int color) {
        graphics.text(font(), text, x, y, color, true);
    }

    public static void text(GuiGraphicsExtractor graphics, String text, int x, int y, int color) {
        graphics.text(font(), text, x, y, color, true);
    }

    /** Text at half size, its top left corner at {@code x}, {@code y}. */
    public static void small(GuiGraphicsExtractor graphics, Component text, float x, float y, int color) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(0.5F, 0.5F);
        graphics.text(font(), text, 0, 0, color, true);
        graphics.pose().popMatrix();
    }

    public static void centered(GuiGraphicsExtractor graphics, Component text, int centerX, int y, int color) {
        graphics.centeredText(font(), text, centerX, y, color);
    }

    public static void line(GuiGraphicsExtractor graphics, FormattedCharSequence text, int x, int y, int color) {
        graphics.text(font(), text, x, y, color, true);
    }

    public static List<FormattedCharSequence> wrap(Component text, int width) {
        return font().split(text, width);
    }

    public static int width(Component text) {
        return font().width(text);
    }

    public static void item(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
        graphics.item(stack, x, y);
    }

    public static void itemWithCount(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
        graphics.item(stack, x, y);
        graphics.itemDecorations(font(), stack, x, y);
    }

    /** An item icon by id; a barrier when the item does not exist. */
    public static ItemStack icon(Identifier id) {
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return new ItemStack(item == Items.AIR ? Items.BARRIER : item);
    }

    /** A horizontal bar filled to {@code fraction}. */
    public static void bar(GuiGraphicsExtractor graphics, int x, int y, int width, int height, float fraction, int color) {
        graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0xFF000000);
        graphics.fill(x, y, x + width, y + height, 0xFF2A2A2A);
        int filled = Math.round(width * Math.max(0, Math.min(1, fraction)));
        if (filled > 0) {
            graphics.fill(x, y, x + filled, y + height, color);
        }
    }

    /** A dark overlay covering the remaining cooldown, from the top. */
    public static void cooldown(GuiGraphicsExtractor graphics, int x, int y, int size, float fraction) {
        int height = Math.round(size * Math.max(0, Math.min(1, fraction)));
        if (height > 0) {
            graphics.fill(x, y + size - height, x + size, y + size, 0xB0000000);
        }
    }

    public static void tooltip(GuiGraphicsExtractor graphics, List<Component> lines, int mouseX, int mouseY) {
        graphics.setComponentTooltipForNextFrame(font(), lines, mouseX, mouseY);
    }

    public static void scissor(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1) {
        graphics.enableScissor(x0, y0, x1, y1);
    }

    public static void endScissor(GuiGraphicsExtractor graphics) {
        graphics.disableScissor();
    }
}
