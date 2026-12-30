package io.github.emberbocor.mythbound.core.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.client.ClientState;
import io.github.emberbocor.mythbound.core.client.appearance.AppearanceSettings;
import io.github.emberbocor.mythbound.core.client.appearance.AppearanceSettings.Local;
import io.github.emberbocor.mythbound.core.client.appearance.AppearanceState;
import io.github.emberbocor.mythbound.core.client.appearance.OriginAppearances;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.client.render.Palette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

final class AppearancePage {
    static final Identifier GEAR = Mythbound.id("appearance/ui_appearance_settings");
    private static final String[] ROWS = {"show", "emissive", "cape", "quality"};
    private static final Identifier[] ICONS = {
            Mythbound.id("appearance/ui_show_appearance"), Mythbound.id("appearance/ui_emissive_details"),
            Mythbound.id("appearance/ui_hide_cape"), Mythbound.id("appearance/ui_animation_quality")
    };
    private final AppearanceControl[] controls = new AppearanceControl[9];
    private final List<List<FormattedCharSequence>> labels = new ArrayList<>();
    private AppearanceLayout layout;
    private int x;
    private int y;
    private int scroll;
    private int tip = -1;
    private long hoverStart;
    private Local local;
    private AppearanceSettings settings;
    private boolean supported;
    private Optional<Boolean> confirmed = Optional.empty();

    AppearancePage() {
        for (int i = 0; i < controls.length; i++) controls[i] = new AppearanceControl(this, i);
    }

    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("mythbound.screen.appearance." + key, args);
    }

    private static String side(int index) {
        return index % 2 == 0 ? "you" : "others";
    }

    void init(int left, int top, int width, int height, Consumer<AppearanceControl> add) {
        x = left;
        y = top;
        tip = -1;
        labels.clear();
        layout = new AppearanceLayout(width, height, (i, available) -> {
            var lines = MythDraw.wrap(text(ROWS[i]), available);
            labels.add(lines);
            return lines.size();
        });
        position(scroll);
        controls[8].setRectangle(150, 20, x + (width - 150) / 2, y + height - 27);
        refresh();
        for (var control : controls) add.accept(control);
    }

    private void position(int offset) {
        scroll = Math.clamp(offset, 0, layout.maxScroll);
        tip = -1;
        for (int i = 0; i < 8; i++) {
            int width = layout.controlWidth(i);
            controls[i].setRectangle(width, i < 6 ? 16 : 20, x + layout.center(i % 2) - width / 2,
                    y + layout.controlY(i, scroll));
        }
    }

    void reveal(int index) {
        int offset = layout.reveal(index, scroll);
        if (scroll != offset) position(offset);
    }

    boolean inList(double mx, double my) {
        return mx >= x + 12 && mx < x + layout.width - 12 && my >= y + layout.listY && my < y + layout.listY + layout.listHeight;
    }

    boolean scroll(double mx, double my, double dy) {
        if (!inList(mx, my) || layout.maxScroll == 0 || dy == 0) return false;
        position(scroll - (int) Math.copySign(Math.max(1, Math.round(Math.abs(dy) * 18)), dy));
        return true;
    }

    private void refresh() {
        settings = AppearanceState.settings();
        supported = AppearanceState.supported();
        confirmed = supported ? AppearanceState.showAppearance() : Optional.empty();
        controls[0].active = confirmed.isPresent() && !settings.pending();
        Local next = Local.current();
        if (!next.equals(local)) {
            local = next;
            controls[6].setMessage(text(preset(6)));
            controls[7].setMessage(text(preset(7)));
            controls[8].setMessage(text("reset"));
        }
        controls[8].active = settings.canReset(local, supported, confirmed);
    }

    boolean activate(int index, int direction) {
        refresh();
        if (!controls[index].active) return false;
        if (index == 0) {
            boolean target = direction == 0 ? !confirmed.orElseThrow() : direction > 0;
            if (confirmed.orElseThrow() == target) return false;
            AppearanceState.request(target);
        } else if (index == 8) {
            settings.resetDefaults(local, supported, confirmed, AppearanceState.now(), Local.DEFAULT::save,
                    () -> AppearanceState.request(true, true));
        } else {
            Local next = local.change(index, direction);
            if (next.equals(local)) return false;
            settings.save(next::save, AppearanceState.now());
        }
        refresh();
        return true;
    }

    int value(int index) {
        if (index == 0 && confirmed.isEmpty()) return -1;
        return (index == 0 ? settings.displayed(confirmed.orElseThrow()) : local.enabled(index)) ? 1 : 0;
    }

    boolean marked(long now) {
        return settings.marked(now);
    }

    private String preset(int index) {
        return (index == 6 ? local.you() : local.others()).name().toLowerCase(Locale.ROOT);
    }

    private static boolean inside(AppearanceControl button, int mx, int my) {
        return mx >= button.getX() && mx < button.getRight() && my >= button.getY() && my < button.getBottom();
    }

    void render(GuiGraphicsExtractor g, int mx, int my, float partial) {
        refresh();
        int w = layout.width;
        MythDraw.sprite(g, GEAR, x + 10, y + 8, 16, 16);
        g.text(MythDraw.font(), MythDraw.ellipsize(Component.translatable("mythbound.screen.tab.appearance"), w - 40),
                x + 31, y + 12, 0xFF383838, false);
        if (layout.header > 28) {
            g.text(MythDraw.font(), MythDraw.ellipsize(text("description"), w - 22), x + 11, y + 27, 0xFF565656, false);
        }
        int listY = y + layout.listY;
        int bottom = listY + layout.listHeight;
        MythDraw.inset(g, x + 8, y + layout.header, w - 16, layout.listHeight + 24);
        int hit = -1;
        for (int i = 0; i < 2; i++) {
            int cx = x + layout.center(i);
            var title = MythDraw.ellipsize(text(side(i)), layout.column - 2);
            MythDraw.line(g, title, cx - MythDraw.width(title) / 2, listY - 14, 0xFFFFDC7B, true);
            if (mx >= cx - layout.column / 2 && mx < cx - layout.column / 2 + layout.column
                    && my >= listY - 21 && my < listY) hit = 13 + i;
        }

        MythDraw.scissor(g, x + 12, listY, x + w - 12, bottom);
        for (int i = 0; i < 4; i++) {
            int top = y + layout.top[i] - scroll;
            int h = layout.rows[i];
            if (inList(mx, my) && my >= top && my < top + h) {
                MythDraw.fill(g, x + 12, top, x + w - 12, top + h, 0x18FFFFFF);
                if (mx < x + 12 + layout.label) hit = 9 + i;
            }
            if (i < 3) MythDraw.fill(g, x + 12, top + h - 1, x + w - 12, top + h, Palette.RULE);
            MythDraw.sprite(g, ICONS[i], x + 18, top + (h - 12) / 2, 12, 12);
            var lines = labels.get(i);
            int ty = top + (h - 10 * lines.size() + 1) / 2 + 1;
            for (var line : lines) {
                MythDraw.line(g, line, x + 37, ty, Palette.HEADING, true);
                ty += 10;
            }
        }
        for (int i = 0; i < 8; i++) {
            controls[i].extractRenderState(g, mx, my, partial);
            if (inList(mx, my) && inside(controls[i], mx, my)) hit = i;
        }
        MythDraw.endScissor(g);
        if (layout.maxScroll > 0) {
            int length = Math.max(4, layout.listHeight * layout.listHeight / (layout.listHeight + layout.maxScroll));
            int top = listY + (layout.listHeight - length) * scroll / layout.maxScroll;
            MythDraw.fill(g, x + w - 12, top, x + w - 10, top + length, Palette.SOFT);
        }
        controls[8].extractRenderState(g, mx, my, partial);
        if (inside(controls[8], mx, my)) hit = 8;
        if (settings.error() != AppearanceSettings.Error.NONE) {
            var lines = MythDraw.wrap(error(), w - 20);
            int ty = y + layout.height - 39 - (lines.size() - 1) * 5;
            for (var line : lines) {
                MythDraw.line(g, line, x + (w - MythDraw.width(line)) / 2, ty, Palette.BAD_ON_PANEL, false);
                ty += 10;
            }
        }
        if (Minecraft.getInstance().getLastInputType().isKeyboard()) {
            hit = -1;
            for (int i = 0; i < controls.length; i++) if (controls[i].isFocused()) hit = i;
        }
        long now = AppearanceState.now();
        if (tip != hit) {
            tip = hit;
            hoverStart = now;
        } else if (hit >= 0 && now - hoverStart >= 300) {
            if (hit < 9) {
                mx = controls[hit].getX() + controls[hit].getWidth() / 2;
                my = controls[hit].getY();
            }
            List<FormattedCharSequence> lines = new ArrayList<>();
            for (Component line : tooltip(hit)) lines.addAll(MythDraw.wrap(line, Math.min(208, g.guiWidth() - 20)));
            g.setTooltipForNextFrame(MythDraw.font(), lines, mx, my);
        }
    }

    private Component error() {
        return text("error." + settings.error().name().toLowerCase(Locale.ROOT));
    }

    private MutableComponent title(int index) {
        return text("control", text(ROWS[index / 2]), text(side(index)));
    }

    private MutableComponent state(int index) {
        if (index == 0) {
            if (!supported) return text("unsupported");
            if (confirmed.isEmpty()) return text("initial");
            if (settings.pending()) return text("pending");
        }
        return index >= 6 ? text(preset(index)) : text(value(index) == 1 ? "on" : "off");
    }

    MutableComponent narration(int index) {
        if (index == 8) return controls[8].active ? text("reset") : text("disabled", text("reset"));
        return text("narration", title(index), state(index));
    }

    Component notice() {
        if (settings.error() != AppearanceSettings.Error.NONE) return error();
        if (!controls[0].active) return narration(0);
        return controls[8].active ? Component.empty() : narration(8);
    }

    private List<Component> tooltip(int index) {
        List<Component> lines = new ArrayList<>();
        if (index >= 9) {
            String key = index >= 13 ? side(index - 13) : ROWS[index - 9];
            lines.add(text(key).withColor(0xFFDA75));
            lines.add(text(key + ".tip").withColor(0xFFFFFF));
        } else if (index == 8) {
            lines.add(text("reset").withColor(0xFFDA75));
            lines.add(text(supported ? "reset.tip" : "reset.local").withColor(0xFFFFFF));
            if (!supported) lines.add(text("unsupported").withColor(0xAAAAAA));
            else if (confirmed.isEmpty() || settings.pending()) lines.add(state(0).withColor(0xFFDB68));
            else if (!controls[8].active) lines.add(text("defaults").withColor(0xAAAAAA));
        } else {
            String key = ROWS[index / 2];
            lines.add(title(index).withColor(0xFFDA75));
            lines.add(text(key + "." + side(index)).withColor(0xFFFFFF));
            lines.add(state(index).withColor(!controls[index].active ? 0xFFDB68
                    : index >= 6 ? 0xFFF4C1 : value(index) == 1 ? 0x80E080 : 0xCCCCCC));
            if (index < 2) lines.add(text("policy." + side(index)).withColor(0xAAAAAA));
            if (index >= 6) {
                lines.add(text(preset(index) + ".tip"));
                if (index == 7) lines.add(text("performance").withColor(0xAAAAAA));
                lines.add(text("reverse").withColor(0xAAAAAA));
            }
            if (index > 1) {
                boolean self = index % 2 == 0;
                if (self ? !confirmed.orElse(true) : !local.enabled(1)) {
                    lines.add(text("hidden").withColor(0xAAAAAA));
                } else if (self) {
                    var form = OriginAppearances.INSTANCE.select(ClientState.character(), ClientState.definitions());
                    if (form.isEmpty() || (index >= 4 && form.get().wings().isEmpty())) {
                        lines.add(text("absent").withColor(0xAAAAAA));
                    }
                }
            }
            lines.add(text(index == 0 ? "character" : "device").withColor(0xAAAAAA));
        }
        if (settings.error() != AppearanceSettings.Error.NONE) lines.add(error().copy().withColor(0xFF7C7C));
        return lines;
    }
}
