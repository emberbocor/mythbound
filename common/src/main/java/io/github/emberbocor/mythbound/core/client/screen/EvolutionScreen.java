package io.github.emberbocor.mythbound.core.client.screen;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.emberbocor.mythbound.core.NaturalWingsEquipment;
import io.github.emberbocor.mythbound.core.ability.NaturalWingsAbility;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentRequest;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentRequest.Action;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentResult;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentResult.Kind;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentResult.Phase;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.character.PathProgress;
import io.github.emberbocor.mythbound.core.client.ClientState;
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
public final class EvolutionScreen extends Screen {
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
    private final Map<String, DetailView> cards = new HashMap<>();
    private int cardHeight;
    private int selected;
    private int held;
    private boolean mouseHeld;
    private boolean keyHeld;
    private static long nextDialog;
    private final long dialog = ++nextDialog;
    private final LocalPlayer owner = Minecraft.getInstance().player;
    private long request;
    private UUID token = EvolutionConsentRequest.NONE;
    private Kind kind = Kind.INVALID;
    private ItemStack preview = ItemStack.EMPTY;
    private long requestedAt;
    private long startedAt;
    private long sentAt;
    private int enterKey;
    private boolean armed;
    private boolean displayed;
    private boolean waiting;
    private boolean checking;
    private boolean watchingNormal;
    private boolean ready;
    private boolean submitted;
    private Button cancel;
    private List<ItemStack> armor = List.of();

    private boolean special() {
        SkillNode node = selectedNode();
        return node != null && node.exclusiveGroup().isPresent() && !node.auto() && node.evolution().isPresent()
                && node.abilities().stream().anyMatch(NaturalWingsAbility.class::isInstance);
    }

    private boolean supported() {
        return owner != null && minecraft.player == owner && minecraft.getConnection() == owner.connection
                && ClientServices.PLATFORM.supportsConsent();
    }

    private void send(Action action) {
        ClientServices.PLATFORM.sendToServer(new EvolutionConsentRequest(dialog, request, path,
                choices.get(selected), token, action));
    }

    private static final List<EquipmentSlot> ARMOR = List.of(EquipmentSlot.CHEST, EquipmentSlot.HEAD,
            EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private boolean changedArmor() {
        if (armor.size() != ARMOR.size()) {
            return true;
        }
        for (int i = 0; i < armor.size(); i++) {
            if (!ItemStack.matches(armor.get(i), owner.getItemBySlot(ARMOR.get(i)))) {
                return true;
            }
        }
        return false;
    }

    private void resetInput() {
        mouseHeld = false;
        keyHeld = false;
        armed = false;
        ready = false;
        held = 0;
    }

    private void discard() {
        if (!submitted && (waiting || watchingNormal || !token.equals(EvolutionConsentRequest.NONE)) && supported()) {
            send(Action.CANCEL);
        }
        resetInput();
        token = EvolutionConsentRequest.NONE;
        waiting = false;
        watchingNormal = false;
        displayed = false;
        request++;
    }

    private void requestOffer() {
        requestOffer(false);
    }

    private void requestOffer(boolean poll) {
        if (submitted) {
            return;
        }
        discard();
        requestedAt = System.nanoTime();
        preview = ItemStack.EMPTY;
        checking = false;
        if (!special() || owner == null) {
            kind = Kind.NORMAL;
        } else {
            armor = ARMOR.stream().map(slot -> owner.getItemBySlot(slot).copy()).toList();
            if (!available()) {
                kind = Kind.INVALID;
            } else if (supported()) {
                // Polling keeps the last refusal visible, never its authorization.
                if (!poll) {
                    kind = Kind.INVALID;
                    checking = true;
                }
                waiting = true;
                send(Action.REQUEST);
            } else {
                kind = ARMOR.stream().anyMatch(slot -> NaturalWingsEquipment.blocks(true, slot, owner.getItemBySlot(slot)))
                        ? Kind.BLOCKED : Kind.NORMAL;
            }
        }
        updateLayout();
    }

    public boolean acceptsCompletion(EvolutionConsentResult result) {
        return submitted && token.equals(result.token()) && matches(result);
    }

    private boolean matches(EvolutionConsentResult result) {
        return result.dialog() == dialog && result.request() == request && result.path() == path
                && result.node().equals(choices.get(selected)) && minecraft.player == owner;
    }

    public void receive(EvolutionConsentResult result) {
        if (!matches(result)) {
            return;
        }
        if (result.phase() == Phase.OFFER) {
            if (!waiting || submitted) {
                return;
            }
            waiting = false;
            checking = false;
            resetInput();
            kind = result.kind();
            watchingNormal = kind == Kind.NORMAL;
            token = kind == Kind.SACRIFICE ? result.token() : EvolutionConsentRequest.NONE;
            preview = result.preview().copy();
            if (kind == Kind.SACRIFICE && (!preview.is(net.minecraft.world.item.Items.ELYTRA)
                    || preview.getCount() != 1 || token.equals(EvolutionConsentRequest.NONE))) {
                kind = Kind.BLOCKED;
            }
            displayed = false;
            updateLayout();
            return;
        }
        if (watchingNormal && result.phase() == Phase.REJECTED && result.kind() == Kind.NORMAL
                && result.token().equals(EvolutionConsentRequest.NONE)) {
            requestOffer();
            return;
        }
        if (!token.equals(result.token()) || token.equals(EvolutionConsentRequest.NONE)) {
            return;
        }
        switch (result.phase()) {
            case READY -> ready = !submitted && (keyHeld || mouseHeld);
            case COMPLETED -> {
                if (submitted) {
                    submitted = false;
                    token = EvolutionConsentRequest.NONE;
                    parent.refresh();
                    minecraft.setScreen(parent);
                }
            }
            case REJECTED -> {
                submitted = false;
                token = EvolutionConsentRequest.NONE;
                requestOffer();
            }
            default -> { }
        }
    }

    public void definitionsChanged() {
        if (!submitted) {
            onClose();
        }
    }

    public void focusLost() {
        if (!submitted) {
            // Native window callbacks only invalidate local state. Send the cancellation on the next tick.
            resetInput();
            requestedAt = 0;
            displayed = false;
        }
    }

    public void pointerMoved(double x, double y) {
        if (mouseHeld && !overHold(x, y)) {
            focusLost();
        }
    }

    private void interruptHold() {
        boolean restart = kind == Kind.SACRIFICE && (mouseHeld || keyHeld);
        resetInput();
        if (restart && !submitted) {
            requestOffer();
        }
    }

    private boolean enabled() {
        return !submitted && !waiting && displayed && available() && (kind == Kind.NORMAL || kind == Kind.SACRIFICE)
                && (!special() || !changedArmor());
    }

    private boolean leftDown() {
        return GLFW.glfwGetMouseButton(minecraft.getWindow().handle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
    }

    private boolean down(int key) {
        return InputConstants.isKeyDown(minecraft.getWindow(), key);
    }

    private void begin(boolean mouse, int key) {
        if (!armed || !enabled() || !minecraft.isWindowActive() || mouseHeld || keyHeld) {
            return;
        }
        armed = false;
        mouseHeld = mouse;
        keyHeld = !mouse;
        enterKey = key;
        if (kind == Kind.SACRIFICE) {
            startedAt = System.nanoTime();
            send(Action.START);
        }
    }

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
        return windowY() + windowHeight() - PAD - holdHeight();
    }

    private List<FormattedCharSequence> warning() {
        String second = ClientState.settings().respecItem() ? "respec" : "final";
        return MythDraw.wrap(Component.translatable("mythbound.screen.evolve.warning." + second), windowWidth() - 2 * PAD - 26);
    }

    private int warningHeight() {
        return Math.max(16, warning().size() * MythDraw.LINE_HEIGHT + 6);
    }

    private Component consentText(String key) {
        return Component.translatable("mythbound.screen.evolve.consent." + key);
    }

    private Component statusLabel() {
        String suffix = path.getSerializedName();
        if (submitted) {
            return consentText("sent." + suffix);
        }
        if ((keyHeld || mouseHeld) && elapsed() >= 1 && !ready) {
            return consentText("keep");
        }
        return consentText("hold." + suffix);
    }

    private int holdHeight() {
        return kind == Kind.SACRIFICE ? Math.max(BUTTON_HEIGHT, 8 + MythDraw.LINE_HEIGHT
                * MythDraw.wrap(consentText("hold." + path.getSerializedName()), holdWidth() - 8).size()) : BUTTON_HEIGHT;
    }

    private List<FormattedCharSequence> panelLines() {
        if (kind == Kind.NORMAL) {
            return List.of();
        }
        Component message = switch (kind) {
            case SACRIFICE -> consentText("warning");
            case BLOCKED -> consentText("blocked." + path.getSerializedName());
            case NOT_READY -> Component.translatable("mythbound.message.wings_not_ready");
            default -> consentText(checking ? "checking" : "invalid");
        };
        return MythDraw.wrap(message, windowWidth() - 2 * PAD - 12);
    }

    private int panelHeight() {
        return kind == Kind.NORMAL ? 0 : (kind == Kind.SACRIFICE ? 32 : 12) + panelLines().size() * MythDraw.LINE_HEIGHT;
    }

    private int warningY() {
        return buttonY() - 5 - warningHeight() - panelHeight();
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
        return mouseX >= holdX() && mouseX < holdX() + holdWidth() && mouseY >= buttonY() && mouseY < buttonY() + holdHeight();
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
        cancel = addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose())
                .bounds(windowX() + PAD, buttonY(), CANCEL_WIDTH, BUTTON_HEIGHT).build());
        cancel.active = !submitted;
        SkillTree tree = ClientState.tree(path);
        cardHeight = cardsHeight();
        for (int i = 0; i < choices.size(); i++) {
            DetailView card = cards.computeIfAbsent(choices.get(i), key -> new DetailView());
            card.clear();
            setCardBounds(card, i);
            SkillNode node = tree == null ? null : tree.node(choices.get(i));
            if (node != null) {
                fill(card, tree, choices.get(i), node);
            }
            card.scrolled(0);
        }
    }

    private void setCardBounds(DetailView card, int index) {
        card.bounds(cardX(index) + 4, cardsY() + 4, cardWidth() - 8, cardHeight - 8 - CARD_LABEL);
    }

    private void updateLayout() {
        cancel.active = !submitted;
        if (cancel.getY() != buttonY()) {
            cancel.setY(buttonY());
        }
        int height = cardsHeight();
        if (cardHeight != height) {
            cardHeight = height;
            for (int i = 0; i < choices.size(); i++) {
                DetailView card = cards.get(choices.get(i));
                setCardBounds(card, i);
                card.scrolled(0);
            }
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

    private float elapsed() {
        return Math.min(1F, (System.nanoTime() - startedAt) / 3_000_000_000F);
    }

    @Override
    public void tick() {
        if (owner == null || owner != minecraft.player || !owner.isAlive() || owner.isRemoved()) {
            minecraft.setScreen(null);
            return;
        }
        long now = System.nanoTime();
        if (submitted) {
            if (now - sentAt >= TimeUnit.SECONDS.toNanos(15)) {
                if (supported()) {
                    send(Action.REQUEST);
                }
                submitted = false;
                token = EvolutionConsentRequest.NONE;
                onClose();
            }
            return;
        }
        if (requestedAt == 0 || special() && changedArmor()) {
            requestOffer();
            return;
        }
        if (special() && (waiting || kind != Kind.NORMAL)) {
            int seconds = waiting ? 5 : kind == Kind.SACRIFICE ? 30 : 1;
            if (now - requestedAt >= TimeUnit.SECONDS.toNanos(seconds)) {
                requestOffer(!checking && kind != Kind.SACRIFICE);
                return;
            }
        }
        if (!minecraft.isWindowActive() || !available()) {
            interruptHold();
            return;
        }
        if (!mouseHeld && !keyHeld) {
            armed = displayed && !leftDown()
                    && !down(GLFW.GLFW_KEY_ENTER) && !down(GLFW.GLFW_KEY_KP_ENTER);
            return;
        }
        if (!enabled() || keyHeld && !down(enterKey) || mouseHeld && (!leftDown()
                || !overHold(minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()),
                        minecraft.mouseHandler.getScaledYPos(minecraft.getWindow())))) {
            interruptHold();
            return;
        }
        if (kind == Kind.SACRIFICE) {
            if (ready && elapsed() >= 1 && supported()) {
                submitted = true;
                sentAt = now;
                cancel.active = false;
                resetInput();
                send(Action.CONFIRM);
            }
        } else if (++held >= ClientConfig.confirmHoldTicks()) {
            confirm();
        }
    }

    private void confirm() {
        String key = choices.get(selected);
        if (watchingNormal) {
            discard();
        }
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
        pending = null;
        // Equipment refusal leaves the node available. The server supplies the action bar.
        if (state == CharacterLogic.UnlockState.AVAILABLE) {
            return;
        }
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
        drawConsent(graphics, mouseX, mouseY);
        displayed = requestedAt != 0 && !waiting;
        drawHold(graphics, mouseX, mouseY, a);
        super.extractRenderState(graphics, mouseX, mouseY, a);
        int card = cardAt(mouseX, mouseY);
        if (card >= 0) {
            List<Component> tooltip = cards.get(choices.get(card)).tooltip(mouseX, mouseY);
            if (tooltip != null) {
                MythDraw.tooltip(graphics, tooltip, mouseX, mouseY);
            }
        }
    }

    private void drawCard(GuiGraphicsExtractor graphics, int index, int mouseX, int mouseY) {
        int x = cardX(index);
        int y = cardsY();
        int w = cardWidth();
        int h = cardsHeight();
        boolean chosen = index == selected;
        MythDraw.inset(graphics, x, y, w, h);
        cards.get(choices.get(index)).render(graphics, mouseX, mouseY);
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

    private void drawConsent(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (kind == Kind.NORMAL) {
            return;
        }
        int x = windowX() + PAD;
        int y = buttonY() - panelHeight();
        int w = windowWidth() - 2 * PAD;
        MythDraw.fill(graphics, x, y, x + w, buttonY() - 4, 0xFF36090D);
        MythDraw.frame(graphics, x, y, w, panelHeight() - 4, 0xFFAA3038);
        int top = y + 4;
        if (kind == Kind.SACRIFICE) {
            graphics.item(preview, x + 5, top);
            graphics.text(MythDraw.font(), MythDraw.ellipsize(preview.getHoverName(), w - 32),
                    x + 26, top + 4, 0xFFFFFFFF, true);
            if (mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < top + 16) {
                graphics.setTooltipForNextFrame(MythDraw.font(), preview, mouseX, mouseY);
            }
            top += 20;
        }
        for (FormattedCharSequence line : panelLines()) {
            MythDraw.line(graphics, line, x + 6, top, 0xFFFF7777, true);
            top += MythDraw.LINE_HEIGHT;
        }
    }

    private void drawHold(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        int x = holdX();
        int y = buttonY();
        int w = holdWidth();
        boolean active = enabled();
        boolean hovered = active && (overHold(mouseX, mouseY) || mouseHeld || keyHeld);
        if (kind == Kind.SACRIFICE) {
            int h = holdHeight();
            MythDraw.fill(graphics, x, y, x + w, y + h, hovered ? 0xFF8F1520 : 0xFF610E19);
            MythDraw.frame(graphics, x, y, w, h, 0xFFCA4653);
            if (mouseHeld || keyHeld || submitted) {
                int fill = Math.round((w - 4) * (submitted ? 1F : elapsed()));
                MythDraw.fill(graphics, x + 2, y + 2, x + 2 + fill, y + h - 2, 0xFFEF2438);
            }
            List<FormattedCharSequence> labels = MythDraw.wrap(statusLabel(), w - 8);
            int top = y + (h - labels.size() * MythDraw.LINE_HEIGHT) / 2 + 1;
            for (FormattedCharSequence line : labels) {
                MythDraw.line(graphics, line, x + (w - MythDraw.width(line)) / 2, top, 0xFFFFFFFF, true);
                top += MythDraw.LINE_HEIGHT;
            }
            return;
        }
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
        if (submitted) {
            return true;
        }
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() != 0) {
            return false;
        }
        if (overHold(event.x(), event.y())) {
            begin(true, 0);
            return true;
        }
        int card = cardAt(event.x(), event.y());
        if (card >= 0 && card != selected) {
            discard();
            selected = card;
            requestOffer();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return true;
        }
        return card >= 0;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && mouseHeld) {
            interruptHold();
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int card = cardAt(mouseX, mouseY);
        return card >= 0 ? cards.get(choices.get(card)).scrolled(scrollY) : super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (submitted) {
            return true;
        }
        if (event.isConfirmation()) {
            begin(false, event.key());
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (event.isConfirmation()) {
            if (keyHeld && event.key() == enterKey) {
                interruptHold();
            }
            return true;
        }
        return super.keyReleased(event);
    }

    @Override
    public void onClose() {
        if (!submitted) {
            parent.refresh();
            minecraft.setScreen(parent);
        }
    }

    @Override
    public void removed() {
        if (!submitted) {
            discard();
        }
        super.removed();
    }

    @Override
    public void resize(int width, int height) {
        if (!submitted) {
            discard();
            requestedAt = 0;
            displayed = false;
        }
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
