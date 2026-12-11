package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.MapCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * The effect of an active skill. Cooldown, cost, particles and sound are handled by the framework. Register new types
 * with {@link AbilityTypes#registerActive}.
 */
public interface ActiveSkill {
    MapCodec<? extends ActiveSkill> codec();

    /** Runs the skill on the server; {@code false} means nothing happened (no cooldown, no cost). */
    boolean activate(Context context);

    /** {@code node} is the key of the skill tree node the skill belongs to. */
    record Context(ServerPlayer player, ServerLevel level, PathType path, String node) {
        public AbilityContext ability() {
            return AbilityContext.of(player, path);
        }
    }
}
