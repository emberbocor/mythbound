package io.github.emberbocor.mythbound.core.character;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Server-side write generations are independent of character creation and persistence. */
public final class ArmorRevision {
    private static final Map<ServerPlayer, Long> revisions = new WeakHashMap<>();

    private ArmorRevision() {
    }

    public interface Owner {
        Player mythbound$owner();
    }

    public static void written(Player player) {
        if (player instanceof ServerPlayer server) {
            revisions.merge(server, 1L, Long::sum);
        }
    }

    static long get(ServerPlayer player) {
        return revisions.getOrDefault(player, 0L);
    }
}
