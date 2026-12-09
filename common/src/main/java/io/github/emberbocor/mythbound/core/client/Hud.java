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
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Resource bars and skill slots near the hotbar; position from the client config. */
public final class Hud {
    private static final int SLOT = 18;
    private static final int GAP = 2;
    private static final int GROUP_GAP = 6;
    private static final int BAR_HEIGHT = 4;

    private Hud() {
    }

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ClientConfig.hudEnabled() || minecraft.options.hideGui || minecraft.player == null || minecraft.player.isSpectator()
                || !ClientState.received() || !ClientState.character().created()) {
            return;
        }
        int originSlots = ClientState.settings().slots(PathType.ORIGIN);
        int classSlots = ClientState.settings().slots(PathType.CLASS);
        int slotsWidth = (originSlots + classSlots) * (SLOT + GAP) + (originSlots > 0 && classSlots > 0 ? GROUP_GAP : 0);
        int width = Math.max(slotsWidth, 82);
        ResourceDefinition originBar = ClientState.resource(PathType.ORIGIN);
        ResourceDefinition classBar = ClientState.resource(PathType.CLASS);
        int bars = (originBar != null ? 1 : 0) + (classBar != null ? 1 : 0);
        int height = SLOT + bars * (BAR_HEIGHT + 3);
        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();
        int x;
        int y;
        switch (ClientConfig.hudAnchor()) {
            case HOTBAR_LEFT -> {
                x = screenWidth / 2 - 91 - 29 - 4 - width;
                y = screenHeight - height - 2;
            }
            case BOTTOM_LEFT -> {
                x = 4;
                y = screenHeight - height - 4;
            }
            case BOTTOM_RIGHT -> {
                x = screenWidth - width - 4;
                y = screenHeight - height - 4;
            }
            case TOP_LEFT -> {
                x = 4;
                y = 4;
            }
            case TOP_RIGHT -> {
                x = screenWidth - width - 4;
                y = 4;
            }
            default -> {
                x = screenWidth / 2 + 91 + 6;
                y = screenHeight - height - 2;
            }
        }
        x += ClientConfig.hudOffsetX();
        y += ClientConfig.hudOffsetY();
        CharacterData character = ClientState.character();
        int barY = y;
        if (originBar != null) {
            drawBar(graphics, originBar, character.path(PathType.ORIGIN).resource(), x, barY, width);
            barY += BAR_HEIGHT + 3;
        }
        if (classBar != null) {
            drawBar(graphics, classBar, character.path(PathType.CLASS).resource(), x, barY, width);
        }
        int slotY = y + height - SLOT;
        int slotX = x;
        for (PathType path : PathType.values()) {
            int count = ClientState.settings().slots(path);
            for (int i = 0; i < count; i++) {
                drawSlot(graphics, path, i, slotX, slotY);
                slotX += SLOT + GAP;
            }
            if (count > 0) {
                slotX += GROUP_GAP;
            }
        }
    }

    private static void drawBar(GuiGraphicsExtractor graphics, ResourceDefinition resource, float value, int x, int y, int width) {
        MythDraw.bar(graphics, x, y + 1, width, BAR_HEIGHT, value / resource.max(), resource.color());
        if (ClientConfig.showResourceNumbers()) {
            MythDraw.small(graphics, Component.literal(String.format(Locale.ROOT, "%d", (int) value)), x + width + 3, y + 1, 0xFFFFFFFF);
        }
    }

    private static void drawSlot(GuiGraphicsExtractor graphics, PathType path, int index, int x, int y) {
        MythDraw.panel(graphics, x, y, SLOT, SLOT, 0x90000000, path == PathType.ORIGIN ? 0xFF8C7A4E : 0xFF7A4E4E);
        PathProgress progress = ClientState.character().path(path);
        String key = progress.slot(index);
        SkillTree tree = ClientState.tree(path);
        if (CharacterLogic.isActiveSkill(tree, progress, key)) {
            SkillNode node = tree.node(key);
            MythDraw.item(graphics, MythDraw.icon(node.icon()), x + 1, y + 1);
            String cooldownKey = CharacterData.cooldownKey(path, key);
            MythDraw.cooldown(graphics, x + 1, y + 1, SLOT - 2, ClientState.cooldownFraction(cooldownKey));
            SkillDefinition skill = node.skill().orElseThrow();
            if (skill.cost().isPresent() && !affordable(skill)) {
                MythDraw.fill(graphics, x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0x803050C0);
            }
        }
        KeyMapping mapping = KeyBindings.slot(path, index);
        if (ClientConfig.showKeyLabels() && mapping != null && !mapping.isUnbound()) {
            Component label = mapping.getTranslatedKeyMessage();
            MythDraw.small(graphics, label, x + SLOT - 1 - MythDraw.width(label) * 0.5F, y + SLOT - 5, 0xFFFFFFFF);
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
