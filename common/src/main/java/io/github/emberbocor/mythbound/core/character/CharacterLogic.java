package io.github.emberbocor.mythbound.core.character;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.data.AbilityEntry;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.SkillNode;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Rules of skill trees, evolution and forms; the same on server and client. */
public final class CharacterLogic {
    private CharacterLogic() {
    }

    public enum UnlockState {
        AVAILABLE, UNLOCKED, UNKNOWN, LEVEL, REQUIRES, EXCLUSIVE, REVOKED, POINTS
    }

    public static Set<String> revoked(@Nullable SkillTree tree, PathProgress progress) {
        Set<String> revoked = new HashSet<>();
        if (tree != null) {
            for (String key : progress.nodes()) {
                SkillNode node = tree.node(key);
                if (node != null) {
                    revoked.addAll(node.revokes());
                }
            }
        }
        return revoked;
    }

    /** Unlocked, existing and not revoked nodes, in unlock order. */
    public static List<String> activeNodes(@Nullable SkillTree tree, PathProgress progress) {
        List<String> active = new ArrayList<>();
        if (tree == null) {
            return active;
        }
        Set<String> revoked = revoked(tree, progress);
        for (String key : progress.nodes()) {
            if (tree.node(key) != null && !revoked.contains(key)) {
                active.add(key);
            }
        }
        return active;
    }

    /** The current evolution node (highest level among active evolution nodes). */
    public static Optional<SkillNode> form(@Nullable SkillTree tree, PathProgress progress) {
        SkillNode best = null;
        for (String key : activeNodes(tree, progress)) {
            SkillNode node = tree.node(key);
            if (node.evolution().isPresent() && (best == null || node.level() >= best.level())) {
                best = node;
            }
        }
        return Optional.ofNullable(best);
    }

    public static Component displayName(PathDefinition definition, @Nullable SkillTree tree, PathProgress progress) {
        return form(tree, progress).flatMap(SkillNode::evolution).map(evolution -> evolution.name()).orElse(definition.name());
    }

    public static Optional<Identifier> resourceId(@Nullable PathDefinition definition, @Nullable SkillTree tree, PathProgress progress) {
        if (definition == null) {
            return Optional.empty();
        }
        return form(tree, progress).flatMap(SkillNode::evolution).flatMap(evolution -> evolution.resource()).or(definition::resource);
    }

    public static List<PassiveAbility> passives(@Nullable PathDefinition definition, @Nullable SkillTree tree, PathProgress progress) {
        List<PassiveAbility> passives = new ArrayList<>();
        if (definition == null) {
            return passives;
        }
        definition.abilities().stream().map(AbilityEntry::ability).forEach(passives::add);
        definition.weaknesses().stream().map(AbilityEntry::ability).forEach(passives::add);
        for (String key : activeNodes(tree, progress)) {
            passives.addAll(tree.node(key).abilities());
        }
        return passives;
    }

    public static int spentPoints(@Nullable SkillTree tree, PathProgress progress) {
        int spent = 0;
        if (tree != null) {
            for (String key : progress.nodes()) {
                SkillNode node = tree.node(key);
                if (node != null) {
                    spent += node.cost();
                }
            }
        }
        return spent;
    }

    public static UnlockState unlockState(@Nullable SkillTree tree, PathProgress progress, String key, int points) {
        SkillNode node = tree == null ? null : tree.node(key);
        if (node == null) {
            return UnlockState.UNKNOWN;
        }
        if (progress.nodes().contains(key)) {
            return UnlockState.UNLOCKED;
        }
        if (revoked(tree, progress).contains(key)) {
            return UnlockState.REVOKED;
        }
        if (!progress.nodes().containsAll(node.requires())) {
            return UnlockState.REQUIRES;
        }
        if (node.exclusiveGroup().isPresent()) {
            String group = node.exclusiveGroup().get();
            for (String other : progress.nodes()) {
                SkillNode otherNode = tree.node(other);
                if (otherNode != null && otherNode.exclusiveGroup().filter(group::equals).isPresent()) {
                    return UnlockState.EXCLUSIVE;
                }
            }
        }
        if (progress.level() < node.level()) {
            return UnlockState.LEVEL;
        }
        return node.cost() > points ? UnlockState.POINTS : UnlockState.AVAILABLE;
    }

    /** Active nodes that carry an active skill. */
    public static boolean isActiveSkill(@Nullable SkillTree tree, PathProgress progress, String key) {
        return !key.isEmpty() && tree != null && tree.node(key) != null && tree.node(key).skill().isPresent()
                && progress.nodes().contains(key) && !revoked(tree, progress).contains(key);
    }

    /** Nodes of the tree by evolution, for the evolution path preview. */
    public static Map<Integer, List<SkillNode>> evolutionsByLevel(@Nullable SkillTree tree) {
        Map<Integer, List<SkillNode>> byLevel = new java.util.TreeMap<>();
        if (tree != null) {
            tree.nodes().values().stream().filter(node -> node.evolution().isPresent())
                    .forEach(node -> byLevel.computeIfAbsent(node.level(), level -> new ArrayList<>()).add(node));
        }
        return byLevel;
    }
}
