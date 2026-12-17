package io.github.emberbocor.mythbound.core.network;

import io.github.emberbocor.mythbound.Mythbound;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/** Menu indices describe a gesture, never client-supplied slot writes. */
public record CreativeArmorRequest(long id, long token, Action action, int source, int button,
                                   long targets, int selection, ItemStack cursor) implements CustomPacketPayload {
    public enum Action { PICKUP, SWAP, SHIFT, SHIFT_ALL, DRAG, TOUCH, COMMIT, ACK, CANCEL }

    public static final Type<CreativeArmorRequest> TYPE = new Type<>(Mythbound.id("creative_armor_request"));
    private static final StreamCodec<RegistryFriendlyByteBuf, ItemStack> STACK =
            ItemStack.validatedStreamCodec(ItemStack.OPTIONAL_UNTRUSTED_STREAM_CODEC);
    public static final StreamCodec<RegistryFriendlyByteBuf, CreativeArmorRequest> STREAM_CODEC = StreamCodec.of(
            (buf, request) -> {
                buf.writeLong(request.id);
                buf.writeLong(request.token);
                buf.writeEnum(request.action);
                buf.writeByte(request.source);
                buf.writeByte(request.button);
                buf.writeLong(request.targets);
                buf.writeInt(request.selection);
                STACK.encode(buf, request.cursor);
            }, buf -> new CreativeArmorRequest(buf.readLong(), buf.readLong(), buf.readEnum(Action.class),
                    buf.readByte(), buf.readByte(), buf.readLong(), buf.readInt(), STACK.decode(buf)));

    public static CreativeArmorRequest control(long id, long token, Action action) {
        return new CreativeArmorRequest(id, token, action, 0, 0, 0, -1, ItemStack.EMPTY);
    }

    @Override
    public Type<CreativeArmorRequest> type() {
        return TYPE;
    }
}
