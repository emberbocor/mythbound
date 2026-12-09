package io.github.emberbocor.mythbound.core.client.screen;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.client.render.Palette;
import io.github.emberbocor.mythbound.core.network.ChangeChoicePayload;
import io.github.emberbocor.mythbound.core.network.ScreenKind;
import io.github.emberbocor.mythbound.core.platform.ClientServices;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Opened by the Scroll of Unlearning: reset the skill points of the origin tree or the class tree. */
public class RespecScreen extends Screen {
    public RespecScreen() {
        super(Component.translatable("mythbound.screen.respec"));
    }

    private static final int WIDTH = 228;
    private static final int HEIGHT = 124;

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    @Override
    protected void init() {
        int y = top() + 46;
        for (PathType path : PathType.values()) {
            addRenderableWidget(Button.builder(Component.translatable("mythbound.screen.respec." + path.getSerializedName()), button -> {
                ClientServices.PLATFORM.sendToServer(new ChangeChoicePayload(ScreenKind.RESPEC, path.getSerializedName()));
                onClose();
            }).bounds(left() + 14, y, WIDTH - 28, 20).build());
            y += 24;
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose()).bounds(left() + 14, y + 2, WIDTH - 28, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        MythDraw.panel(graphics, left(), top(), WIDTH, HEIGHT + 6);
        MythDraw.label(graphics, title, left() + 8, top() + 7, Palette.LABEL);
        int y = top() + 20;
        for (FormattedCharSequence line : MythDraw.wrap(Component.translatable("mythbound.screen.respec.message"), WIDTH - 16)) {
            MythDraw.line(graphics, line, left() + 8, y, Palette.LABEL, false);
            y += MythDraw.LINE_HEIGHT;
        }
        super.extractRenderState(graphics, mouseX, mouseY, a);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }
}
