package io.github.emberbocor.mythbound.core.client;

import java.util.Locale;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterData;
import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.character.PathProgress;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.config.ClientConfig;
import io.github.emberbocor.mythbound.core.data.ResourceDefinition;
import io.github.emberbocor.mythbound.core.data.SkillDefinition;
import io.github.emberbocor.mythbound.core.data.SkillNode;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.HumanoidArm;

/**
 * The resource bars and skill slots. Bars in the style of the experience bar, stacked above the slots; slots in the
 * style of hotbar slots, origin and class slots in two groups. Corner anchors are measured from the screen edges; the
 * HUD only moves above the hotbar (and its health and food rows) when it would overlap the hotbar, the offhand slot or
 * the attack indicator.
 */
public final class Hud {
    public static final int SLOT_GAP = 2;
    public static final int GROUP_GAP = 8;
    private static final int BAR_ROW = 10;
    private static final int MARGIN = 4;
    private static final int HOTBAR_HALF = 91;
    private static final int OFFHAND = 29;
    private static final int ATTACK_INDICATOR = 24;
    /** Height of the hotbar with the health, armour, food and air rows above it. */
    private static final int HOTBAR_STACK = 62;

    private Hud() {
    }

    public static int groupWidth(int slots) {
        return slots <= 0 ? 0 : slots * MythDraw.SLOT + (slots - 1) * SLOT_GAP;
    }

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ClientConfig.hudEnabled() || minecraft.options.hideGui || minecraft.player == null || minecraft.player.isSpectator()
                || !ClientState.received() || !ClientState.character().created()) {
            return;
        }
        int originSlots = ClientState.settings().slots(PathType.ORIGIN);
        int classSlots = ClientState.settings().slots(PathType.CLASS);
        int slotsWidth = groupWidth(originSlots) + groupWidth(classSlots) + (originSlots > 0 && classSlots > 0 ? GROUP_GAP : 0);
        ResourceDefinition originBar = ClientState.resource(PathType.ORIGIN);
        ResourceDefinition classBar = ClientState.resource(PathType.CLASS);
        int bars = (originBar != null ? 1 : 0) + (classBar != null ? 1 : 0);
        if (bars == 0 && slotsWidth == 0) {
            return;
        }
        int width = Math.max(slotsWidth, 81);
        int height = bars * BAR_ROW + (slotsWidth > 0 ? MythDraw.SLOT + (bars > 0 ? 1 : 0) : 0);
        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();
        int center = screenWidth / 2;
        boolean offhandRight = minecraft.player.getMainArm().getOpposite() == HumanoidArm.RIGHT;
        int indicator = minecraft.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR ? ATTACK_INDICATOR : 0;
        int hotbarRight = center + HOTBAR_HALF + (offhandRight ? OFFHAND : indicator);
        int hotbarLeft = center - HOTBAR_HALF - (offhandRight ? indicator : OFFHAND);
        int x = switch (ClientConfig.hudAnchor()) {
            case HOTBAR_RIGHT -> hotbarRight + 4;
            case HOTBAR_LEFT -> hotbarLeft - 4 - width;
            case BOTTOM_LEFT, TOP_LEFT -> MARGIN;
            case BOTTOM_RIGHT, TOP_RIGHT -> screenWidth - MARGIN - width;
        };
        x = Math.max(MARGIN, Math.min(screenWidth - MARGIN - width, x + ClientConfig.hudOffsetX()));
        boolean top = ClientConfig.hudAnchor() == ClientConfig.Anchor.TOP_LEFT || ClientConfig.hudAnchor() == ClientConfig.Anchor.TOP_RIGHT;
        int bottom = screenHeight - MARGIN;
        if (!top && x < hotbarRight && x + width > hotbarLeft) {
            bottom = screenHeight - HOTBAR_STACK;
        }
        int y = (top ? MARGIN : bottom - height) + ClientConfig.hudOffsetY();
        CharacterData character = ClientState.character();
        int rowY = y;
        if (originBar != null) {
            drawBar(graphics, originBar, character.path(PathType.ORIGIN).resource(), x, rowY, width);
            rowY += BAR_ROW;
        }
        if (classBar != null) {
            drawBar(graphics, classBar, character.path(PathType.CLASS).resource(), x, rowY, width);
        }
        int slotX = x + width - slotsWidth;
        int slotY = y + height - MythDraw.SLOT;
        for (PathType path : PathType.values()) {
            int count = ClientState.settings().slots(path);
            for (int i = 0; i < count; i++) {
                drawSlot(graphics, path, i, slotX, slotY, ClientConfig.showKeyLabels());
                slotX += MythDraw.SLOT + SLOT_GAP;
            }
            if (count > 0) {
                slotX += GROUP_GAP - SLOT_GAP;
            }
        }
    }

    private static void drawBar(GuiGraphicsExtractor graphics, ResourceDefinition resource, float value, int x, int y, int width) {
        MythDraw.bar(graphics, x, y + 3, width, value / resource.max(), resource.color());
        if (ClientConfig.showResourceNumbers()) {
            Component number = Component.literal(String.format(Locale.ROOT, "%d", (int) value));
            MythDraw.outlined(graphics, number, x + (width - MythDraw.width(number)) / 2, y + 1, ARGB.srgbLerp(0.45F, 0xFF000000 | resource.color(), 0xFFFFFFFF));
        }
    }

    /** One skill slot: icon, cooldown overlay with a countdown, a dark icon when the resource is short, the keybind. */
    public static void drawSlot(GuiGraphicsExtractor graphics, PathType path, int index, int x, int y, boolean keyLabel) {
        MythDraw.slot(graphics, x, y);
        PathProgress progress = ClientState.character().path(path);
        String key = progress.slot(index);
        SkillTree tree = ClientState.tree(path);
        if (CharacterLogic.isActiveSkill(tree, progress, key)) {
            SkillNode node = tree.node(key);
            MythDraw.item(graphics, MythDraw.icon(node.icon()), x + 3, y + 3);
            SkillDefinition skill = node.skill().orElseThrow();
            if (skill.cost().isPresent() && !affordable(skill)) {
                MythDraw.fill(graphics, x + 3, y + 3, x + 19, y + 19, 0xA0000000);
            }
            String cooldownKey = CharacterData.cooldownKey(path, key);
            int ticks = ClientState.cooldown(cooldownKey);
            if (ticks > 0) {
                MythDraw.cooldown(graphics, x + 3, y + 3, 16, ClientState.cooldownFraction(cooldownKey));
                Component seconds = Component.literal(ticks < 200
                        ? String.format(Locale.ROOT, "%.1f", ticks / 20.0F) : Integer.toString((ticks + 19) / 20));
                MythDraw.outlined(graphics, seconds, x + (MythDraw.SLOT - MythDraw.width(seconds)) / 2 + 1, y + 7, 0xFFFFFFFF);
            }
        }
        KeyMapping mapping = KeyBindings.slot(path, index);
        if (keyLabel && mapping != null && !mapping.isUnbound()) {
            Component label = mapping.getTranslatedKeyMessage();
            MythDraw.small(graphics, label, x + MythDraw.SLOT - 3 - MythDraw.width(label) * 0.5F, y + MythDraw.SLOT - 7, 0xFFFFFFFF);
        }
    }

    private static boolean affordable(SkillDefinition skill) {
        var cost = skill.cost().orElseThrow();
        for (PathType path : PathType.values()) {
            PathProgress progress = ClientState.character().path(path);
            if (progress.resourceId().filter(cost.resource()::equals).isPresent()) {
                return progress.resource() >= cost.amount() * ClientState.settings().costMultiplier();
            }
        }
        return false;
    }
}
