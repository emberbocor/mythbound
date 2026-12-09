package io.github.emberbocor.mythbound.core.ability.action;

import com.mojang.serialization.Codec;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/** Whom an action affects: the player ({@code self}) or the other entity of the context ({@code target}). */
public enum ActionTarget implements StringRepresentable {
    SELF("self"), TARGET("target");

    public static final Codec<ActionTarget> CODEC = StringRepresentable.fromEnum(ActionTarget::values);

    private final String name;

    ActionTarget(String name) {
        this.name = name;
    }

    @Nullable
    public Entity entity(AbilityContext context) {
        return this == SELF ? context.player() : context.target();
    }

    @Nullable
    public LivingEntity living(AbilityContext context) {
        return entity(context) instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
