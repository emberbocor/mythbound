package io.github.emberbocor.mythbound.core.client.screen;

import java.util.List;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.client.render.EntityPreview;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.client.render.Palette;
import io.github.emberbocor.mythbound.core.client.render.appearance.PreviewModel;
import io.github.emberbocor.mythbound.core.client.render.appearance.PreviewModel.Mode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/** Controls and local clock owned by a single screen. The deferred draw never captures this object. */
final class CharacterPreview {
    private final Mode mode;
    private final View view = new View();
    private final Zoom out = new Zoom(-1);
    private final Zoom in = new Zoom(1);
    private PreviewLayout layout;
    private PreviewCamera camera = new PreviewCamera();
    private PreviewModel model;
    private @Nullable ClientLevel level;
    private Component name = Component.empty();
    private int hover = -1;
    private int lastX;
    private int lastY;
    private long entered;

    CharacterPreview(Mode mode) {
        this.mode = mode;
        model = new PreviewModel(mode);
    }

    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("mythbound.screen.preview." + key, args);
    }

    void init(int x, int y, int width, int height, Consumer<AbstractWidget> add, boolean blocked) {
        pause();
        layout = new PreviewLayout(x, y, width, height, mode == Mode.WIZARD);
        view.setRectangle(layout.modelWidth(), layout.modelHeight(), x + 2, layout.modelY());
        out.setRectangle(layout.button(), layout.button(), layout.buttonX(false), layout.buttonY());
        in.setRectangle(layout.button(), layout.button(), layout.buttonX(true), layout.buttonY());
        if (!blocked) {
            view.active = Minecraft.getInstance().player != null;
            buttons();
            add.accept(view);
            add.accept(out);
            add.accept(in);
        }
    }

    void pause() {
        camera.pause();
        hover = -1;
        view.active = out.active = in.active = false;
    }

    void close() {
        pause();
        level = null;
        camera = new PreviewCamera();
        model = new PreviewModel(mode);
        name = Component.empty();
    }

    void tick() {
        var client = Minecraft.getInstance();
        if (client.level != level && level != null) close();
        if (!client.isWindowActive() || client.getOverlay() != null) pause();
    }

    private void interact() {
        hover = -1;
        camera.update(Util.getMillis());
    }

    private void zoom(int step) {
        interact();
        camera.zoomBy(step);
        buttons();
    }

    private void buttons() {
        out.active = view.active && camera.target() > 30;
        in.active = view.active && camera.target() < 200;
        if (view.active && (out.isFocused() && !out.active || in.isFocused() && !in.active)) {
            var screen = Minecraft.getInstance().screen;
            if (screen != null && screen.children().contains(view)) screen.setFocused(view);
        }
    }

    void render(GuiGraphicsExtractor g, int mx, int my, float partial, boolean blocked,
                @Nullable Identifier candidate, Component title) {
        Minecraft client = Minecraft.getInstance();
        tick();
        if (client.player == null || client.level == null || client.player.level() != client.level) {
            close();
            return;
        }
        level = client.level;
        name = title;
        boolean enabled = !blocked && client.isWindowActive() && client.getOverlay() == null;
        if (model.select(client.player, candidate)) camera = new PreviewCamera();
        if (enabled) camera.update(Util.getMillis());
        else pause();
        view.active = enabled;
        buttons();
        int x = layout.x();
        int y = layout.y();
        int w = layout.width();
        if (layout.wizard()) {
            var line = MythDraw.ellipsize(name, w - 8);
            MythDraw.line(g, line, x + (w - MythDraw.width(line)) / 2, y + 7, Palette.ORIGIN, true);
        }
        var avatar = model.extract(client.player, (float) camera.yaw(), camera.time());
        EntityPreview.draw(g, avatar, layout.scale(camera.zoom(), 24, 44), (float) camera.pitch(),
                view.getX(), view.getY(), view.getWidth(), view.getHeight());
        if (layout.permanentZoom() || camera.showZoom()) {
            Component percent = text("percent", Math.round(camera.zoom()));
            MythDraw.text(g, percent, view.getRight() - MythDraw.width(percent) - 3, view.getBottom() - 10, 0xFFCCCCCC);
        }
        view.extractRenderState(g, mx, my, partial);
        out.extractRenderState(g, mx, my, partial);
        in.extractRenderState(g, mx, my, partial);
        if (enabled) tooltip(g, mx, my);
    }

    private void tooltip(GuiGraphicsExtractor g, int x, int y) {
        boolean heading = layout.wizard() && x >= layout.x() && x < layout.x() + layout.width()
                && y >= layout.y() && y < layout.modelY();
        boolean keys = Minecraft.getInstance().getLastInputType().isKeyboard();
        int hit = camera.pressed() ? -1 : heading ? 3 : view.isHovered() ? 0
                : out.isHovered() || keys && out.isFocused() ? 1 : in.isHovered() || keys && in.isFocused() ? 2 : -1;
        if (hit != hover || hit == 0 && (lastX != x || lastY != y)) {
            entered = camera.time();
            hover = hit;
            lastX = x;
            lastY = y;
        }
        if (hit < 0 || camera.time() - entered < (hit == 0 ? 1000 : 300)) return;
        if (hit == 0) {
            MythDraw.tooltip(g, List.of(text("title"), text("drag"), text("reset")), x, y);
        } else if (hit == 3) {
            MythDraw.tooltip(g, List.of(name), x, y);
        } else {
            Zoom button = hit == 1 ? out : in;
            MythDraw.tooltip(g, List.of(button.getMessage()), button.getX(), button.getY());
        }
    }

    private final class View extends AbstractWidget {
        View() {
            super(0, 0, 0, 0, text("title"));
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
            if (!active) return;
            handleCursor(g);
            if (isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()) {
                MythDraw.frame(g, getX(), getY(), width, height, 0xFFFFFFFF);
            }
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (event.button() != 0 || !isMouseOver(event.x(), event.y())) return false;
            if (doubleClick) zoom(0);
            else {
                interact();
                camera.press(event.x(), event.y());
            }
            return true;
        }

        @Override
        protected void onDrag(MouseButtonEvent event, double dx, double dy) {
            if (active && camera.pressed()) {
                interact();
                camera.drag(event.x(), event.y(), width, height);
            }
        }

        @Override
        public void onRelease(MouseButtonEvent event) {
            if (active && camera.pressed()) {
                interact();
                camera.release();
            }
        }

        @Override
        public void setFocused(boolean focused) {
            super.setFocused(focused);
            if (!focused) camera.release();
        }

        @Override
        public boolean mouseScrolled(double x, double y, double dx, double dy) {
            if (!isMouseOver(x, y) || dy == 0) return false;
            interact();
            camera.scroll(dy);
            buttons();
            return true;
        }

        @Override
        public boolean keyPressed(KeyEvent key) {
            if (!active || !isFocused() || key.hasAltDown() || key.hasControlDown()) return false;
            if (key.isLeft() || key.isRight() || key.isUp() || key.isDown()) {
                interact();
                camera.rotate(key.isLeft() ? -1 : key.isRight() ? 1 : 0, key.isUp() ? 1 : key.isDown() ? -1 : 0);
                return true;
            }
            switch (key.key()) {
                case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> zoom(1);
                case GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> zoom(-1);
                case GLFW.GLFW_KEY_HOME -> zoom(0);
                default -> { return false; }
            }
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            output.add(NarratedElementType.TITLE, text("narration", name, camera.target()));
            output.add(NarratedElementType.USAGE, text("keys"));
        }
    }

    private final class Zoom extends AbstractButton {
        private final int step;
        private final Identifier icon;

        Zoom(int step) {
            super(0, 0, 0, 0, text(step < 0 ? "out" : "in"));
            this.step = step;
            icon = Mythbound.id(step < 0 ? "appearance/ui_zoom_out" : "appearance/ui_zoom_in");
        }

        @Override
        public void onPress(InputWithModifiers input) {
            zoom(step);
        }

        @Override
        public boolean shouldTakeFocusAfterInteraction() {
            return active;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) {
            extractDefaultSprite(g);
            MythDraw.sprite(g, icon, getX() + (width - 12) / 2, getY() + (height - 12) / 2,
                    12, 12, active ? 0xFFFFFFFF : 0x80FFFFFF);
            if (active && isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()) {
                MythDraw.frame(g, getX(), getY(), width, height, 0xFFFFFFFF);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
