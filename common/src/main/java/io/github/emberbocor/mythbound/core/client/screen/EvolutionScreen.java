package io.github.emberbocor.mythbound.core.client.screen;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.character.PathProgress;
import io.github.emberbocor.mythbound.core.client.ClientState;
import io.github.emberbocor.mythbound.core.client.render.EvolutionOverlay;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.client.render.Palette;
import io.github.emberbocor.mythbound.core.config.ClientConfig;
import io.github.emberbocor.mythbound.core.data.Evolution;
import io.github.emberbocor.mythbound.core.data.Icon;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.SkillNode;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import io.github.emberbocor.mythbound.core.network.UnlockNodePayload;
import io.github.emberbocor.mythbound.core.platform.ClientServices;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

/**
 * The evolution (origin) or specialization (class) choice: one card per node of the exclusive group, side by side, a
 * permanent-choice warning and a button that has to be held (Enter too) before the unlock is sent. Shown over the
 * character screen, which stays visible behind it.
 */
public final class EvolutionScreen extends Screen implements EvolutionOverlay.Host {
    private static final int MAX_WIDTH = 440;
    private static final int MAX_HEIGHT = 300;
    private static final int PAD = 7;
    private static final int GAP = 6;
    private static final int BUTTON_HEIGHT = 20;
    private static final int CANCEL_WIDTH = 80;
    private static final int HEADER = 24;
    private static final int CARD_LABEL = 12;
    private static final Identifier BUTTON = Identifier.withDefaultNamespace("widget/button");
    private static final Identifier BUTTON_HIGHLIGHTED = Identifier.withDefaultNamespace("widget/button_highlighted");
    private static final Identifier BUTTON_DISABLED = Identifier.withDefaultNamespace("widget/button_disabled");
    private static final SystemToast.SystemToastId REFUSED = new SystemToast.SystemToastId();

    private record Pending(PathType path, String key) {
    }

    /** The unlock sent last, until a character update shows whether the server took it. */
    @Nullable
    private static Pending pending;

    private final CharacterScreen parent;
    private final PathType path;
    private final List<String> choices;
    private final List<DetailView> cards = new ArrayList<>();
    private int selected;
    private int held;
    private boolean mouseHeld;
    private boolean keyHeld;

    public EvolutionScreen(CharacterScreen parent, PathType path, String key) {
        super(Component.translatable("mythbound.screen.evolve.title." + path.getSerializedName()));
        this.parent = parent;
        this.path = path;
        SkillTree tree = ClientState.tree(path);
        this.choices = tree == null ? List.of(key) : CharacterLogic.exclusiveChoices(tree, key);
        this.selected = Math.max(0, choices.indexOf(key));
    }

    // Layout

    private int windowWidth() {
        return Math.min(width - 12, MAX_WIDTH);
    }

    private int windowHeight() {
        return Math.min(height - 8, MAX_HEIGHT);
    }

    private int windowX() {
        return (width - windowWidth()) / 2;
    }

    private int windowY() {
        return (height - windowHeight()) / 2;
    }

    private int buttonY() {
        return windowY() + windowHeight() - PAD - BUTTON_HEIGHT;
    }

    private List<FormattedCharSequence> warning() {
        String second = ClientState.settings().respecItem() ? "respec" : "final";
        return MythDraw.wrap(Component.translatable("mythbound.screen.evolve.warning." + second), windowWidth() - 2 * PAD - 26);
    }

    private int warningHeight() {
        return Math.max(16, warning().size() * MythDraw.LINE_HEIGHT + 6);
    }

    private int warningY() {
        return buttonY() - 5 - warningHeight();
    }

    private int cardsY() {
        return windowY() + PAD + HEADER;
    }

    private int cardsHeight() {
        return warningY() - 5 - cardsY();
    }

    private int cardWidth() {
        return (windowWidth() - 2 * PAD - (choices.size() - 1) * GAP) / choices.size();
    }

    private int cardX(int index) {
        return windowX() + PAD + index * (cardWidth() + GAP);
    }

    private int holdWidth() {
        return windowWidth() - 2 * PAD - CANCEL_WIDTH - GAP;
    }

    private int holdX() {
        return windowX() + PAD + CANCEL_WIDTH + GAP;
    }

    private boolean overHold(double mouseX, double mouseY) {
        return mouseX >= holdX() && mouseX < holdX() + holdWidth() && mouseY >= buttonY() && mouseY < buttonY() + BUTTON_HEIGHT;
    }

    private int cardAt(double mouseX, double mouseY) {
        for (int i = 0; i < choices.size(); i++) {
            if (mouseX >= cardX(i) && mouseX < cardX(i) + cardWidth() && mouseY >= cardsY() && mouseY < cardsY() + cardsHeight()) {
                return i;
            }
        }
        return -1;
    }

    // Content

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose())
                .bounds(windowX() + PAD, buttonY(), CANCEL_WIDTH, BUTTON_HEIGHT).build());
        SkillTree tree = ClientState.tree(path);
        cards.clear();
        for (int i = 0; i < choices.size(); i++) {
            DetailView card = new DetailView();
            card.bounds(cardX(i) + 4, cardsY() + 4, cardWidth() - 8, cardsHeight() - 8 - CARD_LABEL);
            SkillNode node = tree == null ? null : tree.node(choices.get(i));
            if (node != null) {
                fill(card, tree, choices.get(i), node);
            }
            cards.add(card);
        }
    }

    private void fill(DetailView card, SkillTree tree, String key, SkillNode node) {
        int width = card.width();
        card.add(BranchHeader.of(node.icon(), name(node), accent(node), Component.translatable("mythbound.screen.evolve.kind."
                + path.getSerializedName(), node.level()), width));
        if (!node.description().getString().isEmpty()) {
            card.text(node.description(), Palette.SOFT);
            card.gap(4);
        }
        List<SkillNode> along = CharacterLogic.branchNodes(tree, key);
        if (!along.isEmpty()) {
            card.heading(Component.translatable("mythbound.screen.evolve.unlocks"), Palette.TITLE);
            card.gap(2);
            for (SkillNode other : along) {
                card.add(BranchNodeRow.of(other));
            }
        }
    }

    private Component name(SkillNode node) {
        return node.evolution().map(Evolution::name).orElse(node.name());
    }

    private int accent(SkillNode node) {
        PathDefinition definition = ClientState.definition(path);
        return node.evolution().map(evolution -> CharacterLogic.accentColor(evolution, definition, ClientState.definitions().resources()::get))
                .orElse(Palette.TITLE);
    }

    @Nullable
    private SkillNode selectedNode() {
        SkillTree tree = ClientState.tree(path);
        return tree == null ? null : tree.node(choices.get(selected));
    }

    private boolean available() {
        SkillTree tree = ClientState.tree(path);
        PathProgress progress = ClientState.character().path(path);
        return tree != null && CharacterLogic.unlockState(tree, progress, choices.get(selected), ClientState.status(path).points())
                == CharacterLogic.UnlockState.AVAILABLE;
    }

    private Component holdLabel() {
        SkillNode node = selectedNode();
        return Component.translatable("mythbound.screen.evolve.hold." + path.getSerializedName(), node == null ? Component.empty() : name(node));
    }

    // Holding

    @Override
    public void tick() {
        if ((mouseHeld || keyHeld) && available()) {
            if (++held >= ClientConfig.confirmHoldTicks()) {
                confirm();
            }
        } else {
            held = 0;
        }
    }

    private void confirm() {
        String key = choices.get(selected);
        pending = new Pending(path, key);
        ClientServices.PLATFORM.sendToServer(new UnlockNodePayload(path, key));
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        minecraft.setScreen(parent);
    }

    /**
     * After a character update: when the sent choice is unlocked it went through; when the server state no longer
     * allows it, the server refused it and a short message says why.
     */
    public static void characterUpdated() {
        Pending sent = pending;
        if (sent == null) {
            return;
        }
        SkillTree tree = ClientState.tree(sent.path());
        PathProgress progress = ClientState.character().path(sent.path());
        CharacterLogic.UnlockState state = tree == null ? CharacterLogic.UnlockState.UNKNOWN
                : CharacterLogic.unlockState(tree, progress, sent.key(), ClientState.status(sent.path()).points());
        if (state == CharacterLogic.UnlockState.AVAILABLE) {
            return;
        }
        pending = null;
        if (state != CharacterLogic.UnlockState.UNLOCKED) {
            String reason = switch (state) {
                case POINTS -> "points";
                case LEVEL -> "level";
                case EXCLUSIVE -> "exclusive";
                default -> "other";
            };
            Minecraft minecraft = Minecraft.getInstance();
            SystemToast.addOrUpdate(minecraft.getToastManager(), REFUSED,
                    Component.translatable("mythbound.screen.evolve.refused." + sent.path().getSerializedName()),
                    Component.translatable("mythbound.screen.evolve.refused." + reason));
        }
    }

    // Rendering

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        parent.extractBackground(graphics, -1, -1, a);
        graphics.nextStratum();
        parent.extractRenderState(graphics, -1, -1, a);
        graphics.nextStratum();
        MythDraw.fill(graphics, 0, 0, width, height, 0xC0101010);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        int x = windowX();
        int y = windowY();
        int w = windowWidth();
        MythDraw.panel(graphics, x, y, w, windowHeight());
        graphics.text(MythDraw.font(), MythDraw.ellipsize(title, w - 2 * PAD), x + PAD, y + PAD, Palette.LABEL, false);
        Component line = Component.translatable("mythbound.screen.evolve.subtitle." + path.getSerializedName(),
                ClientState.character().path(path).level());
        graphics.text(MythDraw.font(), MythDraw.ellipsize(line, w - 2 * PAD), x + PAD, y + PAD + 11, Palette.MUTED_ON_PANEL, false);
        for (int i = 0; i < choices.size(); i++) {
            drawCard(graphics, i, mouseX, mouseY);
        }
        drawWarning(graphics);
        drawHold(graphics, mouseX, mouseY, a);
        super.extractRenderState(graphics, mouseX, mouseY, a);
        int card = cardAt(mouseX, mouseY);
        if (card >= 0) {
            List<Component> tooltip = cards.get(card).tooltip(mouseX, mouseY);
            if (tooltip != null) {
                MythDraw.tooltip(graphics, tooltip, mouseX, mouseY);
            }
        }
        EvolutionOverlay.draw(graphics);
    }

    private void drawCard(GuiGraphicsExtractor graphics, int index, int mouseX, int mouseY) {
        int x = cardX(index);
        int y = cardsY();
        int w = cardWidth();
        int h = cardsHeight();
        boolean chosen = index == selected;
        MythDraw.inset(graphics, x, y, w, h);
        cards.get(index).render(graphics, mouseX, mouseY);
        Component label = Component.translatable(chosen ? "mythbound.screen.evolve.selected" : "mythbound.screen.evolve.choose");
        if (MythDraw.width(label) > w - 8) {
            label = Component.translatable("mythbound.screen.evolve.choose.short");
        }
        if (!chosen) {
            boolean hovered = cardAt(mouseX, mouseY) == index;
            MythDraw.fill(graphics, x + 1, y + 1, x + w - 1, y + h - 1, hovered ? 0x70000000 : 0xA0000000);
        }
        graphics.centeredText(MythDraw.font(), MythDraw.ellipsize(label, w - 8), x + w / 2, y + h - CARD_LABEL - 1,
                chosen ? Palette.AVAILABLE : Palette.MUTED);
        if (chosen) {
            MythDraw.frame(graphics, x - 1, y - 1, w + 2, h + 2, 0x80FFE45C);
            MythDraw.frame(graphics, x, y, w, h, Palette.AVAILABLE);
        }
    }

    private void drawWarning(GuiGraphicsExtractor graphics) {
        int x = windowX() + PAD;
        int y = warningY();
        int w = windowWidth() - 2 * PAD;
        int h = warningHeight();
        MythDraw.fill(graphics, x, y, x + w, y + h, 0xFF3A1010);
        MythDraw.frame(graphics, x, y, w, h, 0xFF8E2A2A);
        int iconY = y + (h - 12) / 2;
        MythDraw.fill(graphics, x + 5, iconY, x + 17, iconY + 12, 0xFFC03A3A);
        graphics.centeredText(MythDraw.font(), Component.literal("!").withStyle(ChatFormatting.BOLD), x + 11, iconY + 2, 0xFFFFFFFF);
        int lineY = y + (h - warning().size() * MythDraw.LINE_HEIGHT) / 2 + 1;
        for (FormattedCharSequence line : warning()) {
            MythDraw.line(graphics, line, x + 22, lineY, 0xFFF2D4D4, false);
            lineY += MythDraw.LINE_HEIGHT;
        }
    }

    private void drawHold(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        int x = holdX();
        int y = buttonY();
        int w = holdWidth();
        boolean active = available();
        boolean hovered = active && (overHold(mouseX, mouseY) || mouseHeld || keyHeld);
        MythDraw.sprite(graphics, !active ? BUTTON_DISABLED : hovered ? BUTTON_HIGHLIGHTED : BUTTON, x, y, w, BUTTON_HEIGHT);
        if (active && held > 0) {
            float progress = Math.min(1F, (held + ((mouseHeld || keyHeld) ? a : 0F)) / ClientConfig.confirmHoldTicks());
            int fillWidth = Math.round((w - 4) * progress);
            MythDraw.fill(graphics, x + 2, y + 2, x + 2 + fillWidth, y + BUTTON_HEIGHT - 3, 0xC0D8A630);
            MythDraw.fill(graphics, x + 2, y + 2, x + 2 + fillWidth, y + 3, 0xC0FFE08A);
        }
        graphics.centeredText(MythDraw.font(), MythDraw.ellipsize(holdLabel(), w - 8), x + w / 2, y + 6,
                active ? 0xFFFFFFFF : 0xFFA0A0A0);
    }

    // Input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() != 0) {
            return false;
        }
        if (overHold(event.x(), event.y())) {
            mouseHeld = available();
            return true;
        }
        int card = cardAt(event.x(), event.y());
        if (card >= 0 && card != selected) {
            selected = card;
            held = 0;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return true;
        }
        return card >= 0;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0) {
            mouseHeld = false;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int card = cardAt(mouseX, mouseY);
        return card >= 0 ? cards.get(card).scrolled(scrollY) : super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isConfirmation()) {
            keyHeld = true;
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (event.isConfirmation()) {
            keyHeld = false;
            return true;
        }
        return super.keyReleased(event);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void resize(int width, int height) {
        parent.resize(width, height);
        super.resize(width, height);
    }

    // Card blocks

    /** The branch emblem, its name in the accent colour and the kind and level line. */
    private record BranchHeader(Icon icon, int size, List<FormattedCharSequence> name, int color, Component kind) implements DetailView.Block {
        static BranchHeader of(Icon icon, Component name, int color, Component kind, int width) {
            return new BranchHeader(icon, width >= 120 ? 32 : 24, MythDraw.wrap(name.copy().withStyle(ChatFormatting.BOLD), width), color, kind);
        }

        @Override
        public int height() {
            return size + 4 + (name.size() + 1) * MythDraw.LINE_HEIGHT + 4;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
            int center = x + width / 2;
            MythDraw.icon(graphics, icon, center - size / 2, y, size);
            int lineY = y + size + 4;
            for (FormattedCharSequence line : name) {
                MythDraw.line(graphics, line, center - MythDraw.width(line) / 2, lineY, color, true);
                lineY += MythDraw.LINE_HEIGHT;
            }
            FormattedCharSequence kindLine = MythDraw.ellipsize(kind, width);
            MythDraw.line(graphics, kindLine, center - MythDraw.width(kindLine) / 2, lineY, Palette.MUTED, true);
        }
    }

    /** A large node of the branch: its frame and icon, name and level. */
    private record BranchNodeRow(Identifier frame, Icon icon, Component name, Component level) implements DetailView.Block {
        static BranchNodeRow of(SkillNode node) {
            return new BranchNodeRow(TreePage.frame(node, false), node.icon(), node.name(),
                    Component.translatable("mythbound.screen.evolve.level", node.level()));
        }

        @Override
        public int height() {
            return 28;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
            MythDraw.sprite(graphics, frame, x, y, 26, 26);
            MythDraw.icon(graphics, icon, x + 5, y + 5, 16);
            int levelWidth = MythDraw.width(level);
            MythDraw.line(graphics, MythDraw.ellipsize(name, width - 30 - levelWidth - 6), x + 30, y + 9, Palette.TEXT, true);
            MythDraw.text(graphics, level, x + width - levelWidth - 5, y + 9, Palette.MUTED);
        }

        @Override
        public List<Component> tooltip(double mouseX, double mouseY, int x, int y, int width) {
            return mouseX >= x + 30 ? List.of(name) : null;
        }
    }
}
