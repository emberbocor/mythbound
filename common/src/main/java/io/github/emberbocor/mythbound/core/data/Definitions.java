package io.github.emberbocor.mythbound.core.data;

/** The definitions loaded on the server (logical server side). */
public final class Definitions {
    private static volatile DefinitionSet server = DefinitionSet.EMPTY;

    private Definitions() {
    }

    public static DefinitionSet server() {
        return server;
    }

    static void setServer(DefinitionSet definitions) {
        server = definitions;
    }
}
