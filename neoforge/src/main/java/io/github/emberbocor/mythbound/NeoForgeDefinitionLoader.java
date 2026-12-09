package io.github.emberbocor.mythbound;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import io.github.emberbocor.mythbound.core.data.DefinitionLoader;
import net.neoforged.neoforge.resource.ContextAwareReloadListener;

/** The definition loader with the registry lookup NeoForge injects into context-aware listeners. */
final class NeoForgeDefinitionLoader extends ContextAwareReloadListener {
    private final DefinitionLoader loader = new DefinitionLoader(state -> getRegistryLookup());

    @Override
    public CompletableFuture<Void> reload(SharedState state, Executor taskExecutor, PreparationBarrier barrier, Executor reloadExecutor) {
        return loader.reload(state, taskExecutor, barrier, reloadExecutor);
    }
}
