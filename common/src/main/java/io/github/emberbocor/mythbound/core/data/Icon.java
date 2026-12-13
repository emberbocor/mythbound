package io.github.emberbocor.mythbound.core.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.Identifier;

/**
 * The icon of a node, origin or class: an item ({@code "minecraft:book"}) or a GUI sprite of several pixel sizes
 * ({@code {"sprite": "mythbound:icon/ref_fire_breath"}}, drawn from {@code <sprite>/<size>}).
 */
public record Icon(Identifier id, boolean sprite) {
    public static final Icon BOOK = item(Identifier.withDefaultNamespace("book"));
    private static final Codec<Identifier> SPRITE = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("sprite").forGetter(id -> id)
    ).apply(instance, id -> id));
    public static final Codec<Icon> CODEC = Codec.either(Identifier.CODEC, SPRITE).xmap(
            either -> either.map(Icon::item, Icon::sprite),
            icon -> icon.sprite() ? Either.right(icon.id()) : Either.left(icon.id()));

    public static Icon item(Identifier id) {
        return new Icon(id, false);
    }

    public static Icon sprite(Identifier id) {
        return new Icon(id, true);
    }
}
