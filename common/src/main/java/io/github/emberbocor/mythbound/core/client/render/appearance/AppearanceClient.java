package io.github.emberbocor.mythbound.core.client.render.appearance;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;

import io.github.emberbocor.mythbound.core.network.AppearancePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;

/** P6a test: appearances by entity id, as sent by the server; read by {@link AppearanceLayer} through the render state id. */
public final class AppearanceClient {
    /** Render state id used by the creation wizard preview (shows the chosen origin, not the stored one). */
    public static final int PREVIEW_ID = Integer.MIN_VALUE + 7;
    private static final Map<Integer, Look> LOOKS = new ConcurrentHashMap<>();

    /** Test stand-in for the client config "Show other players' appearance". */
    public static boolean showOthers = !"false".equals(System.getProperty("mythbound.appearance.others"));
    /** Test option for the cape conflict: both, hide_cape, shift_wings. */
    public static CapeMode capeMode = CapeMode.valueOf(System.getProperty("mythbound.appearance.cape", "both").toUpperCase(java.util.Locale.ROOT));
    /** Performance test: draw nothing. */
    public static boolean disabled = Boolean.getBoolean("mythbound.appearance.off");
    /** Test switch: emissive pass of the wings. */
    public static final boolean GLOW = !Boolean.getBoolean("mythbound.appearance.noglow");

    private AppearanceClient() {
    }

    public static void handle(AppearancePayload payload) {
        if (payload.origin().isEmpty()) {
            LOOKS.remove(payload.entityId());
        } else {
            LOOKS.put(payload.entityId(), new Look(payload.origin().get(), payload.evolution()));
        }
    }

    public static void preview(@Nullable Look look) {
        if (look == null) {
            LOOKS.remove(PREVIEW_ID);
        } else {
            LOOKS.put(PREVIEW_ID, look);
        }
    }

    public static @Nullable Look look(AvatarRenderState state) {
        if (disabled) {
            return null;
        }
        Look look = LOOKS.get(state.id);
        if (look == null || showOthers || state.id == PREVIEW_ID) {
            return look;
        }
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null && minecraft.player.getId() == state.id ? look : null;
    }

    public static void clear() {
        LOOKS.clear();
    }

    /** Hook for the loader cape events: false hides the vanilla cape. */
    public static boolean allowCape(AvatarRenderState state) {
        return capeMode != CapeMode.HIDE_CAPE || look(state) == null;
    }

    public record Look(Identifier origin, String evolution) {
    }

    public enum CapeMode {
        BOTH, HIDE_CAPE, SHIFT_WINGS
    }
}
