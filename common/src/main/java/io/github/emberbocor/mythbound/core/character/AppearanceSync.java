package io.github.emberbocor.mythbound.core.character;

import io.github.emberbocor.mythbound.core.network.ThrustPayload;
import io.github.emberbocor.mythbound.Mythbound;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.data.Definitions;
import io.github.emberbocor.mythbound.core.network.AppearancePayload;
import io.github.emberbocor.mythbound.core.network.SetAppearancePayload;
import io.github.emberbocor.mythbound.core.platform.Services;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Logical server thread only. Pairing can precede login or the transfer of player attachments. */
public final class AppearanceSync {
    private static final Map<ServerPlayer, AppearanceSync> SESSIONS = new IdentityHashMap<>();

    // Each pairing starts without a delivery. A respawn can reuse both the entity ID and UUID.
    private final Map<ServerPlayer, AppearancePayload> recipients = new IdentityHashMap<>();
    private final Map<ServerPlayer, Boolean> thrustSent = new IdentityHashMap<>();
    private boolean thrust;
    private boolean winged;
    private ServerLevel level;
    private AppearancePayload current;
    private boolean deferred;

    private AppearanceSync() {
    }

    private static AppearanceSync session(ServerPlayer player) {
        return SESSIONS.computeIfAbsent(player, ignored -> new AppearanceSync());
    }

    public static void ready(ServerPlayer player) {
        // Retire the previous entity only, leaving the new entity's early pairings intact.
        for (ServerPlayer previous : java.util.List.copyOf(SESSIONS.keySet())) {
            if (previous != player && previous.getUUID().equals(player.getUUID())) {
                leave(previous);
            }
        }
        AppearanceSync state = session(player);
        state.level = player.level();
        state.recipients.put(player, null);
        state.current = null;
        state.thrustSent.clear();
        sync(player);
        channelsReady(player);
    }

    /** Also handles a peer advertising the optional channel after the initial pairing. */
    public static void channelsReady(ServerPlayer viewer) {
        SESSIONS.forEach((target, state) -> {
            if (state.recipients.containsKey(viewer)) {
                state.deliver(target, viewer);
            }
        });
    }

    public static void start(Entity entity, Player observer) {
        if (entity instanceof ServerPlayer target && observer instanceof ServerPlayer viewer && target != viewer) {
            AppearanceSync state = session(target);
            state.recipients.putIfAbsent(viewer, null);
            state.deliver(target, viewer);
        }
    }

    public static void stop(Entity entity, Player observer) {
        if (entity instanceof ServerPlayer target && target != observer) {
            AppearanceSync state = SESSIONS.get(target);
            if (state != null) {
                state.recipients.remove(observer);
                state.thrustSent.remove(observer);
                if (state.level == null && state.recipients.isEmpty()) {
                    SESSIONS.remove(target);
                }
            }
        }
    }

    public static void leave(ServerPlayer player) {
        SESSIONS.remove(player);
        SESSIONS.values().forEach(state -> {
            state.recipients.remove(player);
            state.thrustSent.remove(player);
        });
    }

    public static void clear() {
        SESSIONS.clear();
    }

    public static void handle(ServerPlayer player, SetAppearancePayload request) {
        if (player.connection.player != player || player.isRemoved() || !Services.PLATFORM.supportsAppearance(player)) {
            return;
        }
        AppearanceSync state = SESSIONS.get(player);
        if (state == null || state.level != player.level()) {
            return;
        }
        CharacterData data = CharacterService.get(player);
        if (request.enabled() != data.showAppearance()) {
            data.setShowAppearance(request.enabled());
            sync(player);
        }
    }

    private static Optional<AppearancePayload.Form> form(CharacterData data) {
        var tree = CharacterService.tree(data, PathType.ORIGIN);
        if (!data.created() || tree == null) {
            return Optional.empty();
        }
        var origin = data.path(PathType.ORIGIN);
        return origin.id().map(id -> new AppearancePayload.Form(id, CharacterLogic.formKey(tree, origin)));
    }

    static void sync(ServerPlayer player) {
        AppearanceSync state = SESSIONS.get(player);
        if (state == null || state.level != player.level()) {
            return;
        }
        CharacterData data = CharacterService.get(player);
        boolean enabled = data.showAppearance();
        var snapshot = new AppearancePayload(player.level().dimension().identifier(), player.getId(), player.getUUID(),
                enabled, enabled && Definitions.ready(player.level().getServer()) ? form(data) : Optional.empty());
        if (state.deferred || !snapshot.equals(state.current)) {
            state.deferred = false;
            state.current = snapshot;
            state.winged = snapshot.form().filter(form -> form.origin().equals(Mythbound.id("draconian")))
                    .flatMap(AppearancePayload.Form::evolution)
                    .filter(key -> key.equals("infernal") || key.equals("voidscale")).isPresent();
            state.thrust = state.winged && data.abilities.flight.thrusting(player);
            if (!state.winged) {
                state.thrustSent.clear();
            }
            state.recipients.keySet().forEach(viewer -> state.deliver(player, viewer));
        }
    }

    public static void updateThrust(ServerPlayer player) {
        AppearanceSync state = SESSIONS.get(player);
        if (state == null || !state.winged || state.level != player.level()) {
            return;
        }
        boolean active = CharacterService.get(player).abilities.flight.thrusting(player);
        if (state.thrust != active) {
            state.thrust = active;
            state.recipients.keySet().forEach(viewer -> state.deliverThrust(player, viewer));
        }
    }

    private void deliverThrust(ServerPlayer target, ServerPlayer viewer) {
        if (!winged || viewer == target || viewer.level() != level || target.level() != level
                || viewer.isRemoved() || target.isRemoved() || !current.equals(recipients.get(viewer))
                || Boolean.valueOf(thrust).equals(thrustSent.get(viewer)) || !Services.PLATFORM.supportsThrust(viewer)) {
            return;
        }
        Services.PLATFORM.sendToPlayer(viewer, new ThrustPayload(current.dimension(), current.entityId(), current.player(), thrust));
        thrustSent.put(viewer, thrust);
    }

    private void deliver(ServerPlayer target, ServerPlayer viewer) {
        AppearanceSync peer = SESSIONS.get(viewer);
        if (current == null || peer == null || peer.level != level || target.level() != level || viewer.level() != level
                || target.isRemoved() || viewer.isRemoved()
                || !Services.PLATFORM.supportsAppearance(viewer)) {
            return;
        }
        // Never give a new tracker a form derived from a superseded resource manager.
        AppearancePayload outgoing = current;
        if (current.form().isPresent() && !Definitions.ready(level.getServer())) {
            deferred = true;
            outgoing = new AppearancePayload(current.dimension(), current.entityId(), current.player(),
                    current.enabled(), Optional.empty());
        }
        if (!outgoing.equals(recipients.get(viewer))) {
            Services.PLATFORM.sendToPlayer(viewer, outgoing);
            recipients.put(viewer, outgoing);
            if (outgoing.form().isEmpty()) {
                thrustSent.remove(viewer);
            }
        }
        deliverThrust(target, viewer);
    }
}
