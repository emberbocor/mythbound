package io.github.emberbocor.mythbound.core.client;

import io.github.emberbocor.mythbound.core.ability.LavaSwimAbility;
import io.github.emberbocor.mythbound.core.ability.WingsAbility;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.character.StatSummary;
import java.util.ArrayList;
import java.util.List;

import java.util.HashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterData;
import io.github.emberbocor.mythbound.core.data.DefinitionSet;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.ResourceDefinition;
import io.github.emberbocor.mythbound.core.data.ServerSettings;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import io.github.emberbocor.mythbound.core.network.CharacterPayload;

/** What the server sent this client about its own character. */
public final class ClientState {
    private static DefinitionSet definitions = DefinitionSet.EMPTY;
    private static ServerSettings settings = ServerSettings.DEFAULT;
    private static CharacterData character = new CharacterData();
    private static CharacterPayload.PathStatus[] status = {new CharacterPayload.PathStatus(0, 0), new CharacterPayload.PathStatus(0, 0)};
    private static final Map<String, Integer> COOLDOWNS = new HashMap<>();
    private static final Map<String, Integer> COOLDOWN_TOTALS = new HashMap<>();
    private static List<StatSummary.StatValue> stats = List.of();
    private static boolean received;

    private ClientState() {
    }

    public static DefinitionSet definitions() {
        return definitions;
    }

    public static ServerSettings settings() {
        return settings;
    }

    public static CharacterData character() {
        return character;
    }

    /** True once the server sent a character (the server has the mod and the player joined). */
    public static boolean received() {
        return received;
    }

    /** The stats Mythbound gives the player, as the server computed them. */
    public static List<StatSummary.StatValue> stats() {
        return stats;
    }

    /** How much longer bows and crossbows take to draw for this client's player. */
    public static double drawTimeMultiplier() {
        double multiplier = 1;
        if (received && character.created()) {
            for (PathType path : PathType.values()) {
                for (PassiveAbility passive : CharacterLogic.passives(definition(path), tree(path), character.path(path))) {
                    multiplier *= passive.drawTimeMultiplier();
                }
            }
        }
        return multiplier;
    }

    /** Swimming speed multiplier of this client's player (loaders without a swim speed attribute). */
    public static double swimSpeedMultiplier() {
        double multiplier = 1;
        for (PassiveAbility passive : passives()) {
            multiplier *= passive.swimSpeedMultiplier();
        }
        return multiplier;
    }

    /** The strongest night sight of this client's player, 0-1. */
    public static float nightSight() {
        float strength = 0;
        for (PassiveAbility passive : passives()) {
            strength = Math.max(strength, passive.nightSight());
        }
        return strength;
    }

    /** The wings passive of this client's player with the path it belongs to, or {@code null}. */
    @Nullable
    public static Map.Entry<PathType, WingsAbility> wings() {
        if (received && character.created()) {
            for (PathType path : PathType.values()) {
                for (PassiveAbility passive : CharacterLogic.passives(definition(path), tree(path), character.path(path))) {
                    if (passive instanceof WingsAbility wings) {
                        return Map.entry(path, wings);
                    }
                }
            }
        }
        return null;
    }

    /** The lava swim passive of this client's player, or {@code null}. */
    @Nullable
    public static LavaSwimAbility lavaSwim() {
        for (PassiveAbility passive : passives()) {
            if (passive instanceof LavaSwimAbility swim) {
                return swim;
            }
        }
        return null;
    }

    private static List<PassiveAbility> passives() {
        List<PassiveAbility> passives = new ArrayList<>();
        if (received && character.created()) {
            for (PathType path : PathType.values()) {
                passives.addAll(CharacterLogic.passives(definition(path), tree(path), character.path(path)));
            }
        }
        return passives;
    }

    public static CharacterPayload.PathStatus status(PathType path) {
        return status[path.ordinal()];
    }

    @Nullable
    public static PathDefinition definition(PathType path) {
        return definitions.path(path, character.path(path).id());
    }

    @Nullable
    public static SkillTree tree(PathType path) {
        return definitions.tree(definition(path));
    }

    @Nullable
    public static ResourceDefinition resource(PathType path) {
        return character.path(path).resourceId().map(definitions.resources()::get).orElse(null);
    }

    public static int cooldown(String key) {
        return COOLDOWNS.getOrDefault(key, 0);
    }

    /** Remaining part of the cooldown, 1 right after use. */
    public static float cooldownFraction(String key) {
        int remaining = cooldown(key);
        return remaining <= 0 ? 0 : remaining / (float) Math.max(remaining, COOLDOWN_TOTALS.getOrDefault(key, remaining));
    }

    static void setDefinitions(DefinitionSet newDefinitions, ServerSettings newSettings) {
        definitions = newDefinitions;
        settings = newSettings;
        received = false;
    }

    static void setCharacter(CharacterPayload payload) {
        character = payload.data();
        status = new CharacterPayload.PathStatus[] {payload.origin(), payload.clazz()};
        stats = payload.stats();
        setCooldowns(character.cooldowns());
        received = true;
    }

    static void setResources(float origin, float clazz, Map<String, Integer> cooldowns) {
        character.path(PathType.ORIGIN).setResource(origin);
        character.path(PathType.CLASS).setResource(clazz);
        setCooldowns(cooldowns);
    }

    private static void setCooldowns(Map<String, Integer> cooldowns) {
        cooldowns.forEach((key, remaining) -> {
            if (remaining > COOLDOWNS.getOrDefault(key, 0)) {
                COOLDOWN_TOTALS.put(key, remaining);
            }
        });
        COOLDOWNS.clear();
        COOLDOWNS.putAll(cooldowns);
        COOLDOWN_TOTALS.keySet().retainAll(COOLDOWNS.keySet());
    }

    static void tickCooldowns() {
        COOLDOWNS.replaceAll((key, remaining) -> remaining - 1);
        COOLDOWNS.values().removeIf(remaining -> remaining <= 0);
        COOLDOWN_TOTALS.keySet().retainAll(COOLDOWNS.keySet());
    }

    public static void reset() {
        definitions = DefinitionSet.EMPTY;
        settings = ServerSettings.DEFAULT;
        character = new CharacterData();
        stats = List.of();
        COOLDOWNS.clear();
        COOLDOWN_TOTALS.clear();
        received = false;
    }
}
