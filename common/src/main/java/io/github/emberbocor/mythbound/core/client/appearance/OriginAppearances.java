package io.github.emberbocor.mythbound.core.client.appearance;

import java.io.IOException;
import java.util.Optional;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.JsonOps;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterData;
import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.data.DefinitionSet;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

/** Client resources only. Validate only textures used by the current renderer, once per reload. */
public final class OriginAppearances implements ResourceManagerReloadListener {
    public static final Identifier ID = Mythbound.id("origin_appearances");
    public static final OriginAppearances INSTANCE = new OriginAppearances();
    private static final Identifier FILE = Mythbound.id("appearance/draconian.json");
    private static final Gson JSON = new Gson();

    private record Loaded(OriginAppearance definition, boolean baseAvailable) {
    }

    private volatile Optional<Loaded> draconian = Optional.empty();

    private OriginAppearances() {
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        Optional<Loaded> next = Optional.empty();
        try (var reader = new JsonReader(manager.openAsReader(FILE))) {
            reader.setStrictness(Strictness.STRICT);
            JsonObject json = JSON.fromJson(reader, JsonObject.class);
            if (json == null || reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IllegalArgumentException("Expected a single JSON object");
            }
            var definition = OriginAppearance.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            next = Optional.of(new Loaded(definition, readable(manager, definition.base().horns().texture())));
        } catch (IOException | RuntimeException e) {
            Mythbound.LOGGER.warn("Could not load {} for {}: {}", FILE, OriginAppearance.Model.ID, e.getMessage());
        }
        draconian = next;
    }

    private static boolean readable(ResourceManager manager, Identifier texture) {
        try (var stream = manager.open(texture); var image = NativeImage.read(stream)) {
            return image.getWidth() > 0 && image.getHeight() > 0;
        } catch (IOException | RuntimeException e) {
            Mythbound.LOGGER.warn("Could not load base horns {}: {}", texture, e.getMessage());
            return false;
        }
    }

    public record Selection(OriginAppearance.Model model, OriginAppearance.Form form, boolean base) {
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
        return draconian.flatMap(loaded -> {
            OriginAppearance appearance = loaded.definition();
            if (key.isEmpty()) {
                return loaded.baseAvailable() ? Optional.of(new Selection(appearance.model(), appearance.base(), true))
                        : Optional.empty();
            }
            return key.map(appearance.evolutions()::get).map(form -> new Selection(appearance.model(), form, false));
        });
    }
}
