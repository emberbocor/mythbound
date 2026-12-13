package io.github.emberbocor.mythbound.core.client.render;

import java.util.List;

import org.joml.Matrix3x2fStack;
import org.joml.Vector2f;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.data.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The thin render module: every GUI drawing call of the mod goes through here, so a new render API only changes this
 * package.
 */
public final class MythDraw {
    public static final int LINE_HEIGHT = 10;
    /** One hotbar slot: 20 pixels inside plus a one pixel frame on each side. */
    public static final int SLOT = 22;
    public static final int BAR_HEIGHT = 5;
    /** Label text on the light panel, as the inventory labels. */
    public static final int LABEL = 0xFF404040;

    public static final Identifier PANEL = Mythbound.id("panel");
    public static final Identifier INSET = Mythbound.id("inset");
    public static final Identifier NODE_SMALL = Mythbound.id("node_small");
    public static final Identifier NODE_SMALL_UNLOCKED = Mythbound.id("node_small_unlocked");
    public static final Identifier NODE_LARGE = Identifier.withDefaultNamespace("advancements/task_frame_unobtained");
    public static final Identifier NODE_LARGE_UNLOCKED = Identifier.withDefaultNamespace("advancements/task_frame_obtained");
    public static final Identifier NODE_SKILL = Identifier.withDefaultNamespace("advancements/goal_frame_unobtained");
    public static final Identifier NODE_SKILL_UNLOCKED = Identifier.withDefaultNamespace("advancements/goal_frame_obtained");
    public static final Identifier NODE_EVOLUTION = Identifier.withDefaultNamespace("advancements/challenge_frame_unobtained");
    public static final Identifier NODE_EVOLUTION_UNLOCKED = Identifier.withDefaultNamespace("advancements/challenge_frame_obtained");
    public static final Identifier RESOURCE_ICON = Mythbound.id("resource_icon");
    private static final Identifier BAR_BACKGROUND = Mythbound.id("resource_bar_background");
    private static final Identifier BAR_PROGRESS = Mythbound.id("resource_bar_progress");
    private static final Identifier HOTBAR = Identifier.withDefaultNamespace("hud/hotbar");
    private static final Identifier DIRT = Identifier.withDefaultNamespace("textures/block/dirt.png");
    private static final Identifier BUTTON = Identifier.withDefaultNamespace("widget/button");
    private static final Identifier BUTTON_DISABLED = Identifier.withDefaultNamespace("widget/button_disabled");
    private static final Identifier SCROLLER = Identifier.withDefaultNamespace("widget/scroller");
    private static final Identifier SCROLLER_BACKGROUND = Identifier.withDefaultNamespace("widget/scroller_background");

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

    public static void sprite(GuiGraphicsExtractor graphics, Identifier sprite, int x, int y, int width, int height) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, height);
    }

    public static void sprite(GuiGraphicsExtractor graphics, Identifier sprite, int x, int y, int width, int height, int color) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, height, color);
    }

    /** The light grey window of the inventory. */
    public static void panel(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        sprite(graphics, PANEL, x, y, width, height);
    }

    /** A darker sunken area inside a panel, for lists, details and the skill tree. */
    public static void inset(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        sprite(graphics, INSET, x, y, width, height);
    }

    /** The old menu background: the dirt block texture, tiled and darkened. */
    public static void dirtBackground(GuiGraphicsExtractor graphics, int width, int height) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, DIRT, 0, 0, 0, 0, width, height, 32, 32, 0xFF404040);
    }

    /**
     * A choice button the screen draws itself: the plain vanilla button, a little lighter while hovered and with a
     * yellow border instead of its own when selected.
     */
    public static void choice(GuiGraphicsExtractor graphics, int x, int y, int width, int height, boolean active, boolean hovered, boolean selected) {
        sprite(graphics, active ? BUTTON : BUTTON_DISABLED, x, y, width, height);
        if (hovered && active) {
            fill(graphics, x + 1, y + 1, x + width - 1, y + height - 1, 0x22FFFFFF);
        }
        if (selected) {
            frame(graphics, x, y, width, height, Palette.TITLE);
        }
    }

    /** A vertical scroll bar for {@code content} pixels shown in {@code height}, scrolled by {@code scroll}. */
    public static void scrollbar(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int content, int scroll) {
        if (content <= height) {
            return;
        }
        int bar = Math.max(8, height * height / content);
        int barY = y + scroll * (height - bar) / (content - height);
        sprite(graphics, SCROLLER_BACKGROUND, x, y, width, height);
        sprite(graphics, SCROLLER, x, barY, width, bar);
    }

    /** One hotbar slot, cut from the vanilla hotbar. Items go at {@code x + 3}, {@code y + 3}. */
    public static void slot(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HOTBAR, 182, 22, 0, 0, x, y, SLOT - 1, SLOT);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HOTBAR, 182, 22, 181, 0, x + SLOT - 1, y, 1, SLOT);
    }

    /** A bar in the style of the experience bar, {@link #BAR_HEIGHT} high, filled with {@code color}. */
    public static void bar(GuiGraphicsExtractor graphics, int x, int y, int width, float fraction, int color) {
        sprite(graphics, BAR_BACKGROUND, x, y, width, BAR_HEIGHT);
        int filled = Math.round(width * Math.max(0, Math.min(1, fraction)));
        if (filled > 0) {
            graphics.enableScissor(x, y, x + filled, y + BAR_HEIGHT);
            sprite(graphics, BAR_PROGRESS, x, y, width, BAR_HEIGHT, 0xFF000000 | color);
            graphics.disableScissor();
        }
    }

    /** The remaining cooldown as a dark overlay that shrinks like the item cooldown. */
    public static void cooldown(GuiGraphicsExtractor graphics, int x, int y, int size, float fraction) {
        float clamped = Math.max(0, Math.min(1, fraction));
        if (clamped > 0) {
            int top = y + (int) Math.floor(size * (1 - clamped));
            graphics.fill(x, top, x + size, top + (int) Math.ceil(size * clamped), 0xB4000000);
        }
    }

    public static void text(GuiGraphicsExtractor graphics, Component text, int x, int y, int color) {
        graphics.text(font(), text, x, y, color, true);
    }

    public static void text(GuiGraphicsExtractor graphics, String text, int x, int y, int color) {
        graphics.text(font(), text, x, y, color, true);
    }

    /** Text without a shadow, as the labels of the inventory. */
    public static void label(GuiGraphicsExtractor graphics, Component text, int x, int y, int color) {
        graphics.text(font(), text, x, y, color, false);
    }

    public static void centeredLabel(GuiGraphicsExtractor graphics, Component text, int centerX, int y, int color) {
        graphics.text(font(), text, centerX - width(text) / 2, y, color, false);
    }

    /** Coloured text with a black outline, as the experience level number. */
    public static void outlined(GuiGraphicsExtractor graphics, Component text, int x, int y, int color) {
        graphics.text(font(), text, x + 1, y, 0xFF000000, false);
        graphics.text(font(), text, x - 1, y, 0xFF000000, false);
        graphics.text(font(), text, x, y + 1, 0xFF000000, false);
        graphics.text(font(), text, x, y - 1, 0xFF000000, false);
        graphics.text(font(), text, x, y, color, false);
    }

    /** Text at {@code scale}, its top left corner at {@code x}, {@code y}. */
    public static void scaled(GuiGraphicsExtractor graphics, Component text, float x, float y, float scale, int color, boolean shadow) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
        graphics.text(font(), text, 0, 0, color, shadow);
        graphics.pose().popMatrix();
    }

    /** Text at half size, its top left corner at {@code x}, {@code y}. */
    public static void small(GuiGraphicsExtractor graphics, Component text, float x, float y, int color) {
        scaled(graphics, text, x, y, 0.5F, color, true);
    }

    public static void centered(GuiGraphicsExtractor graphics, Component text, int centerX, int y, int color) {
        graphics.centeredText(font(), text, centerX, y, color);
    }

    public static void line(GuiGraphicsExtractor graphics, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
        graphics.text(font(), text, x, y, color, shadow);
    }

    /** {@code text} cut to {@code width} with an ellipsis when it is wider. */
    public static FormattedCharSequence ellipsize(Component text, int width) {
        if (width(text) <= width) {
            return text.getVisualOrderText();
        }
        Component ellipsis = Component.literal("…");
        FormattedText cut = font().substrByWidth(text, Math.max(0, width - width(ellipsis)));
        return Language.getInstance().getVisualOrder(FormattedText.composite(cut, ellipsis));
    }

    public static int width(FormattedCharSequence text) {
        return font().width(text);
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

    /** A 16 pixel item icon drawn at {@code scale}, its top left corner at {@code x}, {@code y}. */
    public static void item(GuiGraphicsExtractor graphics, ItemStack stack, float x, float y, float scale) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
        graphics.item(stack, 0, 0);
        graphics.pose().popMatrix();
    }

    public static void itemWithCount(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
        graphics.item(stack, x, y);
        graphics.itemDecorations(font(), stack, x, y);
    }

    /**
     * A node, origin or class icon filling {@code size} GUI pixels from {@code x}, {@code y}. A sprite icon uses the size
     * variant chosen for the shown size in screen pixels ({@link IconSprites#choose}), drawn on whole screen pixels; a
     * missing sprite shows a barrier.
     */
    public static void icon(GuiGraphicsExtractor graphics, Icon icon, int x, int y, int size) {
        icon(graphics, icon, x, y, size, 0xFFFFFFFF);
    }

    /** {@link #icon(GuiGraphicsExtractor, Icon, int, int, int)} tinted with {@code color} (sprites only, for fading). */
    public static void icon(GuiGraphicsExtractor graphics, Icon icon, int x, int y, int size, int color) {
        if (icon.sprite()) {
            Matrix3x2fStack pose = graphics.pose();
            int guiScale = Minecraft.getInstance().getWindow().getGuiScale();
            int shown = Math.round(size * guiScale * pose.m00());
            IconSprites.Variant variant = IconSprites.variant(icon.id(), shown);
            if (variant != null) {
                Vector2f corner = pose.transformPosition(x, y, new Vector2f());
                int offset = (shown - variant.shown()) / 2;
                int screenX = Math.round(corner.x * guiScale) + offset;
                int screenY = Math.round(corner.y * guiScale) + offset;
                pose.pushMatrix();
                pose.identity();
                pose.scale(1F / guiScale);
                sprite(graphics, variant.sprite(icon.id()), screenX, screenY, variant.shown(), variant.shown(), color);
                pose.popMatrix();
                return;
            }
        }
        ItemStack stack = icon.sprite() ? new ItemStack(Items.BARRIER) : icon(icon.id());
        if (size == 16) {
            item(graphics, stack, x, y);
        } else {
            item(graphics, stack, x, y, size / 16F);
        }
    }

    /** The face of a skin (head and hat layer) filling {@code size} GUI pixels. */
    public static void face(GuiGraphicsExtractor graphics, PlayerSkin skin, int x, int y, int size) {
        PlayerFaceExtractor.extractRenderState(graphics, skin, x, y, size);
    }

    /** A dashed outline, as an empty place. */
    public static void dashed(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
        for (int i = 0; i < width; i += 4) {
            fill(graphics, x + i, y, x + Math.min(width, i + 2), y + 1, color);
            fill(graphics, x + i, y + height - 1, x + Math.min(width, i + 2), y + height, color);
        }
        for (int i = 0; i < height; i += 4) {
            fill(graphics, x, y + i, x + 1, y + Math.min(height, i + 2), color);
            fill(graphics, x + width - 1, y + i, x + width, y + Math.min(height, i + 2), color);
        }
    }

    /** An item icon by id; a barrier when the item does not exist. */
    public static ItemStack icon(Identifier id) {
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return new ItemStack(item == Items.AIR ? Items.BARRIER : item);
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
