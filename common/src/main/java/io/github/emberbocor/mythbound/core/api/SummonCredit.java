package io.github.emberbocor.mythbound.core.api;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Kill XP for summons. A summoning ability binds its summon to the owner and the path (origin or class) of the
 * ability; when the summon kills (or deals the killing blow as the direct cause of skill damage), the owner gets the kill
 * XP of that path times the multiplier. A binding lasts while the summon is loaded.
 */
public final class SummonCredit {
    public static final double DEFAULT_KILL_XP_MULTIPLIER = 0.5;
    /** The field a summoning ability adds to its codec, so the multiplier is set per ability. */
    public static final MapCodec<Double> KILL_XP_MULTIPLIER = Codec.doubleRange(0, 100)
            .optionalFieldOf("kill_xp_multiplier", DEFAULT_KILL_XP_MULTIPLIER);
    private static final Map<Entity, Binding> BINDINGS = new WeakHashMap<>();

    public record Binding(UUID owner, double multiplier, PathType path) {
    }

    private SummonCredit() {
    }

    public static synchronized void bind(Entity summon, ServerPlayer owner, double multiplier, PathType path) {
        BINDINGS.put(summon, new Binding(owner.getUUID(), multiplier, path));
    }

    public static synchronized void unbind(Entity summon) {
        BINDINGS.remove(summon);
    }

    @Nullable
    public static synchronized Binding binding(Entity summon) {
        return BINDINGS.get(summon);
    }
}
