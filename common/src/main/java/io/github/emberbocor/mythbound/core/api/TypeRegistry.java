package io.github.emberbocor.mythbound.core.api;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;

import io.github.emberbocor.mythbound.Mythbound;
import net.minecraft.resources.Identifier;

/**
 * Types registered by code and chosen in JSON by id. A type id without a namespace that is not found in
 * {@code minecraft} falls back to {@code mythbound}, so {@code "dash"} and {@code "mythbound:dash"} are the same.
 */
public final class TypeRegistry<T> {
    private final String name;
    private final String typeKey;
    private final Function<T, MapCodec<? extends T>> codecOf;
    private final Map<Identifier, MapCodec<? extends T>> byId = new LinkedHashMap<>();
    private final Map<MapCodec<? extends T>, Identifier> ids = new IdentityHashMap<>();
    private final Map<Identifier, String> removed = new HashMap<>();
    private final Codec<Identifier> typeIdCodec = Identifier.CODEC.comapFlatMap(this::resolve, Function.identity());
    private final MapCodec<T> mapCodec;
    private final Codec<T> codec;
    private final Codec<T> codecWithShorthand;

    public TypeRegistry(String name, String typeKey, Function<T, MapCodec<? extends T>> codecOf) {
        this.name = name;
        this.typeKey = typeKey;
        this.codecOf = codecOf;
        this.mapCodec = this.typeIdCodec.dispatchMap(typeKey, this::idOf, byId::get);
        this.codec = this.mapCodec.codec();
        this.codecWithShorthand = Codec.either(this.typeIdCodec, this.codec).comapFlatMap(
                either -> either.map(this::decodeEmpty, DataResult::success), Either::right);
    }

    public synchronized void register(Identifier id, MapCodec<? extends T> typeCodec) {
        if (byId.containsKey(id)) {
            throw new IllegalArgumentException("Duplicate " + name + " type " + id);
        }
        byId.put(id, typeCodec);
        ids.put(typeCodec, id);
    }

    /** A type id that no longer exists: data using it fails with {@code hint} in the error. */
    public synchronized void removed(Identifier id, String hint) {
        removed.put(id, hint);
    }

    public Set<Identifier> ids() {
        return byId.keySet();
    }

    public String typeKey() {
        return typeKey;
    }

    /** Dispatch on the type key, other fields in the same object. */
    public MapCodec<T> mapCodec() {
        return mapCodec;
    }

    public Codec<T> codec() {
        return codec;
    }

    /** As {@link #codec()}, but a type without fields may also be written as its id string. */
    public Codec<T> codecWithShorthand() {
        return codecWithShorthand;
    }

    private DataResult<Identifier> resolve(Identifier id) {
        if (byId.containsKey(id)) {
            return DataResult.success(id);
        }
        Identifier fallback = Mythbound.id(id.getPath());
        if (id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE) && byId.containsKey(fallback)) {
            return DataResult.success(fallback);
        }
        String hint = removed.getOrDefault(id, removed.get(fallback));
        if (hint != null) {
            return DataResult.error(() -> name + " type '" + id + "' was removed: " + hint);
        }
        return DataResult.error(() -> "Unknown " + name + " type '" + id + "', known: " + byId.keySet());
    }

    private Identifier idOf(T value) {
        Identifier id = ids.get(codecOf.apply(value));
        if (id == null) {
            throw new IllegalStateException("Unregistered " + name + " type " + value.getClass().getName());
        }
        return id;
    }

    private DataResult<T> decodeEmpty(Identifier id) {
        return byId.get(id).codec().parse(JsonOps.INSTANCE, new JsonObject()).map(Function.<T>identity())
                .mapError(error -> name + " type '" + id + "' needs fields: " + error);
    }
}
