package io.github.emberbocor.mythbound.core.client.appearance;

import io.github.emberbocor.mythbound.core.client.render.appearance.EmissionMask;
import io.github.emberbocor.mythbound.core.client.render.appearance.WingMotion;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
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

    private volatile long generation;
    private volatile Map<Optional<String>, Selection> draconian = Map.of();

    private OriginAppearances() {
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        Map<Optional<String>, Selection> next = new HashMap<>();
        try (var reader = new JsonReader(manager.openAsReader(FILE))) {
            reader.setStrictness(Strictness.STRICT);
            JsonObject json = JSON.fromJson(reader, JsonObject.class);
            if (json == null || reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IllegalArgumentException("Expected a single JSON object");
            }
            var definition = OriginAppearance.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            Map<Identifier, Boolean> textures = new HashMap<>();
            load(manager, textures, next, definition, Optional.empty(), definition.base());
            definition.evolutions().forEach((key, form) -> {
                if (key.equals("infernal") || key.equals("voidscale")) {
                    load(manager, textures, next, definition, Optional.of(key), form);
                }
            });
        } catch (IOException | RuntimeException e) {
            next.clear();
            Mythbound.LOGGER.warn("Could not load {} for {}: {}", FILE, OriginAppearance.Model.ID, e.getMessage());
        }
        draconian = Map.copyOf(next);
        generation++;
        WingMotion.clear();
    }

    private static void load(ResourceManager manager, Map<Identifier, Boolean> textures,
                             Map<Optional<String>, Selection> next, OriginAppearance definition,
                             Optional<String> key, OriginAppearance.Form form) {
        var horns = Optional.of(form.horns().texture()).filter(id -> textures.computeIfAbsent(id, t -> readable(manager, t)));
        var wings = key.flatMap(ignored -> form.wings()).map(OriginAppearance.Part::texture)
                .filter(id -> textures.computeIfAbsent(id, t -> readable(manager, t)));
        if (horns.isPresent() || wings.isPresent()) {
            boolean fire = key.filter("infernal"::equals).isPresent();
            var hornMask = key.flatMap(ignored -> horns).flatMap(id -> form.horns().emissive())
                    .flatMap(id -> mask(manager, id, fire, true));
            var wingMask = wings.flatMap(id -> form.wings()).flatMap(OriginAppearance.Part::emissive)
                    .flatMap(id -> mask(manager, id, fire, false));
            next.put(key, new Selection(definition.model(), key, horns, wings, hornMask, wingMask));
        }
    }

    private static Optional<EmissionMask> mask(ResourceManager manager, Identifier id, boolean fire, boolean horn) {
        try (var stream = manager.open(id); var image = NativeImage.read(stream)) {
            return Optional.of(new EmissionMask(fire, horn, image.getWidth(), image.getHeight(), image.getPixels()));
        } catch (IOException | RuntimeException e) {
            Mythbound.LOGGER.warn("Could not load appearance mask {}: {}", id, e.getMessage());
            return Optional.empty();
        }
    }

    private static boolean readable(ResourceManager manager, Identifier texture) {
        try (var stream = manager.open(texture); var image = NativeImage.read(stream)) {
            return image.getWidth() > 0 && image.getHeight() > 0;
        } catch (IOException | RuntimeException e) {
            Mythbound.LOGGER.warn("Could not load appearance texture {}: {}", texture, e.getMessage());
            return false;
        }
    }

    public record Selection(OriginAppearance.Model model, Optional<String> evolution,
                            Optional<Identifier> horns, Optional<Identifier> wings,
                            Optional<EmissionMask> hornMask, Optional<EmissionMask> wingMask) {
    }

    /** Changes on reload, even if the same logical forms remain available. */
    public long generation() {
        return generation;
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
        return Optional.ofNullable(draconian.get(key));
    }
}
