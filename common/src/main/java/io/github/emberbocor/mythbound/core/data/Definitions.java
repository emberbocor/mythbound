package io.github.emberbocor.mythbound.core.data;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;

/** The definitions loaded on the server (logical server side). */
public final class Definitions {
    private static volatile DefinitionSet server = DefinitionSet.EMPTY;

    // A listener can finish before tags are installed or another listener fails.
    private static final Map<ResourceManager, DefinitionSet> candidates = new WeakHashMap<>();
    private static ResourceManager published;

    private Definitions() {
    }

    public static DefinitionSet server() {
        return server;
    }

    static synchronized void stage(ResourceManager manager, DefinitionSet definitions) {
        candidates.put(manager, definitions);
    }

    public static synchronized boolean publish(MinecraftServer current) {
        ResourceManager manager = current.getResourceManager();
        DefinitionSet loaded = candidates.remove(manager);
        if (published == null) {
            // Create World keeps the preview's data pack resources but opens a new manager.
            // Only the first publication after stop may load directly from the active server.
            candidates.clear();
            if (loaded == null) {
                loaded = DefinitionLoader.load(manager, current.registryAccess());
            }
        } else if (loaded == null) {
            return false;
        }
        server = loaded;
        published = manager;
        return true;
    }

    public static boolean ready(MinecraftServer current) {
        return current.getResourceManager() == published;
    }

    public static synchronized void stop() {
        candidates.clear();
        published = null;
        server = DefinitionSet.EMPTY;
    }
}
