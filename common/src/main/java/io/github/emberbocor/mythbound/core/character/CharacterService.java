package io.github.emberbocor.mythbound.core.character;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.EquipmentRecovery;
import io.github.emberbocor.mythbound.core.ability.NaturalWingsAbility;
import io.github.emberbocor.mythbound.core.ability.GlideSkill;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityState;
import io.github.emberbocor.mythbound.core.ability.runtime.Fx;
import io.github.emberbocor.mythbound.core.ability.runtime.Projectiles;
import io.github.emberbocor.mythbound.core.ability.runtime.SpectralWeapons;
import io.github.emberbocor.mythbound.core.ability.runtime.Summons;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityTriggers;
import io.github.emberbocor.mythbound.core.api.Activity;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.api.PassiveContext;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.api.ResourceEvent;
import io.github.emberbocor.mythbound.core.api.ResourceTrigger;
import io.github.emberbocor.mythbound.core.api.XpSource;
import io.github.emberbocor.mythbound.core.config.ServerConfig;
import io.github.emberbocor.mythbound.core.data.DefinitionSet;
import io.github.emberbocor.mythbound.core.data.Definitions;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.ResourceCost;
import io.github.emberbocor.mythbound.core.data.ResourceDefinition;
import io.github.emberbocor.mythbound.core.data.SkillDefinition;
import io.github.emberbocor.mythbound.core.data.SkillNode;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import io.github.emberbocor.mythbound.core.network.CharacterPayload;
import io.github.emberbocor.mythbound.core.network.DefinitionsPayload;
import io.github.emberbocor.mythbound.core.network.OpenScreenPayload;
import io.github.emberbocor.mythbound.core.network.ResourcesPayload;
import io.github.emberbocor.mythbound.core.network.ScreenKind;
import io.github.emberbocor.mythbound.core.platform.Services;
import io.github.emberbocor.mythbound.core.xp.ActivityTracker;
import io.github.emberbocor.mythbound.Mythbound;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.InteractionHand;

/** All server-side character rules. Every change ends with a sync to the owner. */
public final class CharacterService {
    private static final int EFFECT_DURATION = 400;
    private static final int EFFECT_REFRESH = 100;
    private static final int RESOURCE_SYNC_INTERVAL = 5;

    private CharacterService() {
    }

    public static CharacterData get(ServerPlayer player) {
        return Services.PLATFORM.character(player);
    }

    static DefinitionSet defs() {
        return Definitions.server();
    }

    private static ServerConfig.Values config() {
        return ServerConfig.get();
    }

    @Nullable
    public static PathDefinition definition(CharacterData data, PathType path) {
        return defs().path(path, data.path(path).id());
    }

    @Nullable
    public static SkillTree tree(CharacterData data, PathType path) {
        return defs().tree(definition(data, path));
    }

    // Sync

    public static void syncDefinitions(ServerPlayer player) {
        Services.PLATFORM.sendToPlayer(player, new DefinitionsPayload(defs(), config().settings()));
    }

    public static void sync(ServerPlayer player) {
        CharacterData data = get(player);
        Services.PLATFORM.sendToPlayer(player, new CharacterPayload(data.snapshot(), status(data, PathType.ORIGIN), status(data, PathType.CLASS)));
        data.resourcesDirty = false;
        data.flightResourceChanged = false;
        data.lastResourceSync = player.level().getGameTime();
        AppearanceSync.sync(player);
    }

    private static void syncResources(ServerPlayer player, CharacterData data) {
        Services.PLATFORM.sendToPlayer(player, new ResourcesPayload(data.path(PathType.ORIGIN).resource(),
                data.path(PathType.CLASS).resource(), new HashMap<>(data.cooldowns())));
        data.resourcesDirty = false;
        data.flightResourceChanged = false;
        data.lastResourceSync = player.level().getGameTime();
    }

    private static CharacterPayload.PathStatus status(CharacterData data, PathType path) {
        PathProgress progress = data.path(path);
        long needed = progress.level() >= config().maxLevel(path) ? 0 : config().xpToNext(path, progress.level());
        return new CharacterPayload.PathStatus(needed, points(data, path));
    }

    public static int points(CharacterData data, PathType path) {
        PathProgress progress = data.path(path);
        int earned = config().startingPoints(path) + config().pointsPerLevel(path) * (progress.level() - 1) + progress.bonusPoints();
        for (PassiveAbility passive : passives(data)) {
            earned += passive.bonusSkillPoints(path, progress.level());
        }
        return earned - CharacterLogic.spentPoints(tree(data, path), progress);
    }

    private static List<PassiveAbility> passives(CharacterData data) {
        List<PassiveAbility> passives = new ArrayList<>();
        if (data.created()) {
            for (PathType path : PathType.values()) {
                passives.addAll(CharacterLogic.passives(definition(data, path), tree(data, path), data.path(path)));
            }
        }
        return passives;
    }

    // Lifecycle

    public static void onJoin(ServerPlayer player) {
        CharacterData data = get(player);
        data.abilities.flight.syncOnRefresh();
        syncDefinitions(player);
        refresh(player, data);
        if (!data.created()) {
            Services.PLATFORM.sendToPlayer(player, new OpenScreenPayload(ScreenKind.CREATE));
            return;
        }
        for (PathType path : PathType.values()) {
            data.path(path).id().filter(id -> definition(data, path) == null).ifPresent(id -> player.sendSystemMessage(
                    Component.translatable("mythbound.message.missing_" + path.getSerializedName(), id.toString())));
        }
    }

    /** After respawn or a dimension change: the entity may be new, so passives are applied again. */
    public static void onRespawn(ServerPlayer player) {
        EvolutionConsent.invalidate(player);
        get(player).abilities.flight.endSession(player);
        AbilityRuntime.clearRuntime(player);
        refresh(player, get(player));
    }

    /** Dimension change: summons stay behind (they are removed), passives are applied again. */
    public static void onChangedDimension(ServerPlayer player) {
        Summons.removeAll(player);
        SpectralWeapons.removeAll(player);
        onRespawn(player);
    }

    public static void onLeave(ServerPlayer player) {
        get(player).abilities.flight.endSession(player);
        Summons.removeAll(player);
        SpectralWeapons.removeAll(player);
        EvolutionEffects.remove(player);
    }

    public static void onDefinitionsReloaded(ServerPlayer player) {
        EvolutionConsent.invalidate(player);
        get(player).abilities.flight.syncOnRefresh();
        syncDefinitions(player);
        refresh(player, get(player));
    }

    private static void refresh(ServerPlayer player, CharacterData data) {
        EvolutionConsent.invalidate(player);
        if (data.created()) {
            for (PathType path : PathType.values()) {
                checkAuto(player, data, path);
                updateResource(data, path);
            }
        }
        applyPassives(player, data);
        sync(player);
    }

    public static boolean allowDamage(ServerPlayer player) {
        return !config().invulnerableUntilCreated || get(player).created();
    }

    public static void onDeath(ServerPlayer player) {
        EvolutionConsent.invalidate(player);
        CharacterData data = get(player);
        data.abilities.flight.endSession(player);
        if (!data.created() || !config().deathPenalty) {
            return;
        }
        for (PathType path : PathType.values()) {
            PathProgress progress = data.path(path);
            progress.setXp(progress.xp() - (long) Math.floor(progress.xp() * config().penaltyPercent(path) / 100.0));
        }
    }

    // Creating and changing

    /** Every request is answered with a sync, so the waiting wizard closes or can be used again. */
    public static void create(ServerPlayer player, Identifier origin, Identifier clazz) {
        EvolutionConsent.invalidate(player);
        CharacterData data = get(player);
        if (data.created() || !defs().origins().containsKey(origin) || !defs().classes().containsKey(clazz)) {
            sync(player);
            return;
        }
        data.path(PathType.ORIGIN).reset(Optional.of(origin));
        data.path(PathType.CLASS).reset(Optional.of(clazz));
        data.cooldowns().clear();
        data.setCreated(true);
        refresh(player, data);
        if (config().starterKits) {
            giveKit(player, definition(data, PathType.ORIGIN));
            giveKit(player, definition(data, PathType.CLASS));
        }
    }

    /** Starts the path over on {@code id} at level 1; old progress (and evolution) is lost. */
    public static void changePath(ServerPlayer player, PathType path, Identifier id, boolean starterKit) {
        EvolutionConsent.invalidate(player);
        CharacterData data = get(player);
        data.abilities.flight.resetPath(path);
        data.path(path).reset(Optional.of(id));
        data.cooldowns().keySet().removeIf(key -> key.startsWith(path.getSerializedName() + ":"));
        refresh(player, data);
        if (starterKit) {
            giveKit(player, definition(data, path));
        }
    }

    /** Admin reset: the whole character (back to the creation screen). */
    public static void resetCharacter(ServerPlayer player) {
        EvolutionConsent.invalidate(player);
        CharacterData data = get(player);
        data.setCreated(false);
        for (PathType path : PathType.values()) {
            data.abilities.flight.resetPath(path);
            data.path(path).reset(Optional.empty());
        }
        data.cooldowns().clear();
        refresh(player, data);
        Services.PLATFORM.sendToPlayer(player, new OpenScreenPayload(ScreenKind.CREATE));
    }

    /**
     * Respec: every node is removed (evolution and specialization choices too), all points come back, slots are
     * emptied; staged {@code auto} nodes come back by themselves.
     */
    public static void respec(ServerPlayer player, PathType path) {
        EvolutionConsent.invalidate(player);
        CharacterData data = get(player);
        PathProgress progress = data.path(path);
        progress.nodes().clear();
        progress.clearSlots();
        refresh(player, data);
    }

    private static void giveKit(ServerPlayer player, @Nullable PathDefinition definition) {
        if (definition == null) {
            return;
        }
        for (ItemStackTemplate template : definition.starterKit()) {
            ItemStack stack = template.create();
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false, false);
            }
        }
    }

    // Levels and XP

    public static void addXp(ServerPlayer player, PathType path, long amount, boolean multiplied) {
        CharacterData data = get(player);
        if (!data.created() || definition(data, path) == null || amount <= 0) {
            return;
        }
        double gained = amount;
        if (multiplied) {
            gained *= config().xpMultiplier(path);
            for (PassiveAbility passive : passives(data)) {
                gained *= passive.xpMultiplier(path);
            }
        }
        long xp = Math.round(gained);
        if (xp <= 0) {
            return;
        }
        PathProgress progress = data.path(path);
        int max = config().maxLevel(path);
        int before = progress.level();
        long total = progress.xp() + xp;
        while (progress.level() < max && total >= config().xpToNext(path, progress.level())) {
            total -= config().xpToNext(path, progress.level());
            progress.setLevel(progress.level() + 1);
        }
        progress.setXp(progress.level() >= max ? 0 : total);
        if (progress.level() != before) {
            player.sendSystemMessage(Component.translatable("mythbound.message.level_up." + path.getSerializedName(),
                    CharacterLogic.displayName(definition(data, path), tree(data, path), progress), progress.level()));
            List<String> evolved = checkAuto(player, data, path);
            updateResource(data, path);
            applyPassives(player, data);
            sync(player);
            celebrate(player, data, path, evolved);
            return;
        }
        sync(player);
    }

    public static void setLevel(ServerPlayer player, PathType path, int level) {
        CharacterData data = get(player);
        PathProgress progress = data.path(path);
        progress.setLevel(Math.min(level, config().maxLevel(path)));
        progress.setXp(0);
        refresh(player, data);
    }

    // Skill tree

    public static void unlockNode(ServerPlayer player, PathType path, String key) {
        CharacterData data = get(player);
        SkillTree tree = tree(data, path);
        PathProgress progress = data.path(path);
        if (!data.created() || CharacterLogic.unlockState(tree, progress, key, points(data, path)) != CharacterLogic.UnlockState.AVAILABLE) {
            sync(player);
            return;
        }
        NodeResult failure = grantFailure(player, tree.node(key));
        if (failure != null) {
            player.sendSystemMessage(Component.translatable(failure == NodeResult.NOT_READY
                    ? "mythbound.message.wings_not_ready" : "mythbound.message.wings_remove"), true);
            sync(player);
            return;
        }
        unlock(player, data, path, key);
        refresh(player, data);
        celebrate(player, data, path, List.of(key));
    }

    @Nullable
    private static NodeResult grantFailure(ServerPlayer player, SkillNode node) {
        if (node.abilities().stream().noneMatch(NaturalWingsAbility.class::isInstance)) {
            return null;
        }
        // A failed reload can leave new item tags paired with the previous definitions.
        if (!Definitions.ready(player.level().getServer())) {
            return NodeResult.NOT_READY;
        }
        return EquipmentRecovery.hasConflict(player) ? NodeResult.EQUIPMENT : null;
    }

    public enum NodeResult { ADDED, MISSING, UNCHANGED, EQUIPMENT, NOT_READY }

    /** Admin unlocks bypass progression requirements, but still need a real node and compatible equipment. */
    public static NodeResult forceNode(ServerPlayer player, PathType path, String key, boolean silent) {
        CharacterData data = get(player);
        SkillTree tree = tree(data, path);
        SkillNode node = tree == null ? null : tree.node(key);
        if (node == null) {
            return NodeResult.MISSING;
        }
        if (data.path(path).nodes().contains(key)) {
            return NodeResult.UNCHANGED;
        }
        NodeResult failure = grantFailure(player, node);
        if (failure != null) {
            return failure;
        }
        unlock(player, data, path, key);
        refresh(player, data);
        if (!silent) {
            celebrate(player, data, path, List.of(key));
        }
        return NodeResult.ADDED;
    }

    public static void lockNode(ServerPlayer player, PathType path, String key) {
        CharacterData data = get(player);
        PathProgress progress = data.path(path);
        progress.nodes().remove(key);
        for (int i = 0; i < PathProgress.MAX_SLOTS; i++) {
            if (progress.slot(i).equals(key)) {
                progress.setSlot(i, "");
            }
        }
        refresh(player, data);
    }

    /** Calculate both paths without touching live progress, temporary effects, equipment or the network. */
    static CharacterData project(ServerPlayer player, CharacterData original, PathType path, String key) {
        CharacterData projected = original.snapshot();
        if (!unlock(player, projected, path, key)) {
            return null;
        }
        for (PathType current : PathType.values()) {
            checkAuto(player, projected, current);
            updateResource(projected, current);
        }
        return CharacterLogic.activeNodes(tree(projected, path), projected.path(path)).contains(key) ? projected : null;
    }

    static void publishEvolution(ServerPlayer player, CharacterData data) {
        data.resourcesDirty = true;
        applyPassives(player, data);
        sync(player);
    }

    static void celebrate(ServerPlayer player, CharacterData data, PathType path, List<String> keys) {
        SkillTree tree = tree(data, path);
        PathDefinition definition = definition(data, path);
        if (tree != null && definition != null) {
            for (String key : keys) {
                EvolutionEffects.celebrate(player, path, key, tree, definition);
            }
        }
    }

    /** Adds a node; true when it was not unlocked before. */
    private static boolean unlock(ServerPlayer player, CharacterData data, PathType path, String key) {
        PathProgress progress = data.path(path);
        SkillTree tree = tree(data, path);
        SkillNode node = tree == null ? null : tree.node(key);
        if (node == null) {
            return false;
        }
        if (data == get(player)) {
            EvolutionConsent.invalidate(player);
        }
        boolean added = progress.nodes().add(key);
        if (node.skill().isPresent()) {
            boolean slotted = false;
            for (int i = 0; i < PathProgress.MAX_SLOTS; i++) {
                slotted |= progress.slot(i).equals(key);
            }
            for (int i = 0; i < config().slots(path) && !slotted; i++) {
                if (progress.slot(i).isEmpty()) {
                    progress.setSlot(i, key);
                    slotted = true;
                }
            }
        }
        return added;
    }

    /** Unlocks {@code auto} nodes (staged evolution) whose requirements are met; returns the unlocked keys. */
    private static List<String> checkAuto(ServerPlayer player, CharacterData data, PathType path) {
        SkillTree tree = tree(data, path);
        List<String> unlocked = new ArrayList<>();
        if (tree == null) {
            return unlocked;
        }
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Map.Entry<String, SkillNode> entry : tree.nodes().entrySet()) {
                if (entry.getValue().auto() && CharacterLogic.unlockState(tree, data.path(path), entry.getKey(), points(data, path))
                        == CharacterLogic.UnlockState.AVAILABLE) {
                    unlock(player, data, path, entry.getKey());
                    unlocked.add(entry.getKey());
                    changed = true;
                }
            }
        }
        return unlocked;
    }

    public static void setSlot(ServerPlayer player, PathType path, int slot, String key) {
        CharacterData data = get(player);
        PathProgress progress = data.path(path);
        if (slot < 0 || slot >= config().slots(path)) {
            return;
        }
        if (!key.isEmpty()) {
            if (!CharacterLogic.isActiveSkill(tree(data, path), progress, key)) {
                return;
            }
            for (int i = 0; i < PathProgress.MAX_SLOTS; i++) {
                if (progress.slot(i).equals(key)) {
                    progress.setSlot(i, "");
                }
            }
        }
        progress.setSlot(slot, key);
        sync(player);
    }

    // Active skills

    public static void useSkill(ServerPlayer player, PathType path, int slot) {
        CharacterData data = get(player);
        if (!data.created() || slot < 0 || slot >= config().slots(path) || player.isSpectator() || !player.isAlive()) {
            return;
        }
        PathProgress progress = data.path(path);
        String key = progress.slot(slot);
        SkillTree tree = tree(data, path);
        if (!CharacterLogic.isActiveSkill(tree, progress, key)) {
            return;
        }
        SkillDefinition skill = tree.node(key).skill().orElseThrow();
        String cooldownKey = CharacterData.cooldownKey(path, key);
        if (data.cooldowns().getOrDefault(cooldownKey, 0) > 0) {
            return;
        }
        PathProgress payer = null;
        float cost = 0;
        if (skill.cost().isPresent()) {
            ResourceCost resourceCost = skill.cost().get();
            payer = resourcePath(data, path, resourceCost.resource());
            cost = (float) (resourceCost.amount() * config().costMultiplier);
            if (payer == null || payer.resource() < cost) {
                ResourceDefinition resource = defs().resources().get(resourceCost.resource());
                player.sendSystemMessage(Component.translatable("mythbound.message.not_enough",
                        resource == null ? Component.literal(resourceCost.resource().toString()) : resource.name()), true);
                return;
            }
        }
        ServerLevel level = player.level();
        AbilityState.ElementMemory element = AbilityRuntime.cast(player, skill.element());
        if (!skill.effect().activate(new ActiveSkill.Context(player, level, path, key))) {
            AbilityRuntime.uncast(player, element);
            return;
        }
        // Glide already drained its own bar. An explicit cost on another bar still applies.
        if (payer != null && !(skill.effect() instanceof GlideSkill && payer == progress)
                && !AbilityRuntime.freeCast(player, data.path(PathType.ORIGIN) == payer ? PathType.ORIGIN : PathType.CLASS)) {
            payer.setResource(payer.resource() - cost);
        }
        int cooldown = (int) Math.round(skill.cooldown() * config().cooldownMultiplier);
        if (skill.effect() instanceof GlideSkill glide && glide.mode() == GlideSkill.Mode.LAUNCH) {
            data.abilities.flight.launch(player, path, key, cooldown);
        } else if (cooldown > 0) {
            data.cooldowns().put(cooldownKey, cooldown);
        }
        Fx.particles(level, skill.particles(), player.getX(), player.getY() + 1.0, player.getZ());
        skill.sound().ifPresent(sound -> Fx.sound(level, sound, player.position(), 1.0F, 1.0F));
        syncResources(player, data);
        AbilityRuntime.fire(player, AbilityTriggers.ON_SKILL_USE, null, null, 0);
        if (earnsXp(player)) {
            PathDefinition definition = definition(data, path);
            int xp = 0;
            for (XpSource source : definition.xpSources()) {
                xp += source.onSkillUsed(player, path);
            }
            addXp(player, path, xp, true);
        }
    }

    /** XP sources never give XP in creative or spectator. */
    private static boolean earnsXp(ServerPlayer player) {
        return !player.isCreative() && !player.isSpectator();
    }

    public static void reduceCooldown(ServerPlayer player, PathType path, String node, int ticks) {
        CharacterData data = get(player);
        String key = CharacterData.cooldownKey(path, node);
        Integer left = data.cooldowns().get(key);
        if (left != null) {
            if (left <= ticks) {
                data.cooldowns().remove(key);
            } else {
                data.cooldowns().put(key, left - ticks);
            }
            data.resourcesDirty = true;
        }
    }

    public static int cooldown(ServerPlayer player, PathType path, String node) {
        return get(player).cooldowns().getOrDefault(CharacterData.cooldownKey(path, node), 0);
    }

    public static void setCooldown(ServerPlayer player, PathType path, String node, int ticks) {
        CharacterData data = get(player);
        String key = CharacterData.cooldownKey(path, node);
        Integer old = ticks > 0 ? data.cooldowns().put(key, ticks) : data.cooldowns().remove(key);
        if (old == null || old != ticks) {
            data.resourcesDirty = true;
        }
    }

    /** The path whose current resource bar is {@code resource}, preferring {@code preferred}. */
    @Nullable
    private static PathProgress resourcePath(CharacterData data, PathType preferred, Identifier resource) {
        if (data.path(preferred).resourceId().filter(resource::equals).isPresent()) {
            return data.path(preferred);
        }
        for (PathType path : PathType.values()) {
            if (data.path(path).resourceId().filter(resource::equals).isPresent()) {
                return data.path(path);
            }
        }
        return null;
    }

    // Resources

    private static void updateResource(CharacterData data, PathType path) {
        PathProgress progress = data.path(path);
        Optional<Identifier> id = CharacterLogic.resourceId(definition(data, path), tree(data, path), progress);
        ResourceDefinition resource = id.map(defs().resources()::get).orElse(null);
        if (!id.equals(progress.resourceId())) {
            progress.setResourceId(id);
            progress.setResource(resource == null ? 0 : resource.start());
            data.resourcesDirty = true;
        } else if (resource != null && progress.resource() > resource.max()) {
            progress.setResource(resource.max());
        }
    }

    private static void fire(ServerPlayer player, CharacterData data, ResourceEvent event) {
        for (PathType path : PathType.values()) {
            PathProgress progress = data.path(path);
            ResourceDefinition resource = progress.resourceId().map(defs().resources()::get).orElse(null);
            if (resource == null) {
                continue;
            }
            float change = 0;
            for (ResourceTrigger trigger : resource.gain()) {
                change += trigger.gain(event);
            }
            if (change != 0) {
                setResource(data, progress, resource, progress.resource() + change);
            }
        }
    }

    public static float resourceFraction(ServerPlayer player, PathType path) {
        PathProgress progress = get(player).path(path);
        ResourceDefinition resource = progress.resourceId().map(defs().resources()::get).orElse(null);
        return resource == null ? -1 : progress.resource() / resource.max();
    }

    /** The current amount of the resource of {@code path}, 0 without one. */
    public static float resource(ServerPlayer player, PathType path) {
        PathProgress progress = get(player).path(path);
        return progress.resourceId().map(defs().resources()::get).isPresent() ? progress.resource() : 0;
    }

    public static void addResource(ServerPlayer player, PathType path, float amount) {
        CharacterData data = get(player);
        PathProgress progress = data.path(path);
        ResourceDefinition resource = progress.resourceId().map(defs().resources()::get).orElse(null);
        if (resource != null) {
            setResource(data, progress, resource, progress.resource() + amount);
        }
    }

    public static double drawTimeMultiplier(ServerPlayer player) {
        double multiplier = 1;
        for (AbilityState.Entry entry : get(player).abilities.entries) {
            multiplier *= entry.ability().drawTimeMultiplier();
        }
        return multiplier;
    }

    public static boolean inCombat(ServerPlayer player) {
        return player.level().getGameTime() - get(player).lastCombatTick < config().combatTimeout;
    }

    private static void setResource(CharacterData data, PathProgress progress, ResourceDefinition resource, float value) {
        float clamped = Math.max(0, Math.min(resource.max(), value));
        if (clamped != progress.resource()) {
            if ((progress.resource() > 0) != (clamped > 0)
                    && data.abilities.flight.usesResource(progress == data.path(PathType.ORIGIN) ? PathType.ORIGIN : PathType.CLASS)) {
                data.flightResourceChanged = true;
            }
            progress.setResource(clamped);
            data.resourcesDirty = true;
        }
    }

    public static void tick(ServerPlayer player) {
        CharacterData data = get(player);
        if (!data.created()) {
            data.abilities.flight.tick(player);
            return;
        }
        EvolutionEffects.tick(player);
        long time = player.level().getGameTime();
        Iterator<Map.Entry<String, Integer>> cooldowns = data.cooldowns().entrySet().iterator();
        while (cooldowns.hasNext()) {
            Map.Entry<String, Integer> entry = cooldowns.next();
            if (entry.getValue() <= 1) {
                cooldowns.remove();
            } else {
                entry.setValue(entry.getValue() - 1);
            }
        }
        for (PathType path : PathType.values()) {
            PathProgress progress = data.path(path);
            ResourceDefinition resource = progress.resourceId().map(defs().resources()::get).orElse(null);
            if (resource == null) {
                continue;
            }
            boolean inCombat = time - data.lastCombatTick < resource.combatTimeout();
            float value = progress.resource();
            for (ResourceDefinition.Regen regen : resource.regen()) {
                if (time % regen.interval() == 0 && regen.when().test(player, inCombat)) {
                    value += regen.amount();
                }
            }
            setResource(data, progress, resource, value);
        }
        fire(player, data, new ResourceEvent(ResourceEvent.Kind.TICK, player, 1, null));
        AbilityRuntime.tick(player);
        ActivityTracker.tick(player, data.activity);
        for (PathType path : PathType.values()) {
            PathDefinition definition = definition(data, path);
            if (definition != null && earnsXp(player)) {
                int xp = 0;
                for (XpSource source : definition.xpSources()) {
                    xp += source.onTick(player, time);
                }
                addXp(player, path, xp, true);
            }
        }
        if (time % EFFECT_REFRESH == 0) {
            for (CharacterData.AppliedEffect effect : data.appliedEffects) {
                player.addEffect(new MobEffectInstance(effect.effect(), EFFECT_DURATION, effect.amplifier(), true, effect.showIcon(), effect.showIcon()));
            }
        }
        if (data.resourcesDirty && (data.flightResourceChanged || time - data.lastResourceSync >= RESOURCE_SYNC_INTERVAL)) {
            syncResources(player, data);
        }
    }

    // Game events

    /** Combat state only counts damage between living entities. */
    public static void onDealDamage(ServerPlayer player, Entity target, DamageSource source, float amount) {
        CharacterData data = get(player);
        if (data.created()) {
            if (target instanceof LivingEntity) {
                data.lastCombatTick = player.level().getGameTime();
            }
            fire(player, data, new ResourceEvent(ResourceEvent.Kind.DEAL_DAMAGE, player, amount, target));
            if (source.is(DamageTypeTags.IS_PROJECTILE) && target instanceof LivingEntity) {
                fire(player, data, new ResourceEvent(ResourceEvent.Kind.PROJECTILE_HIT, player, Projectiles.registerHit(player), target));
            }
            AbilityRuntime.fire(player, AbilityTriggers.ON_HIT, target, source, amount);
            Summons.ownerFought(player, target);
        }
    }

    public static void onTakeDamage(ServerPlayer player, @Nullable Entity attacker, DamageSource source, float amount) {
        CharacterData data = get(player);
        if (data.created()) {
            if (attacker instanceof LivingEntity) {
                data.lastCombatTick = player.level().getGameTime();
                Summons.ownerFought(player, attacker);
            }
            fire(player, data, new ResourceEvent(ResourceEvent.Kind.TAKE_DAMAGE, player, amount, attacker));
            AbilityRuntime.fire(player, AbilityTriggers.ON_HURT, attacker, source, amount);
        }
    }

    public static void onShieldBlock(ServerPlayer player, DamageSource source) {
        if (get(player).created()) {
            AbilityRuntime.shieldBlocked(player, source);
            onActivity(player, Activity.of(Activity.Kind.SHIELD_BLOCK));
        }
    }

    public static void onKill(ServerPlayer player, LivingEntity victim, DamageSource source) {
        CharacterData data = get(player);
        if (!data.created()) {
            return;
        }
        fire(player, data, new ResourceEvent(ResourceEvent.Kind.KILL, player, 1, victim));
        AbilityRuntime.fire(player, AbilityTriggers.ON_KILL, victim, source, 0);
        awardKillXp(player, data, victim, source, 1, List.of(PathType.values()));
    }

    /** A summon of {@code owner} killed {@code victim}: kill XP of the summoning ability's path only, times the multiplier. */
    public static void onSummonKill(ServerPlayer owner, LivingEntity victim, DamageSource source, double multiplier, PathType path) {
        CharacterData data = get(owner);
        if (data.created()) {
            awardKillXp(owner, data, victim, source, multiplier, List.of(path));
        }
    }

    private static void awardKillXp(ServerPlayer player, CharacterData data, LivingEntity victim, DamageSource damage, double multiplier,
                                    List<PathType> paths) {
        if (!earnsXp(player)) {
            return;
        }
        for (PathType path : paths) {
            PathDefinition definition = definition(data, path);
            if (definition != null) {
                int xp = 0;
                for (XpSource source : definition.xpSources()) {
                    xp += source.onKill(player, victim, damage);
                }
                addXp(player, path, Math.round(xp * multiplier), true);
            }
        }
    }

    public static void onActivity(ServerPlayer player, Activity activity) {
        CharacterData data = get(player);
        if (!data.created() || !earnsXp(player)) {
            return;
        }
        for (PathType path : PathType.values()) {
            PathDefinition definition = definition(data, path);
            if (definition != null) {
                int xp = 0;
                for (XpSource source : definition.xpSources()) {
                    xp += source.onActivity(player, activity);
                }
                addXp(player, path, xp, true);
            }
        }
    }

    public static void onInteractBlock(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        ActivityTracker.interactBlock(player, get(player).activity, hand, hit);
    }

    public static void onBlockBroken(ServerPlayer player, BlockState state) {
        CharacterData data = get(player);
        if (!data.created() || !earnsXp(player)) {
            return;
        }
        for (PathType path : PathType.values()) {
            PathDefinition definition = definition(data, path);
            if (definition != null) {
                int xp = 0;
                for (XpSource source : definition.xpSources()) {
                    xp += source.onBlockBroken(player, state);
                }
                addXp(player, path, xp, true);
            }
        }
    }

    // Passives

    private static void applyPassives(ServerPlayer player, CharacterData data) {
        for (CharacterData.AppliedModifier modifier : data.appliedModifiers) {
            AttributeInstance instance = player.getAttribute(modifier.attribute());
            if (instance != null) {
                instance.removeModifier(modifier.id());
            }
        }
        data.appliedModifiers.clear();
        AbilityState state = data.abilities;
        for (Holder<MobEffect> effect : state.clearConditionals()) {
            player.removeEffect(effect);
        }
        state.entries.clear();
        List<CharacterData.AppliedEffect> oldEffects = new ArrayList<>(data.appliedEffects);
        data.appliedEffects.clear();
        if (data.created()) {
            for (PathType path : PathType.values()) {
                Collector collector = new Collector(player, path, data);
                for (Map.Entry<String, PassiveAbility> entry : CharacterLogic.passiveEntries(definition(data, path), tree(data, path), data.path(path))) {
                    state.entries.add(new AbilityState.Entry(path, entry.getKey(), entry.getValue()));
                    collector.key = entry.getKey();
                    collector.index = 0;
                    entry.getValue().collect(collector);
                }
            }
        }
        for (CharacterData.AppliedEffect effect : oldEffects) {
            if (data.appliedEffects.stream().noneMatch(e -> e.effect().equals(effect.effect()))) {
                player.removeEffect(effect.effect());
            }
        }
        for (CharacterData.AppliedEffect effect : data.appliedEffects) {
            player.addEffect(new MobEffectInstance(effect.effect(), EFFECT_DURATION, effect.amplifier(), true, effect.showIcon(), effect.showIcon()));
        }
        AbilityRuntime.restoreTemporary(player);
        state.flight.refresh(player, data.created() ? state.entries : List.of());
        AbilityRuntime.refreshConditionals(player);
    }

    /** Modifier ids are {@code mythbound:<path>/<passive key>/<n>}: one id per modifier of one passive, never stacked. */
    private static final class Collector implements PassiveContext {
        private final ServerPlayer player;
        private final PathType path;
        private final CharacterData data;
        private String key = "";
        private int index;

        Collector(ServerPlayer player, PathType path, CharacterData data) {
            this.player = player;
            this.path = path;
            this.data = data;
        }

        @Override
        public ServerPlayer player() {
            return player;
        }

        @Override
        public PathType path() {
            return path;
        }

        @Override
        public void attribute(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation, Optional<AbilityCondition> condition) {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance == null) {
                return;
            }
            Identifier id = Mythbound.id(path.getSerializedName() + "/" + key + "/" + index++);
            AttributeModifier modifier = new AttributeModifier(id, amount, operation);
            if (condition.isPresent()) {
                data.abilities.addConditionalModifier(path, attribute, modifier, condition.get());
            } else {
                instance.addTransientModifier(modifier);
            }
            data.appliedModifiers.add(new CharacterData.AppliedModifier(attribute, id));
        }

        @Override
        public void effect(Holder<MobEffect> effect, int amplifier, boolean showIcon, Optional<AbilityCondition> condition) {
            if (condition.isPresent()) {
                data.abilities.addConditionalEffect(path, effect, amplifier, showIcon, condition.get());
                return;
            }
            data.appliedEffects.removeIf(e -> e.effect().equals(effect) && e.amplifier() <= amplifier);
            if (data.appliedEffects.stream().noneMatch(e -> e.effect().equals(effect))) {
                data.appliedEffects.add(new CharacterData.AppliedEffect(effect, amplifier, showIcon));
            }
        }
    }
}
