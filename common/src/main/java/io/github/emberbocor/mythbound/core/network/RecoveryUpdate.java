package io.github.emberbocor.mythbound.core.network;

import java.util.List;
import java.util.stream.IntStream;

import io.github.emberbocor.mythbound.Mythbound;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/** InventoryMenu bits 5 through 44. PREPARE and DONE carry the old and new values in menu order. */
public record RecoveryUpdate(long token, Phase phase, long mask, List<ItemStack> slots) implements CustomPacketPayload {
    public enum Phase { PREPARE, DONE, CANCEL }

    public static final Type<RecoveryUpdate> TYPE = new Type<>(Mythbound.id("recovery_update"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RecoveryUpdate> STREAM_CODEC = StreamCodec.of(
            (buf, update) -> {
                buf.writeLong(update.token);
                buf.writeEnum(update.phase);
                buf.writeLong(update.mask);
                for (ItemStack stack : update.slots) {
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack);
                }
            }, buf -> {
                long token = buf.readLong();
                Phase phase = buf.readEnum(Phase.class);
                long mask = buf.readLong();
                if ((mask & ~((1L << 45) - (1L << 5))) != 0) {
                    throw new IllegalArgumentException("Invalid recovery slot mask");
                }
                int size = phase == Phase.CANCEL ? 0 : Long.bitCount(mask);
                return new RecoveryUpdate(token, phase, mask, IntStream.range(0, size)
                        .mapToObj(i -> ItemStack.OPTIONAL_STREAM_CODEC.decode(buf)).toList());
            });

    @Override
    public Type<RecoveryUpdate> type() {
        return TYPE;
    }
}
