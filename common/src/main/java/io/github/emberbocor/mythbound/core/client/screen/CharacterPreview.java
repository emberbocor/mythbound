package io.github.emberbocor.mythbound.core.client.screen;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.client.render.EntityPreview;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.client.render.Palette;
import io.github.emberbocor.mythbound.core.client.render.appearance.PreviewModel;
import io.github.emberbocor.mythbound.core.client.render.appearance.PreviewModel.Mode;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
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
    private final Wings wings = new Wings();
    private PreviewCycle cycle = new PreviewCycle();
    private @Nullable PreviewForms forms;
    private @Nullable Identifier origin;
    private @Nullable PathDefinition definition;
    private @Nullable SkillTree tree;
    private @Nullable String branch;
    private boolean locked;
    private boolean resize;
    private int accent = Palette.ORIGIN;
    private long revision;
    private WeakReference<LocalPlayer> owner = new WeakReference<>(null);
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
        resize = true;
        if (!blocked) {
            view.active = Minecraft.getInstance().player != null;
            buttons();
            add.accept(view);
            add.accept(out);
            add.accept(wings);
            add.accept(in);
        }
    }

    void pause() {
        if (camera.pressed()) cycle.interact(camera.time(), false);
        camera.pause();
        hover = -1;
        view.active = out.active = in.active = wings.active = false;
    }

    void close() {
        pause();
        level = null;
        owner.clear();
        origin = null;
        forms = null;
        definition = null;
        tree = null;
        branch = null;
        locked = false;
        cycle = new PreviewCycle();
        revision = 0;
        camera = new PreviewCamera();
        model = new PreviewModel(mode);
        name = Component.empty();
    }

    void tick() {
        var client = Minecraft.getInstance();
        if (level != null && (client.level != level || !owner.refersTo(client.player))) close();
        if (!client.isWindowActive() || client.getOverlay() != null) {
            wings.held = -1;
            pause();
        }
    }

    void wizard(@Nullable Identifier candidate, @Nullable PathDefinition selected, @Nullable SkillTree skills,
                boolean evolution, @Nullable String selectedBranch) {
        tick();
        if (!Objects.equals(candidate, origin)) {
            camera = new PreviewCamera();
            cycle = new PreviewCycle();
            revision = 0;
            model = new PreviewModel(mode);
            forms = null;
            origin = candidate;
        }
        if (selected == null || candidate == null) {
            forms = null;
        } else if (definition != selected || tree != skills || forms == null || forms.stale()) {
            forms = new PreviewForms(candidate, selected, skills);
        }
        definition = selected;
        tree = skills;
        branch = selectedBranch;
        locked = evolution;
    }

    void leaveEvolution(@Nullable Identifier candidate, @Nullable PathDefinition selected,
                        @Nullable SkillTree skills, @Nullable String selectedBranch) {
        // A branch click and navigation can both precede the next extraction. Resolve the card
        // against current definitions before the screen clears it or switches to class data.
        wizard(candidate, selected, skills, true, selectedBranch);
        locked = false;
        if (forms == null) return;
        if (view.active) camera.update(Util.getMillis());
        long now = camera.time();
        forms.configure(cycle, now, true, selectedBranch);
        forms.configure(cycle, now, false, null);
    }

    private void update(LocalPlayer player) {
        long now = camera.time();
        Optional<String> key = Optional.empty();
        boolean swapped = false;
        if (forms != null) {
            forms.configure(cycle, now, locked, branch);
            cycle.advance(now);
            if (revision != cycle.revision()) {
                camera.cancelInspection();
                swapped = true;
                revision = cycle.revision();
                hover = -1;
            }
            var entry = forms.active(cycle);
            name = entry.name();
            accent = entry.color();
            key = entry.visual();
        }
        var previous = model.wings();
        if (model.select(player, origin, key)) camera = new PreviewCamera();
        // select already folds a different form. A skipped full rotation can land on the same form.
        if (swapped && model.wings() == previous) model.fold();
        var action = model.wings();
        if (!model.canSpread()) {
            camera.cancelInspection();
            if (action.inspecting(now)) model.fold();
        } else if (!action.spread()) {
            camera.restore(action.returnStart(), action.end());
        } else if (resize) {
            camera.resize(layout.fit(model.infernal()));
        }
        resize = false;
    }

    private void interact() {
        hover = -1;
        camera.update(Util.getMillis());
        var player = Minecraft.getInstance().player;
        if (player != null) update(player);
        cycle.interact(camera.time(), camera.pressed());
    }

    private void zoom(int step) {
        interact();
        camera.zoomBy(step);
        buttons();
    }

    private void buttons() {
        int count = model.canSpread() ? 3 : 2;
        out.setRectangle(layout.button(), layout.button(), layout.buttonX(0, count), layout.buttonY());
        in.setRectangle(layout.button(), layout.button(), layout.buttonX(count - 1, count), layout.buttonY());
        wings.setRectangle(layout.button(), layout.button(), layout.buttonX(1, 3), layout.buttonY());
        wings.visible = count == 3;
        wings.active = view.active && wings.visible;
        wings.action(model.wings().spread());
        out.active = view.active && camera.target() > 30;
        in.active = view.active && camera.target() < 200;
        if (view.active && (out.isFocused() && !out.active || in.isFocused() && !in.active
                || wings.isFocused() && !wings.active)) {
            var screen = Minecraft.getInstance().screen;
            if (screen != null && screen.children().contains(view)) screen.setFocused(view);
        }
    }

    void render(GuiGraphicsExtractor g, int mx, int my, float partial, boolean blocked,
                Component title) {
        Minecraft client = Minecraft.getInstance();
        tick();
        if (client.player == null || client.level == null || client.player.level() != client.level) {
            close();
            return;
        }
        level = client.level;
        if (!owner.refersTo(client.player)) owner = new WeakReference<>(client.player);
        name = title;
        boolean enabled = !blocked && client.isWindowActive() && client.getOverlay() == null;
        if (enabled) camera.update(Util.getMillis());
        else pause();
        update(client.player);
        view.active = enabled;
        buttons();
        int x = layout.x();
        int y = layout.y();
        int w = layout.width();
        if (layout.wizard()) {
            var line = MythDraw.ellipsize(name, w - 8);
            MythDraw.line(g, line, x + (w - MythDraw.width(line)) / 2, y + 7, accent, true);
            int track = y + 17;
            if (showLabel() && evolved()) {
                var label = MythDraw.ellipsize(text("evolution"), w - 8);
                MythDraw.line(g, label, x + (w - MythDraw.width(label)) / 2, y + 18, 0xFFCCCCCC, true);
                track += 11;
            }
            if (forms != null && cycle.cycling()) {
                int length = Math.round(w * .45F);
                int left = x + (w - length) / 2;
                int size = (int) Math.ceil(length * cycle.progress(camera.time()));
                MythDraw.fill(g, left, track, left + length, track + 1, Palette.RULE);
                if (size > 0) MythDraw.fill(g, left, track, left + size, track + 1, accent);
            }
        }
        var avatar = model.extract(client.player, (float) camera.yaw(), camera.time());
        EntityPreview.draw(g, avatar, layout.scale(camera.zoom(), 24, 44), (float) camera.pitch(),
                view.getX(), view.getY(), view.getWidth(), view.getHeight());
        int shade = forms == null ? 0 : (int) Math.round(255 * (1 - cycle.opacity(camera.time())));
        if (shade > 0) {
            // The entity is a deferred picture-in-picture. Composite over its viewport before controls.
            g.nextStratum();
            MythDraw.fill(g, view.getX(), view.getY(), view.getRight(), view.getBottom(), shade << 24 | 0x1E1E1E);
        }
        if (layout.permanentZoom() || camera.showZoom()) {
            Component percent = text("percent", Math.round(camera.zoom()));
            MythDraw.text(g, percent, view.getRight() - MythDraw.width(percent) - 3, view.getBottom() - 10, 0xFFCCCCCC);
        }
        view.extractRenderState(g, mx, my, partial);
        out.extractRenderState(g, mx, my, partial);
        if (wings.visible) wings.extractRenderState(g, mx, my, partial);
        in.extractRenderState(g, mx, my, partial);
        if (enabled) tooltip(g, mx, my);
    }

    private boolean evolved() {
        return forms != null && !cycle.current().equals(PreviewCycle.BASE);
    }

    private boolean showLabel() {
        return layout.height() >= 160 && layout.width() >= 99;
    }

    private void tooltip(GuiGraphicsExtractor g, int x, int y) {
        boolean heading = layout.wizard() && x >= layout.x() && x < layout.x() + layout.width()
                && y >= layout.y() && y < layout.modelY();
        boolean keys = Minecraft.getInstance().getLastInputType().isKeyboard();
        int hit = camera.pressed() ? -1 : heading ? 3 : view.isHovered() ? 0
                : wings.visible && (wings.isHovered() || keys && wings.isFocused()) ? 4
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
            MythDraw.tooltip(g, evolved() ? List.of(name, text("evolution"), text("progression")) : List.of(name), x, y);
        } else {
            AbstractButton button = hit == 4 ? wings : hit == 1 ? out : in;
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
                cycle.interact(camera.time(), true);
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
                cycle.interact(camera.time(), false);
            }
        }

        @Override
        public void setFocused(boolean focused) {
            super.setFocused(focused);
            if (!focused && camera.pressed()) {
                camera.release();
                cycle.interact(camera.time(), false);
            }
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
                cycle.interact(camera.time(), false);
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
            Component spoken = isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()
                    ? name : getMessage();
            output.add(NarratedElementType.TITLE, text("narration", spoken, camera.target()));
            output.add(NarratedElementType.USAGE, text("keys"));
        }
    }

    private final class Wings extends AbstractButton {
        private boolean folding;
        private int held = -1;

        private final Identifier spread = Mythbound.id("appearance/ui_spread_wings");
        private final Identifier fold = Mythbound.id("appearance/ui_fold_wings");

        Wings() {
            super(0, 0, 0, 0, text("spread"));
            visible = false;
        }

        @Override
        public boolean keyPressed(KeyEvent key) {
            if (!isActive() || !key.isSelection()) return false;
            if (held >= 0) return true;
            held = key.key();
            return super.keyPressed(key);
        }

        @Override
        public boolean keyReleased(KeyEvent key) {
            if (key.key() != held) return false;
            held = -1;
            return true;
        }

        @Override
        public void setFocused(boolean focused) {
            super.setFocused(focused);
            if (!focused) held = -1;
        }

        void action(boolean next) {
            if (folding != next) {
                folding = next;
                setMessage(text(next ? "fold" : "spread"));
            }
        }

        @Override
        public void onPress(InputWithModifiers input) {
            var before = model.wings();
            interact();
            if (before != model.wings() || !model.canSpread()) return;
            before.toggle(camera.time());
            camera.inspect(before.spread(), layout.fit(model.infernal()));
            buttons();
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) {
            extractDefaultSprite(g);
            MythDraw.sprite(g, model.wings().spread() ? fold : spread,
                    getX() + (width - 12) / 2, getY() + (height - 12) / 2, 12, 12, active ? 0xFFFFFFFF : 0x80FFFFFF);
            if (active && isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()) {
                MythDraw.frame(g, getX(), getY(), width, height, 0xFFFFFFFF);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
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
