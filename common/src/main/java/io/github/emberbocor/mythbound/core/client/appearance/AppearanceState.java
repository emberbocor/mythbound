package io.github.emberbocor.mythbound.core.client.appearance;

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
    private static ClientLevel level;
    private static Connection connection;

    private AppearanceState() {
    }

    public static void tick() {
        Minecraft client = Minecraft.getInstance();
        var listener = client.getConnection();
        Connection active = listener == null ? null : listener.getConnection();
        if (connection != active || level != client.level) {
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
        PENDING.remove(snapshot.entityId());
        if (entity == null) {
            if (PENDING.size() >= MAX_PENDING) {
                PENDING.pollFirstEntry();
            }
            PENDING.put(snapshot.entityId(), snapshot);
        } else if (entity instanceof Player player && player.getUUID().equals(snapshot.player())) {
            PLAYERS.put(player, snapshot);
        }
    }

    public static void removed(Entity entity) {
        if (entity.level() == level && entity instanceof Player player) {
            PLAYERS.remove(player);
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
        if (pending != null && player.getUUID().equals(pending.player())) {
            PLAYERS.put(player, pending);
        }
        return Optional.ofNullable(PLAYERS.get(player));
    }

    public static Optional<Boolean> showAppearance() {
        return snapshot(Minecraft.getInstance().player).map(AppearancePayload::enabled);
    }

    /** The returned state changes only on the server's reply. */
    public static boolean request(boolean enabled) {
        if (showAppearance().isEmpty() || !ClientServices.PLATFORM.supportsAppearance()) {
            return false;
        }
        ClientServices.PLATFORM.sendToServer(new SetAppearancePayload(enabled));
        return true;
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
