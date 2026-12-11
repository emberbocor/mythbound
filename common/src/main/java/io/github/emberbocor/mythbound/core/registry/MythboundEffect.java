package io.github.emberbocor.mythbound.core.registry;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** A mob effect whose behaviour lives in the ability runtime (marked, concealed). */
public class MythboundEffect extends MobEffect {
    public MythboundEffect(MobEffectCategory category, int color) {
        super(category, color);
    }
}
