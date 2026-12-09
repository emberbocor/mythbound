package io.github.emberbocor.mythbound.core.data;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** The server config values the client needs. */
public record ServerSettings(int originSlots, int classSlots, int originMaxLevel, int classMaxLevel,
                             boolean changeOriginItem, boolean changeClassItem, boolean respecItem, float costMultiplier) {
    public static final ServerSettings DEFAULT = new ServerSettings(3, 2, 50, 50, true, true, true, 1.0F);
    public static final StreamCodec<ByteBuf, ServerSettings> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ServerSettings::originSlots,
            ByteBufCodecs.VAR_INT, ServerSettings::classSlots,
            ByteBufCodecs.VAR_INT, ServerSettings::originMaxLevel,
            ByteBufCodecs.VAR_INT, ServerSettings::classMaxLevel,
            ByteBufCodecs.BOOL, ServerSettings::changeOriginItem,
            ByteBufCodecs.BOOL, ServerSettings::changeClassItem,
            ByteBufCodecs.BOOL, ServerSettings::respecItem,
            ByteBufCodecs.FLOAT, ServerSettings::costMultiplier,
            ServerSettings::new);

    public int slots(PathType path) {
        return path == PathType.ORIGIN ? originSlots : classSlots;
    }

    public int maxLevel(PathType path) {
        return path == PathType.ORIGIN ? originMaxLevel : classMaxLevel;
    }
}
