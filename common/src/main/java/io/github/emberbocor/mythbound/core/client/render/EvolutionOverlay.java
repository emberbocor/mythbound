package io.github.emberbocor.mythbound.core.client.render;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.data.Icon;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/**
 * The evolution animation on screen: a warm flash (origin only), the branch emblem bouncing in at the top centre with
 * rays turning behind it, then the title lines; everything fades out at the end. Drawn as a HUD layer, so the player
 * keeps moving; a screen that implements {@link Host} draws it on top of itself instead.
 */
public final class EvolutionOverlay {
    private static final int FLASH_AT = 200;
    private static final int FLASH_TIME = 500;
    private static final int EMBLEM_AT = 500;
    private static final int TEXT_AT = 1000;
    private static final int TEXT_FADE = 300;
    private static final int FADE_OUT = 600;
    private static final float[] BOUNCE = {0.5F, 0.8F, 1.15F, 0.95F};
    private static final int BOUNCE_STEP = 80;

    /** A screen that draws the animation over itself. */
    public interface Host {
    }

    private record Animation(Icon emblem, int color, boolean evolution, Component intro, Component title, Component subtitle) {
        int duration() {
            return evolution ? 3600 : 2600;
        }
    }

    @Nullable
    private static Animation animation;
    private static long start;

    private EvolutionOverlay() {
    }

    /** Starts the animation: {@code evolution} for an origin evolution, else the smaller class specialization. */
    public static void play(Icon emblem, int color, boolean evolution, Component intro, Component title, Component subtitle) {
        animation = new Animation(emblem, color, evolution, intro, title, subtitle);
        start = Util.getMillis();
    }

    public static boolean playing() {
        return animation != null && Util.getMillis() - start < animation.duration();
    }

    /** HUD layer. */
    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.options.hideGui && !(minecraft.screen instanceof Host)) {
            draw(graphics);
        }
    }

    /** Draws the current frame, if an animation is playing. */
    public static void draw(GuiGraphicsExtractor graphics) {
        Animation current = animation;
        if (current == null) {
            return;
        }
        long time = Util.getMillis() - start;
        int duration = current.duration();
        if (time >= duration) {
            animation = null;
            return;
        }
        float fade = time > duration - FADE_OUT ? (duration - time) / (float) FADE_OUT : 1F;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        if (current.evolution() && time >= FLASH_AT && time < FLASH_AT + FLASH_TIME) {
            float flash = 1F - (time - FLASH_AT) / (float) FLASH_TIME;
            graphics.fill(0, 0, width, height, ARGB.color(Math.round(150 * flash * flash), 0xFFE7B5));
        }
        if (time < EMBLEM_AT) {
            return;
        }
        int size = current.evolution() ? 48 : 32;
        int centerX = width / 2;
        int top = Math.max(8, height / 10);
        int centerY = top + size / 2;
        drawRays(graphics, current, centerX, centerY, size, time, fade);
        int step = (int) ((time - EMBLEM_AT) / BOUNCE_STEP);
        int shown = step < BOUNCE.length ? Math.round(size * BOUNCE[step]) : size;
        MythDraw.icon(graphics, current.emblem(), centerX - shown / 2, centerY - shown / 2, shown, ARGB.white(fade));
        if (time < TEXT_AT) {
            return;
        }
        float textAlpha = Math.min(1F, (time - TEXT_AT) / (float) TEXT_FADE) * fade;
        int alpha = Math.round(255 * textAlpha);
        if (alpha < 8) {
            return;
        }
        int y = top + size + (current.evolution() ? 10 : 7);
        MythDraw.fill(graphics, 0, y - 4, width, y + 44, ARGB.color(Math.round(90 * textAlpha), 0));
        graphics.centeredText(MythDraw.font(), current.intro(), centerX, y, ARGB.color(alpha, 0xE0E0E0));
        float scale = MythDraw.width(current.title()) * 2 <= width - 16 ? 2F : 1F;
        float titleWidth = MythDraw.width(current.title()) * scale;
        MythDraw.scaled(graphics, current.title(), centerX - titleWidth / 2F, y + 11, scale, ARGB.color(alpha, current.color()), true);
        graphics.centeredText(MythDraw.font(), current.subtitle(), centerX, y + 13 + Math.round(9 * scale) + 2, ARGB.color(alpha, 0xBDBDBD));
    }

    /** Thin rays in the accent colour turning slowly behind the emblem. */
    private static void drawRays(GuiGraphicsExtractor graphics, Animation current, int centerX, int centerY, int size, long time, float fade) {
        float appear = Math.min(1F, (time - EMBLEM_AT) / 300F) * fade;
        int rays = current.evolution() ? 12 : 8;
        float length = size * (current.evolution() ? 1.35F : 1.1F);
        float inner = size * 0.25F;
        float turn = time / 1000F * (current.evolution() ? 0.6F : 0.8F);
        graphics.pose().pushMatrix();
        graphics.pose().translate(centerX, centerY);
        for (int i = 0; i < rays; i++) {
            graphics.pose().pushMatrix();
            graphics.pose().rotate(turn + i * Mth.TWO_PI / rays);
            float reach = i % 2 == 0 ? length : length * 0.75F;
            MythDraw.fill(graphics, Math.round(inner), -2, Math.round(reach * 0.7F), 2, ARGB.color(Math.round(110 * appear), current.color()));
            MythDraw.fill(graphics, Math.round(inner), -1, Math.round(reach), 1, ARGB.color(Math.round(80 * appear), current.color()));
            graphics.pose().popMatrix();
        }
        graphics.pose().popMatrix();
    }
}
