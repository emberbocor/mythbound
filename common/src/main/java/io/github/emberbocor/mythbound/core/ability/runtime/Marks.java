package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.core.registry.MythboundEffects;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/**
 * The {@code mythbound:marked} effect: the entity takes {@code BONUS} more damage per level, and the damage it takes
 * while marked is added up (for actions with {@code mark_fraction}).
 */
public final class Marks {
    private static final float BONUS = 0.2F;
    private static final Map<LivingEntity, Float> TAKEN = new WeakHashMap<>();

    private Marks() {
    }

    /** Damage {@code victim} takes after its mark, which also adds it to the marked total. */
    public static synchronized float damage(LivingEntity victim, float amount) {
        MobEffectInstance mark = victim.getEffect(MythboundEffects.holder(MythboundEffects.MARKED));
        if (mark == null) {
            TAKEN.remove(victim);
            return amount;
        }
        float marked = amount * (1 + BONUS * (mark.getAmplifier() + 1));
        TAKEN.merge(victim, marked, Float::sum);
        return marked;
    }

    /** The damage {@code victim} took while marked; the total starts again from 0. */
    public static synchronized float take(LivingEntity victim) {
        Float taken = TAKEN.remove(victim);
        return taken == null ? 0 : taken;
    }

    public static synchronized void tick() {
        TAKEN.keySet().removeIf(entity -> !entity.isAlive() || !entity.hasEffect(MythboundEffects.holder(MythboundEffects.MARKED)));
    }
}
