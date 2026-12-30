package io.github.emberbocor.mythbound.core.client.screen;

import io.github.emberbocor.mythbound.core.client.appearance.AppearanceState;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.ARGB;

final class AppearanceControl extends AbstractButton {
    private final AppearancePage page;
    private final int index;
    private float from;
    private int target = -1;
    private long started;

    AppearanceControl(AppearancePage page, int index) {
        super(0, 0, 0, 0, Component.empty());
        this.page = page;
        this.index = index;
    }

    @Override
    public void onPress(InputWithModifiers input) {
        page.activate(index, input instanceof MouseButtonEvent mouse && mouse.button() == 1 ? -1 : 0);
    }

    @Override
    protected boolean isValidClickButton(MouseButtonInfo button) {
        return super.isValidClickButton(button) || (index == 6 || index == 7) && button.button() == 1;
    }

    @Override
    public boolean isMouseOver(double x, double y) {
        return (index == 8 || page.inList(x, y)) && super.isMouseOver(x, y);
    }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        if (focused && index != 8) page.reveal(index);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (index != 8 && (event.isSelection() || event.isLeft() || event.isRight())) page.reveal(index);
        if (index != 8 && (event.isLeft() || event.isRight())) {
            if (isActive() && page.activate(index, event.isRight() ? 1 : -1)) {
                playDownSound(Minecraft.getInstance().getSoundManager());
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    protected MutableComponent createNarrationMessage() {
        return page.narration(index);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        if (index >= 6) {
            extractDefaultSprite(graphics);
            var label = MythDraw.ellipsize(getMessage(), width - 6);
            MythDraw.line(graphics, label, getX() + (width - MythDraw.width(label)) / 2, getY() + 6,
                    active ? 0xFFFFFFFF : 0xFFAAAAAA, true);
        } else {
            drawSwitch(graphics, AppearanceState.now());
        }
    }

    private float position(long now) {
        return from + (target - from) * Math.clamp((now - started) / 100.0F, 0, 1);
    }

    private void drawSwitch(GuiGraphicsExtractor g, long now) {
        int x = getX();
        int y = getY();
        int next = page.value(index);
        if (target != next) {
            from = target < 0 ? next : position(now);
            started = now;
            target = next;
        }
        int border = index == 0 && page.marked(now) ? 0xFFFFDD43
                : active && isHoveredOrFocused() ? 0xFFFFFFFF : 0xFF101010;
        MythDraw.fill(g, x, y, x + width, y + height, border);
        float f = target < 0 ? 0 : position(now);
        MythDraw.fill(g, x + 1, y + 1, x + width - 1, y + height - 1, ARGB.srgbLerp(f, 0xFF505050, 0xFF548C32));
        MythDraw.fill(g, x + 1, y + 1, x + width - 1, y + 3, ARGB.srgbLerp(f, 0xFF303030, 0xFF345A1F));
        if (target < 0) {
            MythDraw.fill(g, x + 12, y + 8, x + 20, y + 9, 0xFFBBBBBB);
            return;
        }
        if (f > 0.5F) {
            MythDraw.fill(g, x + 8, y + 5, x + 10, y + 12, 0xFFFFFFFF);
        } else {
            MythDraw.frame(g, x + width - 12, y + 5, 6, 7, 0xFFFFFFFF);
        }
        int left = x + 1 + Math.round((width - height) * f);
        int right = left + height - 2;
        MythDraw.fill(g, left, y + 1, right, y + height - 1, 0xFFFFFFFF);
        MythDraw.fill(g, left + 1, y + 2, right, y + height - 1, 0xFF929292);
        MythDraw.fill(g, left + 1, y + 2, right - 1, y + height - 3, 0xFFE6E6E6);
    }
}
