package io.github.emberbocor.mythbound.core.network;

import java.util.List;

import io.github.emberbocor.mythbound.Mythbound;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/** READY carries the authoritative preimage. DONE carries only the committed delta. */
public record CreativeArmorResult(long id, long token, Phase phase, long mask,
                                  List<ItemStack> slots, ItemStack cursor) implements CustomPacketPayload {
    public static final long PLAYER_SLOTS = (1L << 46) - (1L << 5);
    public enum Phase { READY, DONE, STOP }

    public static final Type<CreativeArmorResult> TYPE = new Type<>(Mythbound.id("creative_armor_result"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CreativeArmorResult> STREAM_CODEC = StreamCodec.of(
            (buf, result) -> {
                buf.writeLong(result.id);
                buf.writeLong(result.token);
                buf.writeEnum(result.phase);
                buf.writeLong(result.mask);
                for (ItemStack stack : result.slots) {
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack);
                }
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, result.cursor);
            }, buf -> {
                long id = buf.readLong();
                long token = buf.readLong();
                Phase phase = buf.readEnum(Phase.class);
                long mask = buf.readLong();
                if ((mask & ~PLAYER_SLOTS) != 0) {
                    throw new IllegalArgumentException("Invalid Creative slot mask");
                }
                List<ItemStack> slots = java.util.stream.IntStream.range(0, Long.bitCount(mask))
                        .mapToObj(i -> ItemStack.OPTIONAL_STREAM_CODEC.decode(buf)).toList();
                return new CreativeArmorResult(id, token, phase, mask, slots, ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
            });

    @Override
    public Type<CreativeArmorResult> type() {
        return TYPE;
    }
}
