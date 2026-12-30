package io.github.emberbocor.mythbound.core.client.screen;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.client.ClientState;
import io.github.emberbocor.mythbound.core.client.appearance.OriginAppearances;
import io.github.emberbocor.mythbound.core.client.render.Palette;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** UI branches are node keys. Only the visual resolver determines the effective form. */
final class PreviewForms {
    record Entry(Optional<String> visual, Component name, int color) {
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final List<String> order;
    private final Map<Integer, List<String>> levels;
    private final Map<String, String> resolved = new LinkedHashMap<>();
    private final long generation;

    PreviewForms(Identifier origin, PathDefinition definition, @Nullable SkillTree tree) {
        var resources = ClientState.definitions().resources();
        var resolver = OriginAppearances.INSTANCE;
        generation = resolver.generation();
        int baseColor = definition.resource().map(resources::get).map(bar -> 0xFF000000 | bar.color()).orElse(Palette.ORIGIN);
        entries.put(PreviewCycle.BASE, new Entry(Optional.empty(), definition.name(), baseColor));
        levels = PathPages.evolutions(tree);
        if (tree != null) {
            for (var group : levels.values()) {
                for (var node : group) {
                    var evolution = tree.node(node).evolution().orElseThrow();
                    var visual = resolver.select(origin, Optional.of(node)).flatMap(OriginAppearances.Selection::evolution);
                    visual.ifPresent(key -> {
                        resolved.put(node, key);
                        entries.putIfAbsent(key, new Entry(visual, evolution.name(),
                                CharacterLogic.accentColor(evolution, definition, resources::get)));
                    });
                }
            }
        }
        order = List.copyOf(entries.keySet());
    }

    boolean stale() {
        return generation != OriginAppearances.INSTANCE.generation();
    }

    void configure(PreviewCycle cycle, long time, boolean lock, @Nullable String branch) {
        String selected = lock && !levels.isEmpty()
                ? resolved.getOrDefault(PathPages.selectedEvolution(levels, branch), PreviewCycle.BASE) : null;
        cycle.configure(time, order, selected);
    }

    Entry active(PreviewCycle cycle) {
        return entries.get(cycle.current());
    }
}
