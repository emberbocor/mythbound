package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.Projectiles;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import net.minecraft.util.ExtraCodecs;

/**
 * {@code mythbound:volley}: shoots {@code count} arrows fanned over {@code spread} degrees, using {@code ammo} arrows from
 * the inventory (none needed in creative). Only the middle arrow can be picked up; the others vanish when they land.
 */
public record VolleySkill(int count, float spread, int ammo, float velocity, float damageMultiplier) implements ActiveSkill {
    public static final MapCodec<VolleySkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.intRange(1, 32).optionalFieldOf("count", 5).forGetter(VolleySkill::count),
            Codec.floatRange(0, 180).optionalFieldOf("spread", 30f).forGetter(VolleySkill::spread),
            ExtraCodecs.intRange(0, 64).optionalFieldOf("ammo", 1).forGetter(VolleySkill::ammo),
            Codec.floatRange(0.1f, 10).optionalFieldOf("velocity", 3f).forGetter(VolleySkill::velocity),
            Codec.floatRange(0, 100).optionalFieldOf("damage_multiplier", 1f).forGetter(VolleySkill::damageMultiplier)
    ).apply(instance, VolleySkill::new));

    @Override
    public MapCodec<VolleySkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        return Projectiles.volley(context.player(), this);
    }
}
