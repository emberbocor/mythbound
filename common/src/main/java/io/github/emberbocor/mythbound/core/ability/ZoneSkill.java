package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.Zones;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import io.github.emberbocor.mythbound.core.data.ParticleSpec;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

/**
 * {@code mythbound:zone}: an area of {@code radius} at the player's position that lasts {@code duration} ticks and runs
 * {@code actions} on matching entities every {@code interval} ticks. {@code marker} shows an item (for example a banner)
 * in the middle as a display entity that cannot be taken; {@code particles} outline the area.
 */
public record ZoneSkill(double radius, int duration, int interval, TargetFilter targets, List<AbilityAction> actions,
                        Optional<Identifier> marker, List<ParticleSpec> particles) implements ActiveSkill {
    public static final MapCodec<ZoneSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0.5, 32).fieldOf("radius").forGetter(ZoneSkill::radius),
            ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(ZoneSkill::duration),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("interval", 20).forGetter(ZoneSkill::interval),
            TargetFilter.CODEC.fieldOf("targets").forGetter(ZoneSkill::targets),
            AbilityActions.LIST.fieldOf("actions").forGetter(ZoneSkill::actions),
            Identifier.CODEC.optionalFieldOf("marker").forGetter(ZoneSkill::marker),
            ParticleSpec.CODEC.listOf().optionalFieldOf("particles", List.of()).forGetter(ZoneSkill::particles)
    ).apply(instance, ZoneSkill::new));

    @Override
    public MapCodec<ZoneSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        Zones.start(context.player(), context.path(), this);
        return true;
    }
}
