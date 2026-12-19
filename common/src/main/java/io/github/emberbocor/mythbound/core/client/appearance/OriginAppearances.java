package io.github.emberbocor.mythbound.core.client.appearance;

import java.io.IOException;
import java.util.Optional;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.mojang.serialization.JsonOps;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterData;
import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.data.DefinitionSet;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

/** Client resources only. Textures are references, never opened by the definition loader. */
public final class OriginAppearances implements ResourceManagerReloadListener {
    public static final Identifier ID = Mythbound.id("origin_appearances");
    public static final OriginAppearances INSTANCE = new OriginAppearances();
    private static final Identifier FILE = Mythbound.id("appearance/draconian.json");
    private static final Gson JSON = new Gson();

    private volatile Optional<OriginAppearance> draconian = Optional.empty();

    private OriginAppearances() {
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        Optional<OriginAppearance> next = Optional.empty();
        try (var reader = new JsonReader(manager.openAsReader(FILE))) {
            reader.setStrictness(Strictness.STRICT);
            JsonObject json = JSON.fromJson(reader, JsonObject.class);
            if (json == null || reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IllegalArgumentException("Expected a single JSON object");
            }
            next = Optional.of(OriginAppearance.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        } catch (IOException | RuntimeException e) {
            Mythbound.LOGGER.warn("Could not load {} for {}: {}", FILE, OriginAppearance.Model.ID, e.getMessage());
        }
        draconian = next;
    }

    public record Selection(OriginAppearance.Model model, OriginAppearance.Form form) {
    }

    public Optional<Selection> select(CharacterData character, DefinitionSet definitions) {
        var origin = character.path(PathType.ORIGIN);
        if (!character.created() || origin.id().filter(OriginAppearance.Model.ID::equals).isEmpty()) {
            return Optional.empty();
        }
        var tree = definitions.tree(definitions.path(PathType.ORIGIN, origin.id()));
        if (tree == null) {
            return Optional.empty();
        }
        return select(origin.id().orElseThrow(), CharacterLogic.formKey(tree, origin));
    }

    public Optional<Selection> select(Identifier origin, Optional<String> key) {
        if (!OriginAppearance.Model.ID.equals(origin)) {
            return Optional.empty();
        }
        return draconian.flatMap(appearance -> key.isEmpty()
                ? Optional.of(new Selection(appearance.model(), appearance.base()))
                : key.map(appearance.evolutions()::get).map(form -> new Selection(appearance.model(), form)));
    }
}
