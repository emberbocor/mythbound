package io.github.emberbocor.mythbound.core.client.appearance;

import io.github.emberbocor.mythbound.core.network.ThrustPayload;
import io.github.emberbocor.mythbound.core.client.render.appearance.WingMotion;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import io.github.emberbocor.mythbound.core.config.ClientConfig;
import io.github.emberbocor.mythbound.core.network.AppearancePayload;
import io.github.emberbocor.mythbound.core.network.SetAppearancePayload;
import io.github.emberbocor.mythbound.core.platform.ClientServices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.Connection;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Actual world state only. Never infer the owner's preference from a character snapshot. */
public final class AppearanceState {
    private static final Map<Player, AppearancePayload> PLAYERS = new IdentityHashMap<>();
    // Normal tracking starts after spawn. Bound the fallback for a snapshot received before insertion.
    private static final LinkedHashMap<Integer, AppearancePayload> PENDING = new LinkedHashMap<>();
    private static final int MAX_PENDING = 256;
    private static final Map<Player, Boolean> THRUST = new IdentityHashMap<>();
    private static final Map<Integer, ThrustPayload> EARLY_THRUST = new LinkedHashMap<>();
    private static ClientLevel level;
    private static Connection connection;
    private static Player owner;
    private static final AppearanceSettings SETTINGS = new AppearanceSettings();

    private AppearanceState() {
    }

    public static void tick() {
        Minecraft client = Minecraft.getInstance();
        var listener = client.getConnection();
        Connection active = listener == null ? null : listener.getConnection();
        if (connection != active || level != client.level || owner != client.player) {
            SETTINGS.clear();
            owner = client.player;
        }
        SETTINGS.tick(now());
        if (connection != active || level != client.level) {
            WingMotion.clear();
            THRUST.clear();
            EARLY_THRUST.clear();
            PLAYERS.clear();
            PENDING.clear();
            connection = active;
            level = client.level;
        }
    }

    public static void receive(Connection source, AppearancePayload snapshot) {
        tick();
        if (source != connection || level == null || !level.dimension().identifier().equals(snapshot.dimension())) {
            return;
        }
        Entity entity = level.getEntity(snapshot.entityId());
        EARLY_THRUST.remove(snapshot.entityId());
        PENDING.remove(snapshot.entityId());
        if (entity == null) {
            if (PENDING.size() >= MAX_PENDING) {
                EARLY_THRUST.remove(PENDING.pollFirstEntry().getKey());
            }
            PENDING.put(snapshot.entityId(), snapshot);
        } else if (entity instanceof Player player && player.getUUID().equals(snapshot.player())) {
            if (!snapshot.enabled() || snapshot.form().isEmpty()) {
                THRUST.remove(player);
            }
            WingMotion.remove(player);
            PLAYERS.put(player, snapshot);
            if (player == owner && !player.isRemoved() && player.level() == level) {
                SETTINGS.confirm(snapshot.enabled());
            }
        }
    }

    public static void receive(Connection source, ThrustPayload signal) {
        tick();
        if (source != connection || level == null || !level.dimension().identifier().equals(signal.dimension())) {
            return;
        }
        var pending = PENDING.get(signal.entityId());
        if (pending != null && pending.player().equals(signal.player())) {
            EARLY_THRUST.put(signal.entityId(), signal);
        } else if (level.getEntity(signal.entityId()) instanceof Player player && player.getUUID().equals(signal.player())
                && PLAYERS.containsKey(player)) {
            THRUST.put(player, signal.active());
        }
    }

    public static boolean thrusting(Player player) {
        return Boolean.TRUE.equals(THRUST.get(player));
    }

    public static void removed(Entity entity) {
        if (entity.level() == level && entity instanceof Player player) {
            WingMotion.remove(player);
            THRUST.remove(player);
            EARLY_THRUST.remove(player.getId());
            PLAYERS.remove(player);
            if (player == owner) SETTINGS.clear();
            PENDING.remove(player.getId());
        }
    }

    private static Optional<AppearancePayload> snapshot(Player player) {
        tick();
        if (level == null || player == null || player.isRemoved() || player.level() != level
                || level.getEntity(player.getId()) != player) {
            return Optional.empty();
        }
        var pending = PENDING.remove(player.getId());
        var signal = EARLY_THRUST.remove(player.getId());
        if (pending != null && player.getUUID().equals(pending.player())) {
            if (signal != null && player.getUUID().equals(signal.player())) {
                THRUST.put(player, signal.active());
            }
            PLAYERS.put(player, pending);
        }
        return Optional.ofNullable(PLAYERS.get(player));
    }

    /** Read only an installed owner snapshot. A GUI extraction must never consume the spawn queue. */
    public static Optional<AppearancePayload> preview() {
        var client = Minecraft.getInstance();
        var listener = client.getConnection();
        Player player = client.player;
        if (player == null || listener == null || listener.getConnection() != connection || level == null
                || level != client.level || player != owner || player.level() != level || player.isRemoved()
                || level.getEntity(player.getId()) != player) {
            return Optional.empty();
        }
        return Optional.ofNullable(PLAYERS.get(player)).filter(payload -> payload.entityId() == player.getId()
                && payload.player().equals(player.getUUID()) && payload.dimension().equals(level.dimension().identifier()));
    }

    public static Optional<Boolean> showAppearance() {
        return snapshot(Minecraft.getInstance().player).map(AppearancePayload::enabled);
    }

    public static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    public static AppearanceSettings settings() {
        tick();
        return SETTINGS;
    }

    public static boolean supported() {
        return Minecraft.getInstance().getConnection() != null && ClientServices.PLATFORM.supportsAppearance();
    }

    public static boolean request(boolean enabled) {
        return request(enabled, false);
    }

    public static boolean request(boolean enabled, boolean afterReset) {
        Optional<Boolean> confirmed = showAppearance();
        return supported() && SETTINGS.request(enabled, afterReset, confirmed, now(),
                () -> ClientServices.PLATFORM.sendToServer(new SetAppearancePayload(enabled)));
    }

    /** Cape preference alone does not imply that wings are rendered. */
    public record Visible(OriginAppearances.Selection selection, boolean emissiveDetails, boolean hideCapeWithWings) {
    }

    public static Optional<Visible> visible(Player target) {
        boolean self = target == Minecraft.getInstance().player;
        var settings = ClientConfig.appearance();
        if (target.isInvisible() || target.isSpectator() || (!self && !settings.showAppearanceOthers())) {
            return Optional.empty();
        }
        return snapshot(target).filter(AppearancePayload::enabled).flatMap(AppearancePayload::form)
                .flatMap(form -> OriginAppearances.INSTANCE.select(form.origin(), form.evolution()))
                .map(selection -> new Visible(selection,
                        self ? settings.emissiveDetailsYou() : settings.emissiveDetailsOthers(),
                        self ? settings.hideCapeWithWingsYou() : settings.hideCapeWithWingsOthers()));
    }
}
