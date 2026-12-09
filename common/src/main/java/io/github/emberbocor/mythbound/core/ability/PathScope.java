package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;

import io.github.emberbocor.mythbound.core.api.PathType;
import net.minecraft.util.StringRepresentable;

/** Which path a passive affects: {@code origin}, {@code class} or {@code both}. */
public enum PathScope implements StringRepresentable {
    ORIGIN("origin"), CLASS("class"), BOTH("both");

    public static final Codec<PathScope> CODEC = StringRepresentable.fromEnum(PathScope::values);

    private final String name;

    PathScope(String name) {
        this.name = name;
    }

    public boolean includes(PathType path) {
        return this == BOTH || (this == ORIGIN) == (path == PathType.ORIGIN);
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
