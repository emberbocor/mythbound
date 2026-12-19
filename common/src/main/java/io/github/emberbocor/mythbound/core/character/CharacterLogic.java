package io.github.emberbocor.mythbound.core.character;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.data.Evolution;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.ResourceDefinition;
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
        return tree == null ? Optional.empty() : formKey(tree, progress).map(tree::node);
    }

    /** Stable node key of the same form, including the unlock-order tie break. */
    public static Optional<String> formKey(SkillTree tree, PathProgress progress) {
        SkillNode best = null;
        String bestKey = null;
        for (String key : activeNodes(tree, progress)) {
            SkillNode node = tree.node(key);
            if (node.evolution().isPresent() && (best == null || node.level() >= best.level())) {
                best = node;
                bestKey = key;
            }
        }
        return Optional.ofNullable(bestKey);
    }

    /** The evolution name, or {@code Class · Specialization} for a label evolution, or the plain name. */
    public static Component displayName(PathDefinition definition, @Nullable SkillTree tree, PathProgress progress) {
        return form(tree, progress).flatMap(SkillNode::evolution).map(evolution -> evolution.display() == Evolution.Display.LABEL
                ? Component.empty().append(definition.name()).append(" · ").append(evolution.name())
                : evolution.name()).orElse(definition.name());
    }

    public static Optional<Identifier> resourceId(@Nullable PathDefinition definition, @Nullable SkillTree tree, PathProgress progress) {
        if (definition == null) {
            return Optional.empty();
        }
        return form(tree, progress).flatMap(SkillNode::evolution).flatMap(evolution -> evolution.resource()).or(definition::resource);
    }

    public static List<PassiveAbility> passives(@Nullable PathDefinition definition, @Nullable SkillTree tree, PathProgress progress) {
        return passiveEntries(definition, tree, progress).stream().map(Map.Entry::getValue).toList();
    }

    /**
     * Active passives keyed {@code innate/<i>}, {@code weakness/<i>} or {@code <node>/<i>}: stable while the same data
     * and nodes are active, so modifier ids built from them never stack.
     */
    public static List<Map.Entry<String, PassiveAbility>> passiveEntries(@Nullable PathDefinition definition, @Nullable SkillTree tree, PathProgress progress) {
        List<Map.Entry<String, PassiveAbility>> passives = new ArrayList<>();
        if (definition == null) {
            return passives;
        }
        for (int i = 0; i < definition.abilities().size(); i++) {
            passives.add(Map.entry("innate/" + i, definition.abilities().get(i).ability()));
        }
        for (int i = 0; i < definition.weaknesses().size(); i++) {
            passives.add(Map.entry("weakness/" + i, definition.weaknesses().get(i).ability()));
        }
        for (String key : activeNodes(tree, progress)) {
            List<PassiveAbility> abilities = tree.node(key).abilities();
            for (int i = 0; i < abilities.size(); i++) {
                passives.add(Map.entry(key + "/" + i, abilities.get(i)));
            }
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

    /** The key of the evolution node a node belongs to (itself for an evolution node), found through its requirements. */
    public static Optional<String> branch(@Nullable SkillTree tree, String key) {
        return branch(tree, key, new HashSet<>());
    }

    private static Optional<String> branch(@Nullable SkillTree tree, String key, Set<String> seen) {
        SkillNode node = tree == null ? null : tree.node(key);
        if (node == null || !seen.add(key)) {
            return Optional.empty();
        }
        if (node.evolution().isPresent()) {
            return Optional.of(key);
        }
        for (String required : node.requires()) {
            Optional<String> found = branch(tree, required, seen);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    /** The nodes of an exclusive group, the node itself included, from left to right as they stand in the tree. */
    public static List<String> exclusiveChoices(SkillTree tree, String key) {
        SkillNode node = tree.node(key);
        if (node == null || node.exclusiveGroup().isEmpty()) {
            return List.of(key);
        }
        return tree.nodes().entrySet().stream().filter(entry -> entry.getValue().exclusiveGroup().equals(node.exclusiveGroup()))
                .sorted(java.util.Comparator.comparingDouble((Map.Entry<String, SkillNode> entry) -> entry.getValue().column())
                        .thenComparingDouble(entry -> entry.getValue().row()).thenComparing(Map.Entry::getKey))
                .map(Map.Entry::getKey).toList();
    }

    /** The large nodes that open along an evolution node's branch, by level. */
    public static List<SkillNode> branchNodes(SkillTree tree, String evolutionKey) {
        return tree.nodes().entrySet().stream()
                .filter(entry -> !entry.getKey().equals(evolutionKey) && entry.getValue().size() == SkillNode.Size.LARGE
                        && branch(tree, entry.getKey()).filter(evolutionKey::equals).isPresent())
                .map(Map.Entry::getValue)
                .sorted(java.util.Comparator.comparingInt(SkillNode::level).thenComparingDouble(SkillNode::row))
                .toList();
    }

    /** The branch colour: its {@code accent_color}, else the colour of the resource bar it uses, else gold. */
    public static int accentColor(Evolution evolution, @Nullable PathDefinition definition,
                                  java.util.function.Function<Identifier, ResourceDefinition> resources) {
        if (evolution.accentColor().isPresent()) {
            return 0xFF000000 | evolution.accentColor().get();
        }
        Optional<Identifier> resource = evolution.resource().or(() -> definition == null ? Optional.empty() : definition.resource());
        ResourceDefinition bar = resource.map(resources).orElse(null);
        return bar == null ? 0xFFE8B84A : 0xFF000000 | bar.color();
    }
}
