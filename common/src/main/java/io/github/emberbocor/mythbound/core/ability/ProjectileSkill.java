package io.github.emberbocor.mythbound.core.ability;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.Missiles;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import io.github.emberbocor.mythbound.core.data.ParticleSpec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;

/**
 * {@code mythbound:projectile}: shoots {@code count} (plus up to {@code extra_count} at random) spell projectiles that
 * look like {@code item} and fly {@code speed} blocks per tick, falling by {@code gravity}, up to {@code range} blocks.
 * {@code from: eyes} shoots where the player looks (spread over {@code spread} degrees); {@code from: sky} drops them
 * from {@code height} blocks above the aimed block (within {@code range}). With {@code homing} (0-1) they turn toward
 * the nearest matching entity within {@code homing_range}. Every matching entity hit gets {@code on_hit}; after
 * {@code pierce} more entities, or on a block, the projectile stops and {@code on_impact} runs at that point.
 * {@code particles} trail behind; {@code actions} run once on the player when they are shot. The projectiles are display
 * entities (an invisible server-side marker without {@code item}): they cannot be hit and drop nothing.
 */
public record ProjectileSkill(Optional<Identifier> item, boolean glint, Flight flight, int count, int extraCount, double spread, int pierce,
                              double hitRadius, TargetFilter targets, List<AbilityAction> onHit, List<AbilityAction> onImpact,
                              List<ParticleSpec> particles, List<AbilityAction> actions) implements ActiveSkill {
    public static final MapCodec<ProjectileSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.optionalFieldOf("item").forGetter(ProjectileSkill::item),
            Codec.BOOL.optionalFieldOf("glint", false).forGetter(ProjectileSkill::glint),
            Flight.CODEC.forGetter(ProjectileSkill::flight),
            ExtraCodecs.intRange(1, 16).optionalFieldOf("count", 1).forGetter(ProjectileSkill::count),
            ExtraCodecs.intRange(0, 16).optionalFieldOf("extra_count", 0).forGetter(ProjectileSkill::extraCount),
            Codec.doubleRange(0, 180).optionalFieldOf("spread", 0.0).forGetter(ProjectileSkill::spread),
            ExtraCodecs.intRange(0, 32).optionalFieldOf("pierce", 0).forGetter(ProjectileSkill::pierce),
            Codec.doubleRange(0.1, 4).optionalFieldOf("hit_radius", 0.5).forGetter(ProjectileSkill::hitRadius),
            TargetFilter.CODEC.optionalFieldOf("targets", TargetFilter.ENEMIES).forGetter(ProjectileSkill::targets),
            AbilityActions.LIST.optionalFieldOf("on_hit", List.of()).forGetter(ProjectileSkill::onHit),
            AbilityActions.LIST.optionalFieldOf("on_impact", List.of()).forGetter(ProjectileSkill::onImpact),
            ParticleSpec.CODEC.listOf().optionalFieldOf("particles", List.of()).forGetter(ProjectileSkill::particles),
            AbilityActions.LIST.optionalFieldOf("actions", List.of()).forGetter(ProjectileSkill::actions)
    ).apply(instance, ProjectileSkill::new));

    /** How the projectiles fly; its fields sit in the skill object itself. */
    public record Flight(double speed, double gravity, double range, From from, double height, double homing, double homingRange) {
        public static final MapCodec<Flight> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.doubleRange(0.05, 4).optionalFieldOf("speed", 1.0).forGetter(Flight::speed),
                Codec.doubleRange(0, 1).optionalFieldOf("gravity", 0.0).forGetter(Flight::gravity),
                Codec.doubleRange(1, 96).optionalFieldOf("range", 32.0).forGetter(Flight::range),
                From.CODEC.optionalFieldOf("from", From.EYES).forGetter(Flight::from),
                Codec.doubleRange(1, 64).optionalFieldOf("height", 12.0).forGetter(Flight::height),
                Codec.doubleRange(0, 1).optionalFieldOf("homing", 0.0).forGetter(Flight::homing),
                Codec.doubleRange(1, 48).optionalFieldOf("homing_range", 16.0).forGetter(Flight::homingRange)
        ).apply(instance, Flight::new));
    }

    @Override
    public MapCodec<ProjectileSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        if (!Missiles.launch(context.player(), context.path(), this)) {
            return false;
        }
        AbilityActions.runAll(actions, context.ability().withTarget(context.player()));
        return true;
    }

    public enum From implements StringRepresentable {
        EYES, SKY;

        public static final Codec<From> CODEC = StringRepresentable.fromEnum(From::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
