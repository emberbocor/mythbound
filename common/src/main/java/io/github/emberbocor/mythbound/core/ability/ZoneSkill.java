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
import java.util.Locale;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;

/**
 * {@code mythbound:zone}: an area of {@code radius} at the player's position ({@code center: self}) or at the aimed
 * block within {@code range} ({@code center: aim}) that lasts {@code duration} ticks. With {@code trigger: interval}
 * it runs {@code actions} on matching entities every {@code interval} ticks; with {@code trigger: enter} it waits until
 * a matching entity steps in, runs {@code actions} once on every matching entity inside and ends (a trap).
 * {@code self_actions} run on the player when the zone is placed. {@code marker} shows an item in the middle as a
 * display entity that cannot be taken; {@code particles} outline the area.
 */
public record ZoneSkill(double radius, int duration, int interval, TargetFilter targets, List<AbilityAction> actions,
                        Optional<Identifier> marker, List<ParticleSpec> particles, Aim.Center center, double range, Trigger trigger,
                        List<AbilityAction> selfActions) implements ActiveSkill {
    public static final MapCodec<ZoneSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0.5, 32).fieldOf("radius").forGetter(ZoneSkill::radius),
            ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(ZoneSkill::duration),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("interval", 20).forGetter(ZoneSkill::interval),
            TargetFilter.CODEC.fieldOf("targets").forGetter(ZoneSkill::targets),
            AbilityActions.LIST.fieldOf("actions").forGetter(ZoneSkill::actions),
            Identifier.CODEC.optionalFieldOf("marker").forGetter(ZoneSkill::marker),
            ParticleSpec.CODEC.listOf().optionalFieldOf("particles", List.of()).forGetter(ZoneSkill::particles),
            Aim.Center.CODEC.optionalFieldOf("center", Aim.Center.SELF).forGetter(ZoneSkill::center),
            Codec.doubleRange(1, 64).optionalFieldOf("range", 16.0).forGetter(ZoneSkill::range),
            Trigger.CODEC.optionalFieldOf("trigger", Trigger.INTERVAL).forGetter(ZoneSkill::trigger),
            AbilityActions.LIST.optionalFieldOf("self_actions", List.of()).forGetter(ZoneSkill::selfActions)
    ).apply(instance, ZoneSkill::new));

    @Override
    public MapCodec<ZoneSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        Zones.start(context.player(), context.path(), this, center.resolve(context.player(), range));
        AbilityActions.runAll(selfActions, context.ability().withTarget(context.player()));
        return true;
    }

    public enum Trigger implements StringRepresentable {
        INTERVAL, ENTER;

        public static final Codec<Trigger> CODEC = StringRepresentable.fromEnum(Trigger::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
