package io.github.emberbocor.mythbound.core.ability;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.SpectralWeapons;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import io.github.emberbocor.mythbound.core.api.SummonCredit;
import io.github.emberbocor.mythbound.core.data.ParticleSpec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

/**
 * {@code mythbound:spectral_weapon}: summons one floating {@code item} that circles the player for {@code duration}
 * ticks; at most {@code max} at a time, each with its own time, and using it with the limit reached replaces the oldest.
 * Every {@code attack_interval} ticks it strikes, within {@code range}, the mob the player hit last, or else a mob that is
 * after the player: {@code damage} as skill damage plus {@code on_hit}. It is a display entity: it cannot be hit and
 * drops nothing. Its kills give the owner kill XP of the skill's path times {@code kill_xp_multiplier}.
 */
public record SpectralWeaponSkill(Identifier item, int duration, int max, float damage, int attackInterval, double range, double killXpMultiplier,
                                  List<AbilityAction> onHit, List<ParticleSpec> particles) implements ActiveSkill {
    public static final MapCodec<SpectralWeaponSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.optionalFieldOf("item", Identifier.withDefaultNamespace("iron_sword")).forGetter(SpectralWeaponSkill::item),
            ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(SpectralWeaponSkill::duration),
            ExtraCodecs.intRange(1, 8).optionalFieldOf("max", 3).forGetter(SpectralWeaponSkill::max),
            Codec.floatRange(0, 1000).optionalFieldOf("damage", 4f).forGetter(SpectralWeaponSkill::damage),
            ExtraCodecs.intRange(5, 200).optionalFieldOf("attack_interval", 20).forGetter(SpectralWeaponSkill::attackInterval),
            Codec.doubleRange(1, 32).optionalFieldOf("range", 8.0).forGetter(SpectralWeaponSkill::range),
            SummonCredit.KILL_XP_MULTIPLIER.forGetter(SpectralWeaponSkill::killXpMultiplier),
            AbilityActions.LIST.optionalFieldOf("on_hit", List.of()).forGetter(SpectralWeaponSkill::onHit),
            ParticleSpec.CODEC.listOf().optionalFieldOf("particles", List.of()).forGetter(SpectralWeaponSkill::particles)
    ).apply(instance, SpectralWeaponSkill::new));

    @Override
    public MapCodec<SpectralWeaponSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        return SpectralWeapons.summon(context.player(), context.path(), this);
    }
}
