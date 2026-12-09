package io.github.emberbocor.mythbound.core.data;

import java.util.List;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;

/**
 * Ids and tags (prefixed with {@code #}) of a registry, written as one string or a list. Resolved when matched, so
 * unknown entries never break loading. Empty matches everything in {@link #matches}, nothing in {@link #matchesAny}.
 */
public record IdOrTagList<T>(ResourceKey<? extends Registry<T>> registry, List<String> entries) {
    public static <T> Codec<IdOrTagList<T>> codec(ResourceKey<? extends Registry<T>> registry) {
        Codec<String> entry = Codec.STRING.validate(IdOrTagList::validate);
        return Codec.either(entry, entry.listOf()).xmap(
                either -> new IdOrTagList<>(registry, either.map(List::of, List::copyOf)),
                list -> Either.right(list.entries()));
    }

    public static <T> IdOrTagList<T> any(ResourceKey<? extends Registry<T>> registry) {
        return new IdOrTagList<>(registry, List.of());
    }

    public static <T> IdOrTagList<T> none(ResourceKey<? extends Registry<T>> registry) {
        return any(registry);
    }

    public boolean matches(Holder<T> holder) {
        return entries.isEmpty() || matchesAny(holder);
    }

    public boolean matchesAny(Holder<T> holder) {
        for (String entry : entries) {
            if (entry.startsWith("#")) {
                if (holder.is(TagKey.create(registry, Identifier.parse(entry.substring(1))))) {
                    return true;
                }
            } else if (holder.is(Identifier.parse(entry))) {
                return true;
            }
        }
        return false;
    }

    private static DataResult<String> validate(String value) {
        String id = value.startsWith("#") ? value.substring(1) : value;
        return Identifier.tryParse(id) == null ? DataResult.error(() -> "Not an id or #tag: '" + value + "'") : DataResult.success(value);
    }
}
