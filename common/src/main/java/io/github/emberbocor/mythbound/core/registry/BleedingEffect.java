package io.github.emberbocor.mythbound.core.registry;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/** {@code mythbound:bleeding}: 1 damage (plus 1 per amplifier level) every second, of the type {@code mythbound:bleeding}. */
public class BleedingEffect extends MythboundEffect {
    private static final int INTERVAL = 20;

    public BleedingEffect() {
        super(MobEffectCategory.HARMFUL, 0x8A0303);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
        return tickCount % INTERVAL == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
        mob.hurtServer(level, new DamageSource(MythboundDamageTypes.holder(level, MythboundDamageTypes.BLEEDING)), 1 + amplification);
        return true;
    }
}
