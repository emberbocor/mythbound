package io.github.emberbocor.mythbound.core.client;

import io.github.emberbocor.mythbound.Mythbound;
import net.minecraft.client.Minecraft;

/**
 * Night sight abilities on the client. The lightmap hook is optional: when a renderer mod replaces the vanilla
 * lightmap the hook never runs, night sight stays off and one log line says so.
 */
public final class NightSight {
    private static final int GRACE_TICKS = 200;
    private static volatile long lastApplied = -1;
    private static int ticksWithout;
    private static boolean reported;

    private NightSight() {
    }

    public static float strength() {
        return ClientState.nightSight();
    }

    /** Called by the lightmap hook every time it runs. */
    public static void applied() {
        lastApplied = System.nanoTime();
        ticksWithout = 0;
    }

    /** Called every client tick in a world. */
    static void tick(Minecraft minecraft) {
        if (reported || minecraft.player == null || minecraft.isPaused() || strength() <= 0) {
            return;
        }
        if (++ticksWithout > GRACE_TICKS) {
            reported = true;
            Mythbound.LOGGER.info("Night Sight is inactive: the lightmap hook {} (a renderer mod may replace the vanilla lightmap)",
                    lastApplied < 0 ? "was not applied" : "stopped running");
        }
    }
}
