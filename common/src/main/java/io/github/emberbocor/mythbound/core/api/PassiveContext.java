package io.github.emberbocor.mythbound.core.api;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/** Collects what passive abilities give a player; the framework applies and removes it. */
public interface PassiveContext {
    ServerPlayer player();

    PathType path();

    void attribute(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation);

    void effect(Holder<MobEffect> effect, int amplifier, boolean showIcon);
}
