package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PathType;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** Actions that run some ticks later, while their owner is online in the same dimension and their target still lives. */
public final class Delays {
    private static final List<Delay> DELAYS = new ArrayList<>();

    private Delays() {
    }

    public static synchronized void schedule(AbilityContext context, int ticks, List<AbilityAction> actions) {
        DELAYS.add(new Delay(context.player().getUUID(), context.level(), context.path(), context.target(), actions,
                context.level().getGameTime() + ticks));
    }

    public static void tick(MinecraftServer server) {
        List<Delay> due = new ArrayList<>();
        synchronized (Delays.class) {
            Iterator<Delay> iterator = DELAYS.iterator();
            while (iterator.hasNext()) {
                Delay delay = iterator.next();
                if (delay.level().getGameTime() >= delay.at()) {
                    iterator.remove();
                    due.add(delay);
                }
            }
        }
        for (Delay delay : due) {
            ServerPlayer owner = server.getPlayerList().getPlayer(delay.owner());
            if (owner != null && owner.level() == delay.level() && (delay.target() == null || delay.target().isAlive())) {
                AbilityActions.runAll(delay.actions(), AbilityContext.of(owner, delay.path()).withTarget(delay.target()));
            }
        }
    }

    private record Delay(UUID owner, ServerLevel level, PathType path, @Nullable Entity target, List<AbilityAction> actions, long at) {
    }
}
