package io.github.emberbocor.mythbound.core.api;

import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * Collects what passive abilities give a player; the framework applies and removes it. Modifiers and effects with a
 * condition are checked again every 10 ticks and after damage.
 */
public interface PassiveContext {
    ServerPlayer player();

    PathType path();

    void attribute(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation, Optional<AbilityCondition> condition);

    default void attribute(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        attribute(attribute, amount, operation, Optional.empty());
    }

    void effect(Holder<MobEffect> effect, int amplifier, boolean showIcon, Optional<AbilityCondition> condition);

    default void effect(Holder<MobEffect> effect, int amplifier, boolean showIcon) {
        effect(effect, amplifier, showIcon, Optional.empty());
    }
}
