package io.github.emberbocor.mythbound.core.data;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.MythboundEvents;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;

/**
 * Loads {@code data/<namespace>/mythbound/{origin,class,skill_tree,resource}/<id>.json}. A file that does not parse is
 * logged and skipped; cross references are checked and logged. Runs again on {@code /reload}.
 */
public final class DefinitionLoader implements PreparableReloadListener {
    public static final Identifier ID = Mythbound.id("definitions");

    private final Function<SharedState, HolderLookup.Provider> registries;

    public DefinitionLoader(Function<SharedState, HolderLookup.Provider> registries) {
        this.registries = registries;
    }

    @Override
    public CompletableFuture<Void> reload(SharedState state, Executor taskExecutor, PreparationBarrier barrier, Executor reloadExecutor) {
        ResourceManager manager = state.resourceManager();
        HolderLookup.Provider provider = registries.apply(state);
        return CompletableFuture.supplyAsync(() -> load(manager, provider), taskExecutor)
                .thenCompose(barrier::wait)
                .thenAcceptAsync(definitions -> {
                    Definitions.setServer(definitions);
                    MythboundEvents.definitionsReloaded();
                }, reloadExecutor);
    }

    static DefinitionSet load(ResourceManager manager, HolderLookup.Provider provider) {
        RegistryOps<JsonElement> ops = provider.createSerializationContext(JsonOps.INSTANCE);
        Map<Identifier, ResourceDefinition> resources = scan(manager, ops, "resource", ResourceDefinition.CODEC);
        Map<Identifier, SkillTree> trees = scan(manager, ops, "skill_tree", SkillTree.CODEC);
        Map<Identifier, PathDefinition> origins = paths(scan(manager, ops, "origin", PathDefinition.CODEC), "origin", trees, resources);
        Map<Identifier, PathDefinition> classes = paths(scan(manager, ops, "class", PathDefinition.CODEC), "class", trees, resources);
        trees.forEach((id, tree) -> checkTree(id, tree, resources));
        Mythbound.LOGGER.info("Loaded {} origins, {} classes, {} skill trees and {} resource bars",
                origins.size(), classes.size(), trees.size(), resources.size());
        return new DefinitionSet(Map.copyOf(origins), Map.copyOf(classes), Map.copyOf(trees), Map.copyOf(resources));
    }

    private static <T> Map<Identifier, T> scan(ResourceManager manager, RegistryOps<JsonElement> ops, String folder, Codec<T> codec) {
        Map<Identifier, T> result = new HashMap<>();
        SimpleJsonResourceReloadListener.scanDirectory(manager, FileToIdConverter.json("mythbound/" + folder), ops, codec, result);
        return result;
    }

    private static Map<Identifier, PathDefinition> paths(Map<Identifier, PathDefinition> loaded, String kind,
                                                         Map<Identifier, SkillTree> trees, Map<Identifier, ResourceDefinition> resources) {
        Map<Identifier, PathDefinition> valid = new LinkedHashMap<>();
        loaded.forEach((id, definition) -> {
            if (!trees.containsKey(definition.tree())) {
                Mythbound.LOGGER.error("Mythbound {} {} skipped: skill tree {} does not exist", kind, id, definition.tree());
                return;
            }
            checkResource(kind + " " + id, definition.resource(), resources);
            valid.put(id, definition);
        });
        return valid;
    }

    private static void checkTree(Identifier id, SkillTree tree, Map<Identifier, ResourceDefinition> resources) {
        tree.nodes().forEach((key, node) -> {
            String where = "skill tree " + id + " node " + key;
            node.requires().stream().filter(other -> tree.node(other) == null)
                    .forEach(other -> Mythbound.LOGGER.warn("Mythbound {}: required node '{}' does not exist, the node can never be unlocked", where, other));
            node.revokes().stream().filter(other -> tree.node(other) == null)
                    .forEach(other -> Mythbound.LOGGER.warn("Mythbound {}: revoked node '{}' does not exist", where, other));
            node.evolution().ifPresent(evolution -> checkResource(where, evolution.resource(), resources));
            node.skill().flatMap(SkillDefinition::cost).ifPresent(cost -> checkResource(where, Optional.of(cost.resource()), resources));
        });
    }

    private static void checkResource(String where, Optional<Identifier> resource, Map<Identifier, ResourceDefinition> resources) {
        resource.filter(id -> !resources.containsKey(id))
                .ifPresent(id -> Mythbound.LOGGER.warn("Mythbound {}: resource bar {} does not exist", where, id));
    }
}
