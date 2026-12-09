package io.github.emberbocor.mythbound.core.ability;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/** {@code mythbound:area_effect}: mob effects on the user, allies or enemies within {@code radius}. */
public record AreaEffectSkill(double radius, SkillTarget target, List<EffectEntry> effects) implements ActiveSkill {
    public static final MapCodec<AreaEffectSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0, 32).optionalFieldOf("radius", 0.0).forGetter(AreaEffectSkill::radius),
            SkillTarget.CODEC.optionalFieldOf("target", SkillTarget.SELF).forGetter(AreaEffectSkill::target),
            EffectEntry.CODEC.listOf().fieldOf("effects").forGetter(AreaEffectSkill::effects)
    ).apply(instance, AreaEffectSkill::new));

    @Override
    public MapCodec<AreaEffectSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        ServerPlayer player = context.player();
        List<LivingEntity> targets = target == SkillTarget.SELF ? List.of(player)
                : context.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                        entity -> entity.isAlive() && entity.distanceTo(player) <= radius && target.matches(player, entity));
        for (LivingEntity entity : targets) {
            for (EffectEntry effect : effects) {
                entity.addEffect(new MobEffectInstance(effect.effect(), effect.duration(), effect.amplifier()), player);
            }
        }
        return true;
    }

    public record EffectEntry(Holder<MobEffect> effect, int duration, int amplifier) {
        public static final Codec<EffectEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.MOB_EFFECT.holderByNameCodec().fieldOf("effect").forGetter(EffectEntry::effect),
                ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(EffectEntry::duration),
                ExtraCodecs.intRange(0, 255).optionalFieldOf("amplifier", 0).forGetter(EffectEntry::amplifier)
        ).apply(instance, EffectEntry::new));
    }
}
