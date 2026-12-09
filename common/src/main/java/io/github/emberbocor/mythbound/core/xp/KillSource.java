package io.github.emberbocor.mythbound.core.xp;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.XpSource;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * {@code mythbound:kill}: XP for killing matching entities ({@code entities}, all when omitted) that are not in
 * {@code exclude}; players never count. {@code xp} plus {@code xp_per_health} times the victim's max health.
 */
public record KillSource(IdOrTagList<EntityType<?>> entities, IdOrTagList<EntityType<?>> exclude, int xp, double xpPerHealth) implements XpSource {
    public static final MapCodec<KillSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            IdOrTagList.codec(Registries.ENTITY_TYPE).optionalFieldOf("entities", IdOrTagList.any(Registries.ENTITY_TYPE)).forGetter(KillSource::entities),
            IdOrTagList.codec(Registries.ENTITY_TYPE).optionalFieldOf("exclude", IdOrTagList.none(Registries.ENTITY_TYPE)).forGetter(KillSource::exclude),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("xp", 0).forGetter(KillSource::xp),
            Codec.doubleRange(0, 1000).optionalFieldOf("xp_per_health", 0.0).forGetter(KillSource::xpPerHealth)
    ).apply(instance, KillSource::new));

    @Override
    public MapCodec<KillSource> codec() {
        return CODEC;
    }

    @Override
    public int onKill(ServerPlayer player, LivingEntity victim) {
        Holder<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(victim.getType());
        if (victim instanceof Player || !entities.matches(type) || exclude.matchesAny(type)) {
            return 0;
        }
        return xp + (int) Math.round(xpPerHealth * victim.getMaxHealth());
    }
}
