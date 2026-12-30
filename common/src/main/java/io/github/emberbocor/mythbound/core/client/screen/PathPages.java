package io.github.emberbocor.mythbound.core.client.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.client.render.Palette;
import io.github.emberbocor.mythbound.core.data.AbilityEntry;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.SkillNode;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * The tab pages of an origin or class in the creation wizard (Overview, Skills, Evolution), read from its definition
 * and skill tree. The base tree is every large node that is not an evolution and not reached through one; a branch is
 * what an evolution node leads to until the next evolution.
 */
final class PathPages {
    private static final Identifier FALLBACK_ICON = Identifier.withDefaultNamespace("book");

    private PathPages() {
    }

    /** Evolution nodes by level, as keys, in tree order within a level. */
    static Map<Integer, List<String>> evolutions(@Nullable SkillTree tree) {
        Map<Integer, List<String>> byLevel = new TreeMap<>();
        if (tree != null) {
            tree.nodes().forEach((key, node) -> {
                if (node.evolution().isPresent()) {
                    byLevel.computeIfAbsent(node.level(), level -> new ArrayList<>()).add(key);
                }
            });
        }
        return byLevel;
    }

    static String selectedEvolution(Map<Integer, List<String>> levels, @Nullable String requested) {
        if (requested != null && levels.values().stream().anyMatch(keys -> keys.contains(requested))) return requested;
        return levels.values().iterator().next().getFirst();
    }

    /** The nodes an evolution node leads to, up to (not including) the next evolution node. */
    static Set<String> branch(SkillTree tree, String evolution) {
        Set<String> branch = new HashSet<>();
        Set<String> reached = new HashSet<>(Set.of(evolution));
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Map.Entry<String, SkillNode> entry : tree.nodes().entrySet()) {
                SkillNode node = entry.getValue();
                if (node.evolution().isEmpty() && !reached.contains(entry.getKey()) && node.requires().stream().anyMatch(reached::contains)) {
                    reached.add(entry.getKey());
                    branch.add(entry.getKey());
                    changed = true;
                }
            }
        }
        return branch;
    }

    /** Large nodes of a set, by level and then name. */
    private static List<SkillNode> large(SkillTree tree, Set<String> keys) {
        return keys.stream().map(tree::node).filter(node -> node != null && node.size() == SkillNode.Size.LARGE && node.evolution().isEmpty())
                .sorted(Comparator.comparingInt(SkillNode::level).thenComparing(node -> node.name().getString())).toList();
    }

    static List<SkillNode> baseNodes(@Nullable SkillTree tree) {
        if (tree == null) {
            return List.of();
        }
        Set<String> keys = new HashSet<>(tree.nodes().keySet());
        evolutions(tree).values().forEach(level -> level.forEach(key -> keys.removeAll(branch(tree, key))));
        return large(tree, keys);
    }

    // Pages

    /** Lore, then the abilities and weaknesses with their icons, then the starter kit. */
    static void overview(DetailView view, PathDefinition definition, boolean starterKit) {
        if (!definition.description().getString().isEmpty()) {
            view.text(definition.description(), Palette.TEXT);
            view.gap(5);
        }
        definition.abilities().forEach(entry -> entry(view, entry, Palette.HEADING));
        definition.weaknesses().forEach(entry -> entry(view, entry, Palette.BAD));
        if (definition.weaknesses().stream().noneMatch(PathPages::shown)) {
            view.add(DetailView.EntryRow.of(ItemStack.EMPTY, Component.translatable("mythbound.screen.weaknesses"), Palette.HEADING,
                    Component.translatable("mythbound.screen.none"), view.width()));
        }
        List<ItemStack> kit = definition.starterKit().stream().map(ItemStackTemplate::create).toList();
        if (starterKit && !kit.isEmpty()) {
            view.gap(2);
            view.rule();
            view.heading(Component.translatable("mythbound.screen.starter_kit"), Palette.HEADING);
            view.gap(2);
            view.add(DetailView.Items.of(kit, view.width()));
        }
    }

    private static boolean shown(AbilityEntry entry) {
        return entry.name().isPresent() || entry.description().isPresent();
    }

    /** One ability or weakness as a row with its icon (a book without one); nothing without name and description. */
    private static void entry(DetailView view, AbilityEntry entry, int titleColor) {
        if (shown(entry)) {
            view.add(DetailView.EntryRow.of(MythDraw.icon(entry.icon().orElse(FALLBACK_ICON)), entry.name().orElse(Component.empty()), titleColor,
                    entry.description().orElse(Component.empty()), view.width()));
        }
    }

    static void skills(DetailView view, @Nullable SkillTree tree) {
        List<SkillNode> nodes = baseNodes(tree);
        if (nodes.isEmpty()) {
            view.text(Component.translatable("mythbound.screen.none"), Palette.SOFT);
        }
        nodes.forEach(node -> view.add(row(node, view.width())));
    }

    private static DetailView.SkillRow row(SkillNode node, int width) {
        return DetailView.SkillRow.of(node.icon(), node.name(), node.skill().isPresent(), node.level(), node.description(), width);
    }

    /**
     * Every evolution level as a title with its branches as buttons; the selected branch shows its description and its large
     * nodes below the buttons of its level.
     */
    static void evolution(DetailView view, PathDefinition definition, @Nullable SkillTree tree, @Nullable String selected,
                          Consumer<String> select) {
        Map<Integer, List<String>> evolutions = evolutions(tree);
        if (tree == null || evolutions.isEmpty()) {
            view.text(Component.translatable("mythbound.screen.none"), Palette.SOFT);
            return;
        }
        String chosen = selectedEvolution(evolutions, selected);
        boolean first = true;
        for (Map.Entry<Integer, List<String>> level : evolutions.entrySet()) {
            if (!first) {
                view.gap(2);
                view.rule();
            }
            first = false;
            view.heading(Component.translatable("mythbound.screen.evolution_title", definition.name(), level.getKey()), Palette.EVOLUTION);
            view.gap(3);
            Map<String, DetailView.Branch> branches = new LinkedHashMap<>();
            for (String key : level.getValue()) {
                SkillNode node = tree.node(key);
                branches.put(key, new DetailView.Branch(key, node.icon(), node.evolution().orElseThrow().name()));
            }
            view.add(new DetailView.BranchButtons(List.copyOf(branches.values()), chosen, select, view.width()));
            if (branches.containsKey(chosen)) {
                SkillNode node = tree.node(chosen);
                view.gap(2);
                if (!node.description().getString().isEmpty()) {
                    view.text(node.description(), Palette.TEXT);
                    view.gap(4);
                }
                List<SkillNode> nodes = large(tree, branch(tree, chosen));
                if (nodes.isEmpty()) {
                    view.text(Component.translatable("mythbound.screen.none"), Palette.SOFT);
                }
                nodes.forEach(branchNode -> view.add(row(branchNode, view.width())));
            }
        }
    }
}
