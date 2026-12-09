package io.github.emberbocor.mythbound.core.network;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: a skill slot key was pressed. */

public record UseSkillPayload(PathType path, int slot) implements CustomPacketPayload {
    public static final Type<UseSkillPayload> TYPE = new Type<>(Mythbound.id("use_skill"));
    public static final StreamCodec<ByteBuf, UseSkillPayload> STREAM_CODEC = StreamCodec.composite(
            PathType.STREAM_CODEC, UseSkillPayload::path,
            ByteBufCodecs.VAR_INT, UseSkillPayload::slot,
            UseSkillPayload::new);

    @Override
    public Type<UseSkillPayload> type() {
        return TYPE;
    }
}
