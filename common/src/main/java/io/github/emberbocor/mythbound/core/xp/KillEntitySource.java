package io.github.emberbocor.mythbound.core.xp;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.XpSource;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.ExtraCodecs;

/**
 * {@code mythbound:kill_entity}: XP for killing matching entities (all when {@code entities} is omitted, players
 * never): {@code xp} plus {@code xp_per_health} times the victim's max health.
 */
public record KillEntitySource(IdOrTagList<EntityType<?>> entities, int xp, double xpPerHealth) implements XpSource {
    public static final MapCodec<KillEntitySource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            IdOrTagList.codec(Registries.ENTITY_TYPE).optionalFieldOf("entities", IdOrTagList.any(Registries.ENTITY_TYPE)).forGetter(KillEntitySource::entities),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("xp", 0).forGetter(KillEntitySource::xp),
            Codec.doubleRange(0, 1000).optionalFieldOf("xp_per_health", 0.0).forGetter(KillEntitySource::xpPerHealth)
    ).apply(instance, KillEntitySource::new));

    @Override
    public MapCodec<KillEntitySource> codec() {
        return CODEC;
    }

    @Override
    public int onKill(ServerPlayer player, LivingEntity victim) {
        if (victim instanceof Player || !entities.matches(BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(victim.getType()))) {
            return 0;
        }
        return xp + (int) Math.round(xpPerHealth * victim.getMaxHealth());
    }
}
