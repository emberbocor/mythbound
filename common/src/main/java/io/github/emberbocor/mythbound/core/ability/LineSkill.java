package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.Lines;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import io.github.emberbocor.mythbound.core.data.ParticleSpec;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

/**
 * {@code mythbound:line}: a row that runs along the ground where the player looks, one block every {@code interval}
 * ticks up to {@code length} blocks. Entities within {@code width} of each step that match {@code targets} get
 * {@code actions} once. {@code block} rises from the ground at every step as a display (never a real block) for
 * {@code display_time} ticks.
 */
public record LineSkill(int length, double width, int interval, TargetFilter targets, List<AbilityAction> actions,
                        Optional<Identifier> block, int displayTime, List<ParticleSpec> particles) implements ActiveSkill {
    public static final MapCodec<LineSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.intRange(1, 48).optionalFieldOf("length", 8).forGetter(LineSkill::length),
            Codec.doubleRange(0.2, 8).optionalFieldOf("width", 1.0).forGetter(LineSkill::width),
            ExtraCodecs.intRange(1, 20).optionalFieldOf("interval", 1).forGetter(LineSkill::interval),
            TargetFilter.CODEC.optionalFieldOf("targets", TargetFilter.ENEMIES).forGetter(LineSkill::targets),
            AbilityActions.LIST.fieldOf("actions").forGetter(LineSkill::actions),
            Identifier.CODEC.optionalFieldOf("block").forGetter(LineSkill::block),
            ExtraCodecs.intRange(1, 200).optionalFieldOf("display_time", 30).forGetter(LineSkill::displayTime),
            ParticleSpec.CODEC.listOf().optionalFieldOf("particles", List.of()).forGetter(LineSkill::particles)
    ).apply(instance, LineSkill::new));

    @Override
    public MapCodec<LineSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        if (Aim.forward(context.player()).lengthSqr() == 0) {
            return false;
        }
        Lines.start(context.player(), context.path(), this);
        return true;
    }
}
