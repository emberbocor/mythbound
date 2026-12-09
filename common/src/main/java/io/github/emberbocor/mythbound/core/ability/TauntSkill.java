package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.MobControl;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;

/**
 * {@code mythbound:taunt}: mobs within {@code radius} that are not allies attack the player for {@code duration} ticks.
 * Mobs driven by brain memories (piglins, hoglins, wardens) may switch back early.
 */
public record TauntSkill(double radius, int duration) implements ActiveSkill {
    public static final MapCodec<TauntSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0, 32).fieldOf("radius").forGetter(TauntSkill::radius),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("duration", 100).forGetter(TauntSkill::duration)
    ).apply(instance, TauntSkill::new));

    @Override
    public MapCodec<TauntSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        ServerPlayer player = context.player();
        for (Mob mob : context.level().getEntitiesOfClass(Mob.class, new AABB(player.position(), player.position()).inflate(radius),
                mob -> mob.isAlive() && mob.distanceTo(player) <= radius && !Allies.isAlly(player, mob))) {
            MobControl.taunt(mob, player, duration);
        }
        return true;
    }
}
