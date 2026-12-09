package io.github.emberbocor.mythbound.core.resource;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.ResourceEvent;
import io.github.emberbocor.mythbound.core.api.ResourceTrigger;

/**
 * {@code mythbound:deal_damage} and {@code mythbound:take_damage}: {@code amount} per hit plus {@code per_damage}
 * per point of damage.
 */
public record DamageTrigger(ResourceEvent.Kind kind, float amount, float perDamage) implements ResourceTrigger {
    public static final MapCodec<DamageTrigger> DEAL = codec(ResourceEvent.Kind.DEAL_DAMAGE);
    public static final MapCodec<DamageTrigger> TAKE = codec(ResourceEvent.Kind.TAKE_DAMAGE);

    private static MapCodec<DamageTrigger> codec(ResourceEvent.Kind kind) {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.FLOAT.optionalFieldOf("amount", 0f).forGetter(DamageTrigger::amount),
                Codec.FLOAT.optionalFieldOf("per_damage", 0f).forGetter(DamageTrigger::perDamage)
        ).apply(instance, (amount, perDamage) -> new DamageTrigger(kind, amount, perDamage)));
    }

    @Override
    public MapCodec<DamageTrigger> codec() {
        return kind == ResourceEvent.Kind.DEAL_DAMAGE ? DEAL : TAKE;
    }

    @Override
    public float gain(ResourceEvent event) {
        return event.kind() == kind ? amount + perDamage * event.amount() : 0;
    }
}
