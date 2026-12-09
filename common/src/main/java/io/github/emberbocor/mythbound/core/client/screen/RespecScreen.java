package io.github.emberbocor.mythbound.core.client.screen;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.network.ChangeChoicePayload;
import io.github.emberbocor.mythbound.core.network.ScreenKind;
import io.github.emberbocor.mythbound.core.platform.ClientServices;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Opened by the Scroll of Unlearning: reset the skill points of the origin tree or the class tree. */
public class RespecScreen extends Screen {
    public RespecScreen() {
        super(Component.translatable("mythbound.screen.respec"));
    }

    @Override
    protected void init() {
        int y = height / 2;
        for (PathType path : PathType.values()) {
            addRenderableWidget(Button.builder(Component.translatable("mythbound.screen.respec." + path.getSerializedName()), button -> {
                ClientServices.PLATFORM.sendToServer(new ChangeChoicePayload(ScreenKind.RESPEC, path.getSerializedName()));
                onClose();
            }).bounds(width / 2 - 100, y, 200, 20).build());
            y += 24;
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose()).bounds(width / 2 - 100, y + 8, 200, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        MythDraw.centered(graphics, title, width / 2, height / 2 - 40, 0xFFFFFFFF);
        MythDraw.centered(graphics, Component.translatable("mythbound.screen.respec.message"), width / 2, height / 2 - 24, 0xFFB0B0B0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
