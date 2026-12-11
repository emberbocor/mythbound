package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.Beams;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import io.github.emberbocor.mythbound.core.data.ParticleSpec;
import java.util.List;
import net.minecraft.util.ExtraCodecs;

/**
 * {@code mythbound:beam}: a beam from the player's eyes that follows where they look for {@code duration} ticks, up to
 * {@code range} blocks or the first block. Every {@code interval} ticks {@code actions} run on each entity within
 * {@code width} of the beam that matches {@code targets}, the nearest {@code max_targets} only when it is above 0;
 * {@code particles} draw the beam.
 */
public record BeamSkill(double range, int duration, int interval, double width, TargetFilter targets, List<AbilityAction> actions,
                        List<ParticleSpec> particles, int maxTargets) implements ActiveSkill {
    public static final MapCodec<BeamSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(1, 64).optionalFieldOf("range", 16.0).forGetter(BeamSkill::range),
            ExtraCodecs.intRange(1, 400).optionalFieldOf("duration", 60).forGetter(BeamSkill::duration),
            ExtraCodecs.intRange(1, 100).optionalFieldOf("interval", 10).forGetter(BeamSkill::interval),
            Codec.doubleRange(0.1, 4).optionalFieldOf("width", 0.6).forGetter(BeamSkill::width),
            TargetFilter.CODEC.optionalFieldOf("targets", TargetFilter.ENEMIES).forGetter(BeamSkill::targets),
            AbilityActions.LIST.fieldOf("actions").forGetter(BeamSkill::actions),
            ParticleSpec.CODEC.listOf().optionalFieldOf("particles", List.of()).forGetter(BeamSkill::particles),
            ExtraCodecs.intRange(0, 64).optionalFieldOf("max_targets", 0).forGetter(BeamSkill::maxTargets)
    ).apply(instance, BeamSkill::new));

    @Override
    public MapCodec<BeamSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        Beams.start(context.player(), context.path(), this);
        return true;
    }
}
