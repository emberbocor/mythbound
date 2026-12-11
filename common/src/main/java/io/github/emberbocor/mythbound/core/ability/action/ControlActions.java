package io.github.emberbocor.mythbound.core.ability.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.Concealment;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;

/** {@code drop_aggro} and {@code conceal}. */
public final class ControlActions {
    private ControlActions() {
    }

    /** The target mob stops attacking the player (it may notice them again later). */
    public record DropAggro() implements AbilityAction {
        public static final MapCodec<DropAggro> CODEC = MapCodec.unit(new DropAggro());

        @Override
        public MapCodec<DropAggro> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            if (context.target() instanceof Mob mob && mob.getTarget() == context.player()) {
                mob.setTarget(null);
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            }
        }
    }

    /**
     * The player is unseen by mobs for {@code duration} ticks (the {@code mythbound:concealed} effect); with
     * {@code breaks_on_attack} it ends when the player hits something.
     */
    public record Conceal(int duration, boolean breaksOnAttack) implements AbilityAction {
        public static final MapCodec<Conceal> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(Conceal::duration),
                Codec.BOOL.optionalFieldOf("breaks_on_attack", false).forGetter(Conceal::breaksOnAttack)
        ).apply(instance, Conceal::new));

        @Override
        public MapCodec<Conceal> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            Concealment.conceal(context.player(), duration, breaksOnAttack);
        }
    }
}
