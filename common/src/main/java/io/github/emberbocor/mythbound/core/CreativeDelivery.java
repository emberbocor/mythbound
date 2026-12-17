package io.github.emberbocor.mythbound.core;

import java.util.Optional;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** One storage value. An undecodable tag still owns the delivery and reserves its slot. */
public final class CreativeDelivery {
    public static final CreativeDelivery EMPTY = new CreativeDelivery(null, ItemStack.EMPTY);
    public static final Codec<CreativeDelivery> CODEC = new Codec<>() {
        @Override
        public <T> DataResult<Pair<CreativeDelivery, T>> decode(DynamicOps<T> ops, T input) {
            Tag raw = input instanceof Tag tag ? tag.copy() : ops.convertTo(NbtOps.INSTANCE, input);
            return DataResult.success(Pair.of(read(nbtOps(ops), raw), ops.empty()));
        }

        @Override
        public <T> DataResult<T> encode(CreativeDelivery value, DynamicOps<T> ops, T prefix) {
            if (value.raw == null) {
                return DataResult.success(prefix);
            }
            // Use the destination registry context so NBT lists and primitive arrays keep their types.
            return Codec.PASSTHROUGH.encode(new Dynamic<>(nbtOps(ops), value.raw.copy()), ops, prefix);
        }
    };

    private final @Nullable Tag raw;
    private final ItemStack stack;

    private CreativeDelivery(@Nullable Tag raw, ItemStack stack) {
        this.raw = raw;
        this.stack = stack;
    }

    private static DynamicOps<Tag> nbtOps(DynamicOps<?> ops) {
        return ops instanceof RegistryOps<?> registry ? registry.withParent(NbtOps.INSTANCE) : NbtOps.INSTANCE;
    }

    private static CreativeDelivery read(DynamicOps<Tag> ops, Tag raw) {
        try {
            ItemStack item = ItemStack.CODEC.parse(ops, raw.copy()).getOrThrow();
            // A codec can silently default a bad count or ignore an unknown field.
            if (!item.isEmpty() && ItemStack.validateStrict(item).isSuccess()
                    && raw.equals(ItemStack.CODEC.encodeStart(ops, item).getOrThrow())) {
                return new CreativeDelivery(raw, item);
            }
        } catch (RuntimeException unavailable) {
            // A provider may throw instead of returning a DataResult error. Retry on the next load.
        }
        return new CreativeDelivery(raw, ItemStack.EMPTY);
    }

    /** Verify the durable representation before accepting ownership from the client. */
    static Optional<CreativeDelivery> prepare(HolderLookup.Provider registries, ItemStack stack) {
        if (stack.isEmpty()) {
            return Optional.of(EMPTY);
        }
        try {
            DynamicOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
            Tag raw = ItemStack.CODEC.encodeStart(ops, stack.copy()).getOrThrow().copy();
            CreativeDelivery value = read(ops, raw);
            if (ItemStack.matches(stack, value.stack)) {
                return Optional.of(value);
            }
        } catch (RuntimeException unavailable) {
            // The existing owner keeps the item if no lossless snapshot is available.
        }
        return Optional.empty();
    }

    boolean isEmpty() {
        return raw == null;
    }

    boolean sameValue(CreativeDelivery other) {
        return java.util.Objects.equals(raw, other.raw);
    }

    CreativeDelivery copy() {
        return raw == null ? EMPTY : new CreativeDelivery(raw.copy(), stack.copy());
    }

    ItemStack ready() {
        return stack;
    }
}
