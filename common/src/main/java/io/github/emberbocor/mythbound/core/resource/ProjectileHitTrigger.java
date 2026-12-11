package io.github.emberbocor.mythbound.core.resource;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.ResourceEvent;
import io.github.emberbocor.mythbound.core.api.ResourceTrigger;
import net.minecraft.util.ExtraCodecs;

/**
 * {@code mythbound:projectile_hit}: {@code amount} when a projectile of the player hits a living entity, plus
 * {@code streak_bonus} for every earlier hit in an unbroken streak (up to {@code max_streak}). A streak continues while
 * hits follow each other within 10 seconds and no arrow lands without hitting.
 */
public record ProjectileHitTrigger(float amount, float streakBonus, int maxStreak) implements ResourceTrigger {
    public static final MapCodec<ProjectileHitTrigger> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.FLOAT.optionalFieldOf("amount", 0f).forGetter(ProjectileHitTrigger::amount),
            Codec.FLOAT.optionalFieldOf("streak_bonus", 0f).forGetter(ProjectileHitTrigger::streakBonus),
            ExtraCodecs.intRange(0, 100).optionalFieldOf("max_streak", 5).forGetter(ProjectileHitTrigger::maxStreak)
    ).apply(instance, ProjectileHitTrigger::new));

    @Override
    public MapCodec<ProjectileHitTrigger> codec() {
        return CODEC;
    }

    @Override
    public float gain(ResourceEvent event) {
        return event.kind() == ResourceEvent.Kind.PROJECTILE_HIT ? amount + streakBonus * Math.min(maxStreak, event.amount() - 1) : 0;
    }
}
