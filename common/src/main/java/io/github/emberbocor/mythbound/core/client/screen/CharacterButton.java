package io.github.emberbocor.mythbound.core.client.screen;

import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.client.ClientState;
import io.github.emberbocor.mythbound.core.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

/**
 * The small button in the inventory that opens the character screen. In the survival inventory it sits right of the
 * recipe book button and moves with it; in the creative inventory it is shown on the inventory tab only.
 */
public final class CharacterButton extends ImageButton {
    private static final WidgetSprites SPRITES = new WidgetSprites(Mythbound.id("inventory_button"), Mythbound.id("inventory_button_highlighted"));
    private static final int WIDTH = 20;
    private static final int HEIGHT = 18;

    private final Screen screen;
    @Nullable
    private final AbstractWidget recipeButton;

    private CharacterButton(Screen screen, @Nullable AbstractWidget recipeButton) {
        super(0, 0, WIDTH, HEIGHT, SPRITES, button -> open(), Component.translatable("mythbound.screen.character"));
        this.screen = screen;
        this.recipeButton = recipeButton;
        setTooltip(Tooltip.create(Component.translatable("mythbound.screen.character")));
        place();
    }

    /** Called by the loaders after a screen was built. */
    public static void attach(Screen screen, Consumer<AbstractWidget> add) {
        if (!ClientConfig.inventoryButton() || !ClientState.received() || !ClientState.character().created()) {
            return;
        }
        if (screen instanceof InventoryScreen) {
            AbstractWidget recipeButton = null;
            for (GuiEventListener child : screen.children()) {
                if (child instanceof ImageButton button && recipeButton == null) {
                    recipeButton = button;
                }
            }
            add.accept(new CharacterButton(screen, recipeButton));
        } else if (screen instanceof CreativeModeInventoryScreen) {
            add.accept(new CharacterButton(screen, null));
        }
    }

    private static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.player.closeContainer();
            minecraft.setScreen(new CharacterScreen());
        }
    }

    private boolean available() {
        return !(screen instanceof CreativeModeInventoryScreen creative) || creative.isInventoryOpen();
    }

    private void place() {
        int x;
        int y;
        if (screen instanceof CreativeModeInventoryScreen) {
            x = (screen.width - 195) / 2 + 161;
            y = (screen.height - 136) / 2 + 5;
        } else if (recipeButton != null) {
            x = recipeButton.getX() + recipeButton.getWidth() + 2;
            y = recipeButton.getY();
        } else {
            x = (screen.width - 176) / 2 + 126;
            y = screen.height / 2 - 22;
        }
        setPosition(x + ClientConfig.inventoryButtonOffsetX(), y + ClientConfig.inventoryButtonOffsetY());
    }

    @Override
    public boolean isActive() {
        return super.isActive() && available();
    }

    @Override
    public boolean isHovered() {
        return super.isHovered() && available();
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        place();
        if (available()) {
            super.extractContents(graphics, mouseX, mouseY, a);
        }
    }
}
