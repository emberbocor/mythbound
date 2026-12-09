package io.github.emberbocor.mythbound;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.resources.Identifier;

public final class Mythbound {
    public static final String MODID = "mythbound";
    public static final Logger LOGGER = LogUtils.getLogger();

    private Mythbound() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
