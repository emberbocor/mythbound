package io.github.emberbocor.mythbound.core.client.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.client.ClientState;
import io.github.emberbocor.mythbound.core.client.render.MythDraw;
import io.github.emberbocor.mythbound.core.client.render.Palette;
import io.github.emberbocor.mythbound.core.data.AbilityEntry;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.ResourceDefinition;
import io.github.emberbocor.mythbound.core.data.SkillNode;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * The tab pages of an origin or class in the creation wizard (Overview, Skills, Evolution), read from its definition
 * and skill tree. The base tree is every large node that is not an evolution and not reached through one; a branch is
 * what an evolution node leads to until the next evolution.
 */
final class PathPages {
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

    /** The footer link text: the first evolution level and its names, or empty when the path has no evolution. */
    static Optional<Component> evolutionLink(@Nullable SkillTree tree) {
        Map<Integer, List<String>> evolutions = evolutions(tree);
        if (tree == null || evolutions.isEmpty()) {
            return Optional.empty();
        }
        Map.Entry<Integer, List<String>> first = evolutions.entrySet().iterator().next();
        return Optional.of(Component.translatable("mythbound.screen.evolution_link", first.getKey(), names(tree, first.getValue())));
    }

    private static Component names(SkillTree tree, List<String> keys) {
        Component names = Component.empty();
        for (int i = 0; i < keys.size(); i++) {
            SkillNode node = tree.node(keys.get(i));
            names = names.copy().append(i == 0 ? Component.empty() : Component.literal(" / ")).append(node.evolution().orElseThrow().name());
        }
        return names;
    }

    // Pages

    static void overview(DetailView view, PathDefinition definition, @Nullable SkillTree tree, boolean starterKit) {
        boolean any = false;
        for (AbilityEntry entry : definition.abilities()) {
            any |= entry(view, entry, Palette.HEADING);
        }
        boolean weakness = false;
        for (AbilityEntry entry : definition.weaknesses()) {
            weakness |= entry(view, entry, Palette.BAD);
        }
        if (!weakness) {
            view.entry(Component.translatable("mythbound.screen.weaknesses"), Palette.HEADING, Component.translatable("mythbound.screen.none"));
        }
        if (any || weakness) {
            view.gap(1);
        }
        int column = DetailView.Columns.columnWidth(view.width());
        List<DetailView.Block> skills = new ArrayList<>();
        skills.add(heading(Component.translatable("mythbound.screen.starting_skill"), column));
        List<SkillNode> starting = baseNodes(tree).stream().filter(node -> node.skill().isPresent() && node.level() <= 1).toList();
        if (starting.isEmpty()) {
            skills.add(lines(Component.translatable("mythbound.screen.none"), column));
        }
        starting.forEach(node -> skills.add(lines(Component.translatable("mythbound.screen.skill_level", node.name(), node.level()), column)));
        List<DetailView.Block> resource = new ArrayList<>();
        resource.add(heading(Component.translatable("mythbound.screen.resource"), column));
        ResourceDefinition definitionResource = definition.resource().map(ClientState.definitions().resources()::get).orElse(null);
        resource.add(lines(definitionResource == null ? Component.translatable("mythbound.screen.none") : definitionResource.name(), column));
        view.add(new DetailView.Columns(skills, resource));
        List<ItemStack> kit = definition.starterKit().stream().map(ItemStackTemplate::create).toList();
        if (starterKit && !kit.isEmpty()) {
            view.gap(2);
            view.rule();
            view.heading(Component.translatable("mythbound.screen.starter_kit"), Palette.HEADING);
            view.gap(2);
            view.add(DetailView.Items.of(kit, view.width()));
        }
    }

    private static DetailView.Lines heading(Component text, int width) {
        return new DetailView.Lines(MythDraw.wrap(text.copy().withStyle(ChatFormatting.BOLD), width), Palette.HEADING);
    }

    private static DetailView.Lines lines(Component text, int width) {
        return new DetailView.Lines(MythDraw.wrap(text, width), Palette.SOFT);
    }

    /** One ability or weakness: its name in bold over its description; without a name only the description. */
    private static boolean entry(DetailView view, AbilityEntry entry, int titleColor) {
        if (entry.name().isPresent()) {
            view.entry(entry.name().get(), titleColor, entry.description().orElse(Component.empty()));
            return true;
        }
        if (entry.description().isPresent()) {
            view.text(entry.description().get(), Palette.SOFT);
            view.gap(3);
            return true;
        }
        return false;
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
     * Every evolution level with its branches as buttons; the selected branch shows its description and its large
     * nodes below the buttons of its level.
     */
    static void evolution(DetailView view, PathDefinition definition, @Nullable SkillTree tree, @Nullable String selected,
                          Consumer<String> select) {
        Map<Integer, List<String>> evolutions = evolutions(tree);
        if (tree == null || evolutions.isEmpty()) {
            view.text(Component.translatable("mythbound.screen.none"), Palette.SOFT);
            return;
        }
        String chosen = selected != null && tree.node(selected) != null && tree.node(selected).evolution().isPresent()
                ? selected : evolutions.values().iterator().next().getFirst();
        boolean first = true;
        for (Map.Entry<Integer, List<String>> level : evolutions.entrySet()) {
            if (!first) {
                view.gap(2);
                view.rule();
            }
            first = false;
            view.heading(Component.translatable("mythbound.screen.evolution_title", definition.name(), level.getKey()), Palette.EVOLUTION);
            boolean auto = level.getValue().stream().allMatch(key -> tree.node(key).auto());
            view.text(Component.translatable(level.getValue().size() > 1 ? "mythbound.screen.evolution_permanent"
                    : auto ? "mythbound.screen.node_auto" : "mythbound.screen.evolution_unlock"), Palette.MUTED);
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
