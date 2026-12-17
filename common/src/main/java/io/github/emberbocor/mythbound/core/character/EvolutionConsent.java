package io.github.emberbocor.mythbound.core.character;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.github.emberbocor.mythbound.core.EquipmentRecovery;
import io.github.emberbocor.mythbound.core.NaturalWingsEquipment;
import io.github.emberbocor.mythbound.core.ability.NaturalWingsAbility;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.data.Definitions;
import io.github.emberbocor.mythbound.core.data.SkillNode;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentRequest;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentRequest.Action;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentResult;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentResult.Kind;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentResult.Phase;
import io.github.emberbocor.mythbound.core.platform.Services;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;

/** Ephemeral, server-thread-only authorization for one manual branch and one chest item. */
public final class EvolutionConsent {
    public interface Reload {
        long mythbound$revision();
    }

    private static final long LIFETIME = 30_000_000_000L;
    private static final long HOLD = 3_000_000_000L;
    private static final List<EquipmentSlot> ARMOR = List.of(EquipmentSlot.CHEST, EquipmentSlot.HEAD,
            EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final Map<UUID, EvolutionConsent> offers = new HashMap<>();

    // Ordinary choices only observe changes invisible to the client, such as an identical armor rewrite.
    // No token, deadline, serialized equipment or authority to commit.
    private record NormalWatch(EvolutionConsentRequest query, long revision, long generation) {
    }

    private static final Map<UUID, NormalWatch> normal = new HashMap<>();

    private static final Set<UUID> committing = new HashSet<>();

    private final ServerPlayer owner;
    private final ServerLevel level;
    private final Optional<Identifier> origin;
    private final Optional<Identifier> specialization;
    private final ServerGamePacketListenerImpl connection;
    private final CharacterData character;
    private final SkillTree tree;
    private final EvolutionConsentRequest query;
    private final UUID token = UUID.randomUUID();
    private final long issued = System.nanoTime();
    private final long generation;
    private final long revision;
    private final Kind kind;
    private final Map<EquipmentSlot, Snapshot> equipment = new EnumMap<>(EquipmentSlot.class);
    private long started;
    private boolean holding;
    private boolean ready;

    private record Snapshot(ItemStack original, ItemStack copy, Tag encoded, int selection) {
        private static int selected(ItemStack item) {
            return item.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).getSelectedItemIndex();
        }

        static Snapshot capture(ServerPlayer player, ItemStack item) {
            if (item.isEmpty()) {
                return new Snapshot(item, ItemStack.EMPTY, NbtOps.INSTANCE.empty(), -1);
            }
            var ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            Tag encoded = ItemStack.CODEC.encodeStart(ops, item).getOrThrow().copy();
            ItemStack detached = ItemStack.CODEC.parse(ops, encoded.copy()).getOrThrow();
            if (detached.isEmpty() || !ItemStack.matches(detached, item)
                    || !encoded.equals(ItemStack.CODEC.encodeStart(ops, detached).getOrThrow())) {
                throw new IllegalArgumentException("Unverifiable armor");
            }
            return new Snapshot(item, detached, encoded, selected(item));
        }

        boolean matches(ServerPlayer player, ItemStack current) {
            if (current != original || !ItemStack.matches(current, copy) || selected(current) != selection) {
                return false;
            }
            return current.isEmpty() || encoded.equals(ItemStack.CODEC.encodeStart(
                    player.registryAccess().createSerializationContext(NbtOps.INSTANCE), current).getOrThrow());
        }
    }

    private EvolutionConsent(ServerPlayer player, EvolutionConsentRequest request, Kind kind) {
        owner = player;
        connection = player.connection;
        character = CharacterService.get(player);
        level = player.level();
        origin = character.path(PathType.ORIGIN).id();
        specialization = character.path(PathType.CLASS).id();
        tree = CharacterService.tree(character, request.path());
        query = request;
        this.kind = kind;
        generation = generation(player);
        revision = ArmorRevision.get(player);
        for (EquipmentSlot slot : ARMOR) {
            equipment.put(slot, Snapshot.capture(player, player.getItemBySlot(slot)));
        }
    }

    private static long generation(ServerPlayer player) {
        return ((Reload) player.level().getServer()).mythbound$revision();
    }

    private static boolean live(ServerPlayer player) {
        return player.connection.player == player && !player.hasDisconnected() && player.isAlive()
                && !player.isRemoved() && !player.isChangingDimension() && !player.isSpectator()
                && player.level().getServer().getPlayerList().getPlayer(player.getUUID()) == player;
    }

    private static Kind classify(ServerPlayer player, EvolutionConsentRequest request) {
        CharacterData data = CharacterService.get(player);
        PathType path = request.path();
        SkillTree tree = CharacterService.tree(data, path);
        String key = request.node();
        if (!data.created() || tree == null || CharacterLogic.unlockState(tree, data.path(path), key,
                CharacterService.points(data, path)) != CharacterLogic.UnlockState.AVAILABLE) {
            return Kind.INVALID;
        }
        SkillNode node = tree.node(key);
        if (node.auto() || node.exclusiveGroup().isEmpty() || node.evolution().isEmpty()
                || node.abilities().stream().noneMatch(NaturalWingsAbility.class::isInstance)) {
            return Kind.INVALID;
        }
        if (generation(player) < 0 || !Definitions.ready(player.level().getServer())) {
            return Kind.NOT_READY;
        }
        Kind result = Kind.NORMAL;
        for (EquipmentSlot slot : ARMOR) {
            ItemStack item = player.getItemBySlot(slot);
            if (item != ItemStack.EMPTY && item.isEmpty()) {
                return Kind.BLOCKED;
            }
            if (NaturalWingsEquipment.blocks(true, slot, item)) {
                if (slot != EquipmentSlot.CHEST || !item.is(Items.ELYTRA) || item.getCount() != 1) {
                    return Kind.BLOCKED;
                }
                result = Kind.SACRIFICE;
            }
        }
        return result;
    }

    private boolean current() {
        if (!live(owner) || level != owner.level() || !origin.equals(character.path(PathType.ORIGIN).id())
                || !specialization.equals(character.path(PathType.CLASS).id()) || connection != owner.connection || character != CharacterService.get(owner)
                || tree != CharacterService.tree(character, query.path()) || generation != generation(owner)
                || revision != ArmorRevision.get(owner) || System.nanoTime() - issued >= LIFETIME
                || classify(owner, query) != kind) {
            return false;
        }
        try {
            for (EquipmentSlot slot : ARMOR) {
                if (!equipment.get(slot).matches(owner, owner.getItemBySlot(slot))) {
                    return false;
                }
            }
            return revision == ArmorRevision.get(owner) && generation == generation(owner);
        } catch (RuntimeException invalidItem) {
            return false;
        }
    }

    private boolean accepts(EvolutionConsentRequest request) {
        return request.dialog() == query.dialog() && request.request() == query.request()
                && request.path() == query.path() && request.node().equals(query.node())
                && (token.equals(request.token()) || request.action() == Action.CANCEL
                && request.token().equals(EvolutionConsentRequest.NONE));
    }

    private static void send(ServerPlayer player, EvolutionConsentRequest request, UUID token, Phase phase,
                             Kind kind, ItemStack preview) {
        Services.PLATFORM.sendToPlayer(player, new EvolutionConsentResult(request.dialog(), request.request(),
                request.path(), request.node(), token, phase, kind, preview));
    }

    private void send(Phase phase) {
        send(owner, query, token, phase, kind, ItemStack.EMPTY);
    }

    private static void offer(ServerPlayer player, EvolutionConsentRequest request) {
        if (!request.token().equals(EvolutionConsentRequest.NONE)) {
            // A result timeout asks only for authoritative state. Never retry the previous commit.
            EvolutionConsent previous = offers.get(player.getUUID());
            if (previous != null && previous.owner == player && previous.accepts(request)) {
                leave(player);
            }
            CharacterService.sync(player);
            send(player, request, request.token(), Phase.REJECTED, Kind.INVALID, ItemStack.EMPTY);
            return;
        }
        leave(player);
        Kind kind = classify(player, request);
        if (kind != Kind.SACRIFICE) {
            if (kind == Kind.NORMAL) {
                normal.put(player.getUUID(), new NormalWatch(request, ArmorRevision.get(player), generation(player)));
            }
            send(player, request, EvolutionConsentRequest.NONE, Phase.OFFER, kind, ItemStack.EMPTY);
            return;
        }
        EvolutionConsent offer;
        ItemStack preview;
        try {
            offer = new EvolutionConsent(player, request, kind);
            preview = ItemStack.CODEC.parse(player.registryAccess().createSerializationContext(
                    NbtOps.INSTANCE), offer.equipment.get(EquipmentSlot.CHEST).encoded.copy()).getOrThrow();
            if (!offer.current() || CharacterService.project(player, offer.character,
                    request.path(), request.node()) == null || !offer.fits(preview)) {
                send(player, request, EvolutionConsentRequest.NONE, Phase.OFFER, Kind.BLOCKED, ItemStack.EMPTY);
                return;
            }
        } catch (RuntimeException invalidItem) {
            send(player, request, EvolutionConsentRequest.NONE, Phase.OFFER, Kind.BLOCKED, ItemStack.EMPTY);
            return;
        }
        offers.put(player.getUUID(), offer);
        send(player, request, offer.token, Phase.OFFER, kind, preview);
    }

    private boolean fits(ItemStack preview) {
        RegistryFriendlyByteBuf buffer = Services.PLATFORM.creativeBuffer(owner.registryAccess());
        try {
            EvolutionConsentResult.STREAM_CODEC.encode(buffer, new EvolutionConsentResult(query.dialog(),
                    query.request(), query.path(), query.node(), token, Phase.OFFER, kind, preview));
            return buffer.readableBytes() <= 1_000_000
                    && ItemStack.matches(preview, EvolutionConsentResult.STREAM_CODEC.decode(buffer).preview());
        } finally {
            buffer.release();
        }
    }

    public static void handle(ServerPlayer player, EvolutionConsentRequest request) {
        if (!live(player) || committing.contains(player.getUUID()) || !Services.PLATFORM.supportsConsent(player)) {
            return;
        }
        if (request.action() == Action.REQUEST) {
            offer(player, request);
            return;
        }
        if (request.action() == Action.CANCEL && request.token().equals(EvolutionConsentRequest.NONE)) {
            NormalWatch watch = normal.get(player.getUUID());
            if (watch != null && watch.query.dialog() == request.dialog() && watch.query.request() == request.request()
                    && watch.query.path() == request.path() && watch.query.node().equals(request.node())) {
                normal.remove(player.getUUID());
                return;
            }
        }
        EvolutionConsent offer = offers.get(player.getUUID());
        if (offer == null || offer.owner != player || !offer.accepts(request)) {
            return;
        }
        if (request.action() == Action.CANCEL) {
            leave(player);
        } else if (offer.kind != Kind.SACRIFICE || !offer.current()) {
            invalidate(player);
            if (request.action() == Action.CONFIRM) {
                CharacterService.sync(player);
            }
        } else if (request.action() == Action.START) {
            if (!offer.holding) {
                offer.started = System.nanoTime();
                offer.holding = true;
            }
        } else if (request.action() == Action.CONFIRM && offers.remove(player.getUUID(), offer)) {
            committing.add(player.getUUID());
            try {
                offer.confirm();
            } finally {
                committing.remove(player.getUUID());
            }
        }
    }

    public static void tick(ServerPlayer player) {
        NormalWatch watch = normal.get(player.getUUID());
        if (watch != null) {
            if (watch.revision != ArmorRevision.get(player) || watch.generation != generation(player)
                    || classify(player, watch.query) != Kind.NORMAL) {
                invalidate(player);
            }
            return;
        }
        EvolutionConsent offer = offers.get(player.getUUID());
        if (offer == null) {
            return;
        }
        if (offer.owner != player || !offer.current()) {
            invalidate(player);
        } else if (offer.holding && !offer.ready && System.nanoTime() - offer.started >= HOLD) {
            offer.ready = true;
            offer.send(Phase.READY);
        }
    }

    public static void invalidate(ServerPlayer player) {
        NormalWatch watch = normal.remove(player.getUUID());
        if (watch != null && live(player)) {
            send(player, watch.query, EvolutionConsentRequest.NONE, Phase.REJECTED, Kind.NORMAL, ItemStack.EMPTY);
        }
        EvolutionConsent offer = offers.remove(player.getUUID());
        if (offer != null && offer.owner == player && player.connection == offer.connection && !player.hasDisconnected()) {
            offer.send(Phase.REJECTED);
        }
    }

    public static void leave(ServerPlayer player) {
        normal.remove(player.getUUID());
        offers.remove(player.getUUID());
    }

    public static void stop() {
        normal.clear();
        offers.clear();
        committing.clear();
    }

    private boolean canCommit() {
        return kind == Kind.SACRIFICE && holding && ready && System.nanoTime() - started >= HOLD && current()
                && owner.containerMenu == owner.inventoryMenu && !character.creative.busy()
                && !EquipmentRecovery.pending(owner) && Services.PLATFORM.supportsConsent(owner)
                && System.nanoTime() - issued < LIFETIME;
    }

    /** Only the fields touched by unlock, automatic nodes and resource selection belong to this commit. */
    private void applyProgress(CharacterData before, CharacterData projected, boolean undo) {
        for (PathType path : PathType.values()) {
            PathProgress live = character.path(path);
            PathProgress old = before.path(path);
            PathProgress next = projected.path(path);
            if (!live.id().equals(old.id())) {
                continue;
            }
            // Unlock and checkAuto only add keys. Never replace progress owned by other code.
            for (String key : next.nodes()) {
                if (!old.nodes().contains(key)) {
                    if (undo) {
                        live.nodes().remove(key);
                    } else {
                        live.nodes().add(key);
                    }
                }
            }
            for (int i = 0; i < PathProgress.MAX_SLOTS; i++) {
                if (!old.slot(i).equals(next.slot(i)) && (!undo || live.slot(i).equals(next.slot(i)))) {
                    live.setSlot(i, undo ? old.slot(i) : next.slot(i));
                }
            }
            if (!undo || live.resourceId().equals(next.resourceId()) && live.resource() == next.resource()) {
                PathProgress source = undo ? old : next;
                live.setResourceId(source.resourceId());
                live.setResource(source.resource());
            }
        }
    }

    private boolean commit() {
        if (!canCommit()) {
            return false;
        }
        CharacterData before = character.snapshot();
        CharacterData projected = CharacterService.project(owner, before, query.path(), query.node());
        if (projected == null || !canCommit()) {
            return false;
        }
        EquipmentSlot chest = EquipmentSlot.CHEST;
        int index = chest.getIndex(36);
        ItemStack original = equipment.get(chest).original;
        if (owner.getInventory().getItem(index) != original || !original.is(Items.ELYTRA) || original.getCount() != 1) {
            return false;
        }

        // Inventory.setItem delegates to PlayerEquipment.set without publishing onEquipItem.
        // No callbacks or network sends between the two writes. M27 must see exactly our write.
        boolean complete = false;
        try {
            applyProgress(before, projected, false);
            owner.getInventory().setItem(index, ItemStack.EMPTY);
            complete = ArmorRevision.get(owner) == revision + 1 && owner.getItemBySlot(chest) == ItemStack.EMPTY
                    && generation(owner) == generation;
            return complete;
        } finally {
            if (!complete) {
                applyProgress(before, projected, true);
                if (ArmorRevision.get(owner) == revision + 1 && owner.getItemBySlot(chest) == ItemStack.EMPTY) {
                    owner.getInventory().setItem(index, original);
                }
            }
        }
    }

    private void confirm() {
        boolean committed;
        try {
            committed = commit();
        } catch (RuntimeException invalid) {
            committed = false;
        }
        if (!committed) {
            CharacterService.sync(owner);
            send(Phase.REJECTED);
            return;
        }

        // The token was consumed before commit. A failure in a publication callback cannot retry it.
        EquipmentSlot chest = EquipmentSlot.CHEST;
        owner.getInventory().setChanged();
        owner.onEquipItem(chest, equipment.get(chest).original, ItemStack.EMPTY);
        CharacterService.publishEvolution(owner, character);
        int slot = 8 - chest.getIndex();
        ItemStack actual = owner.getItemBySlot(chest).copy();
        owner.inventoryMenu.setRemoteSlot(slot, actual);
        connection.send(new ClientboundContainerSetSlotPacket(owner.inventoryMenu.containerId,
                owner.inventoryMenu.incrementStateId(), slot, actual));
        owner.inventoryMenu.broadcastChanges();
        send(Phase.COMPLETED);
        CharacterService.celebrate(owner, character, query.path(), List.of(query.node()));
    }
}
