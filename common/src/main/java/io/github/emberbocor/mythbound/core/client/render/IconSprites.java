package io.github.emberbocor.mythbound.core.client.render;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.Mythbound;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;

/** The pixel sizes of an icon sprite ({@code <sprite>/<size>} in the GUI atlas) and the one to draw at a shown size. */
final class IconSprites {
    private static final int MAX_SIZE = 256;
    private static final Map<Identifier, int[]> SIZES = new HashMap<>();
    private static final Set<Identifier> WARNED = new HashSet<>();
    @Nullable
    private static TextureAtlasSprite missing;

    private IconSprites() {
    }

    /** A size variant drawn {@code scale} times. */
    record Variant(int size, int scale) {
        Identifier sprite(Identifier base) {
            return base.withSuffix("/" + size);
        }

        int shown() {
            return size * scale;
        }
    }

    /** The variant for {@code shown} screen pixels, or {@code null} (logged once) when the sprite has no size. */
    @Nullable
    static Variant variant(Identifier base, int shown) {
        TextureAtlas atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.GUI);
        if (atlas.missingSprite() != missing) {
            missing = atlas.missingSprite();
            SIZES.clear();
        }
        int[] sizes = SIZES.computeIfAbsent(base, id -> IntStream.rangeClosed(1, MAX_SIZE)
                .filter(size -> atlas.getSprite(id.withSuffix("/" + size)) != missing).toArray());
        if (sizes.length == 0) {
            if (WARNED.add(base)) {
                Mythbound.LOGGER.warn("Icon sprite {} not found (expected {}/<size>.png in the GUI sprites), using a fallback icon", base, base);
            }
            return null;
        }
        return choose(shown, sizes);
    }

    /**
     * The same size; else the largest size that divides the shown size, enlarged by the whole factor; else the largest
     * smaller size at its own size; else the smallest size. Never a fractional scale. {@code sizes} ascending.
     */
    static Variant choose(int shown, int[] sizes) {
        for (int i = sizes.length - 1; i >= 0; i--) {
            if (shown % sizes[i] == 0) {
                return new Variant(sizes[i], shown / sizes[i]);
            }
        }
        for (int i = sizes.length - 1; i >= 0; i--) {
            if (sizes[i] <= shown) {
                return new Variant(sizes[i], 1);
            }
        }
        return new Variant(sizes[0], 1);
    }
}
