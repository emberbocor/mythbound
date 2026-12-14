package io.github.emberbocor.mythbound.core.character;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.data.SkillNode;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import io.github.emberbocor.mythbound.core.network.AppearancePayload;
import io.github.emberbocor.mythbound.core.platform.Services;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** P6a test: sends a player's appearance to itself and to every player tracking it. */
public final class AppearanceSync {
    /** Test stand-in for the stored "Show my appearance" flag (production: a field in CharacterData). */
    private static final Set<UUID> HIDDEN = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, AppearancePayload> LAST = new ConcurrentHashMap<>();

    private AppearanceSync() {
    }

    public static AppearancePayload of(ServerPlayer player) {
        CharacterData data = CharacterService.get(player);
        PathProgress origin = data.path(PathType.ORIGIN);
        if (!data.created() || HIDDEN.contains(player.getUUID()) || origin.id().isEmpty()) {
            return new AppearancePayload(player.getId(), Optional.empty(), "");
        }
        SkillTree tree = CharacterService.tree(data, PathType.ORIGIN);
        String evolution = "";
        int level = -1;
        if (tree != null) {
            for (String key : origin.nodes()) {
                SkillNode node = tree.node(key);
                if (node != null && node.evolution().isPresent() && node.level() > level) {
                    evolution = key;
                    level = node.level();
                }
            }
        }
        return new AppearancePayload(player.getId(), origin.id(), evolution);
    }

    /**
     * After every character sync, but only when the appearance changed: to the player and to every player tracking it.
     * Players that start tracking later get it from {@link #startTracking}. The entity id stays the same on respawn and
     * dimension change; a new login clears the cache (see {@link #remove}).
     */
    public static void update(ServerPlayer player) {
        AppearancePayload payload = of(player);
        if (!payload.equals(LAST.put(player.getUUID(), payload))) {
            Services.PLATFORM.sendToPlayer(player, payload);
            Services.PLATFORM.sendToTracking(player, payload);
        }
    }

    public static void startTracking(Entity target, ServerPlayer tracker) {
        if (target instanceof ServerPlayer player) {
            Services.PLATFORM.sendToPlayer(tracker, of(player));
        }
    }

    public static void setShown(ServerPlayer player, boolean shown) {
        if (shown) {
            HIDDEN.remove(player.getUUID());
        } else {
            HIDDEN.add(player.getUUID());
        }
        update(player);
    }

    public static void remove(ServerPlayer player) {
        LAST.remove(player.getUUID());
    }
}
