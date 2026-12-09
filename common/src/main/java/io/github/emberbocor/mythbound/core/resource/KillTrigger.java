package io.github.emberbocor.mythbound.core.resource;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.ResourceEvent;
import io.github.emberbocor.mythbound.core.api.ResourceTrigger;

/** {@code mythbound:kill}: {@code amount} per kill. */
public record KillTrigger(float amount) implements ResourceTrigger {
    public static final MapCodec<KillTrigger> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.FLOAT.fieldOf("amount").forGetter(KillTrigger::amount)
    ).apply(instance, KillTrigger::new));

    @Override
    public MapCodec<KillTrigger> codec() {
        return CODEC;
    }

    @Override
    public float gain(ResourceEvent event) {
        return event.kind() == ResourceEvent.Kind.KILL ? amount : 0;
    }
}
