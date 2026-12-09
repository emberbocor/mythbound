package io.github.emberbocor.mythbound.core.ability.condition;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityConditions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import java.util.List;

/** {@code all_of}, {@code any_of} and {@code not}. */
public final class LogicConditions {
    private LogicConditions() {
    }

    public record AllOf(List<AbilityCondition> conditions) implements AbilityCondition {
        public static final MapCodec<AllOf> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                AbilityConditions.CODEC.listOf().fieldOf("conditions").forGetter(AllOf::conditions)
        ).apply(instance, AllOf::new));

        @Override
        public MapCodec<AllOf> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            return conditions.stream().allMatch(condition -> condition.test(context));
        }
    }

    public record AnyOf(List<AbilityCondition> conditions) implements AbilityCondition {
        public static final MapCodec<AnyOf> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                AbilityConditions.CODEC.listOf().fieldOf("conditions").forGetter(AnyOf::conditions)
        ).apply(instance, AnyOf::new));

        @Override
        public MapCodec<AnyOf> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            return conditions.stream().anyMatch(condition -> condition.test(context));
        }
    }

    public record Not(AbilityCondition condition) implements AbilityCondition {
        public static final MapCodec<Not> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                AbilityConditions.CODEC.fieldOf("condition").forGetter(Not::condition)
        ).apply(instance, Not::new));

        @Override
        public MapCodec<Not> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            return !condition.test(context);
        }
    }
}
