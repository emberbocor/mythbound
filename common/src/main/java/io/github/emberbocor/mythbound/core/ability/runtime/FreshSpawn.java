package io.github.emberbocor.mythbound.core.ability.runtime;

import org.jetbrains.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/**
 * Adds an entity Mythbound just created. While it joins the level it counts as new, so the leftover check on loaded
 * entities (which only knows tracked summons and displays) lets it in before its owner starts tracking it.
 */
public final class FreshSpawn {
    @Nullable
    private static Entity joining;

    private FreshSpawn() {
    }

    public static boolean add(ServerLevel level, Entity entity) {
        joining = entity;
        try {
            return level.addFreshEntity(entity);
        } finally {
            joining = null;
        }
    }

    public static boolean isJoining(Entity entity) {
        return entity == joining;
    }
}
