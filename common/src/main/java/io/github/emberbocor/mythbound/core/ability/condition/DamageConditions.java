package io.github.emberbocor.mythbound.core.ability.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.phys.Vec3;

/** Conditions on the damage of the context (only true while damage is being dealt or taken). */
public final class DamageConditions {
    private DamageConditions() {
    }

    /** {@code damage_type}: the damage type matches {@code types} (ids or #tags). */
    public record OfType(IdOrTagList<DamageType> types) implements AbilityCondition {
        public static final MapCodec<OfType> CODEC = IdOrTagList.codec(Registries.DAMAGE_TYPE).fieldOf("types").xmap(OfType::new, OfType::types);

        @Override
        public MapCodec<OfType> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            return context.source() != null && types.matchesAny(context.source().typeHolder());
        }
    }

    /**
     * {@code attack_direction}: where the damage comes from, seen from the player: {@code front}, {@code side} or
     * {@code back} (a list matches any). Damage without a position never matches.
     */
    public record Direction(List<Side> directions) implements AbilityCondition {
        public static final MapCodec<Direction> CODEC = Codec.either(Side.CODEC, Side.CODEC.listOf())
                .xmap(either -> either.map(List::of, List::copyOf), com.mojang.datafixers.util.Either::right)
                .fieldOf("directions").xmap(Direction::new, Direction::directions);

        public enum Side implements StringRepresentable {
            FRONT, SIDE, BACK;

            public static final Codec<Side> CODEC = StringRepresentable.fromEnum(Side::values);

            @Override
            public String getSerializedName() {
                return name().toLowerCase(Locale.ROOT);
            }
        }

        @Override
        public MapCodec<Direction> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            Vec3 from = context.source() == null ? null : context.source().getSourcePosition();
            if (from == null) {
                return false;
            }
            Vec3 look = context.player().getViewVector(1.0F).multiply(1, 0, 1);
            Vec3 toSource = from.subtract(context.player().position()).multiply(1, 0, 1);
            if (look.lengthSqr() < 1.0E-6 || toSource.lengthSqr() < 1.0E-6) {
                return directions.contains(Side.FRONT);
            }
            double dot = look.normalize().dot(toSource.normalize());
            Side side = dot > 0.5 ? Side.FRONT : dot < -0.5 ? Side.BACK : Side.SIDE;
            return directions.contains(side);
        }
    }

    /** {@code repeat_damage_type}: the player took damage of the same type within {@code within} ticks before. */
    public record Repeat(int within) implements AbilityCondition {
        public static final MapCodec<Repeat> CODEC = ExtraCodecs.POSITIVE_INT.fieldOf("within").xmap(Repeat::new, Repeat::within);

        @Override
        public MapCodec<Repeat> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            return context.source() != null && AbilityRuntime.recentlyHurtBy(context.player(), context.source(), within);
        }
    }
}
