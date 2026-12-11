package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.Fx;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import io.github.emberbocor.mythbound.core.data.ParticleSpec;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * {@code mythbound:area_burst}: {@code actions} run once on every entity within {@code radius} that matches
 * {@code targets}, around the player ({@code center: self}) or the aimed block within {@code range}
 * ({@code center: aim}); a {@code cone} below 360 degrees keeps only entities in front of the player.
 * {@code self_actions} run once on the player; {@code center_particles} burst at the centre.
 */
public record AreaBurstSkill(double radius, TargetFilter targets, List<AbilityAction> actions, List<AbilityAction> selfActions,
                             Aim.Center center, double range, double cone, List<ParticleSpec> centerParticles) implements ActiveSkill {
    public static final MapCodec<AreaBurstSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0, 32).fieldOf("radius").forGetter(AreaBurstSkill::radius),
            TargetFilter.CODEC.fieldOf("targets").forGetter(AreaBurstSkill::targets),
            AbilityActions.LIST.fieldOf("actions").forGetter(AreaBurstSkill::actions),
            AbilityActions.LIST.optionalFieldOf("self_actions", List.of()).forGetter(AreaBurstSkill::selfActions),
            Aim.Center.CODEC.optionalFieldOf("center", Aim.Center.SELF).forGetter(AreaBurstSkill::center),
            Codec.doubleRange(1, 64).optionalFieldOf("range", 16.0).forGetter(AreaBurstSkill::range),
            Codec.doubleRange(1, 360).optionalFieldOf("cone", 360.0).forGetter(AreaBurstSkill::cone),
            ParticleSpec.CODEC.listOf().optionalFieldOf("center_particles", List.of()).forGetter(AreaBurstSkill::centerParticles)
    ).apply(instance, AreaBurstSkill::new));

    @Override
    public MapCodec<AreaBurstSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        Vec3 at = center.resolve(context.player(), range);
        Fx.particles(context.level(), centerParticles, at.x, at.y + 0.5, at.z);
        AbilityContext base = context.ability();
        for (LivingEntity target : targets.around(context.player(), at, radius)) {
            if (target == context.player() || Aim.inCone(context.player(), target, cone)) {
                AbilityActions.runAll(actions, base.withTarget(target));
            }
        }
        AbilityActions.runAll(selfActions, base.withTarget(context.player()));
        return true;
    }
}
