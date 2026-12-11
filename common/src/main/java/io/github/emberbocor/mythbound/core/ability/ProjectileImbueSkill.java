package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.Projectiles;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityConditions;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import io.github.emberbocor.mythbound.core.data.ParticleSpec;
import java.util.List;
import java.util.Optional;
import net.minecraft.util.ExtraCodecs;

/**
 * {@code mythbound:projectile_imbue}: the next {@code shots} arrows the player shoots within {@code duration} ticks
 * deal {@code damage_multiplier} times their damage (only while {@code condition} holds for the victim, if given),
 * pierce up to {@code pierce} entities and run {@code on_hit} actions on every entity they hit. {@code trail}
 * particles follow the arrow.
 */
public record ProjectileImbueSkill(int shots, int duration, float damageMultiplier, Optional<AbilityCondition> condition, int pierce,
                                   List<AbilityAction> onHit, List<ParticleSpec> trail) implements ActiveSkill {
    public static final MapCodec<ProjectileImbueSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.intRange(1, 64).optionalFieldOf("shots", 1).forGetter(ProjectileImbueSkill::shots),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("duration", 200).forGetter(ProjectileImbueSkill::duration),
            Codec.floatRange(0, 100).optionalFieldOf("damage_multiplier", 1f).forGetter(ProjectileImbueSkill::damageMultiplier),
            AbilityConditions.CODEC.optionalFieldOf("condition").forGetter(ProjectileImbueSkill::condition),
            ExtraCodecs.intRange(0, 32).optionalFieldOf("pierce", 0).forGetter(ProjectileImbueSkill::pierce),
            AbilityActions.LIST.optionalFieldOf("on_hit", List.of()).forGetter(ProjectileImbueSkill::onHit),
            ParticleSpec.CODEC.listOf().optionalFieldOf("trail", List.of()).forGetter(ProjectileImbueSkill::trail)
    ).apply(instance, ProjectileImbueSkill::new));

    @Override
    public MapCodec<ProjectileImbueSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        Projectiles.imbue(context.player(), context.path(), this);
        return true;
    }
}
