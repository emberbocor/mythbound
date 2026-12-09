package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.Summons;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import io.github.emberbocor.mythbound.core.api.SummonCredit;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * {@code mythbound:summon}: spawns {@code entity} next to the player for {@code duration} ticks, at most {@code max} at a
 * time; using it again with the limit reached {@code replace}s the oldest or fails ({@code stack}). Summons never drop
 * anything, never attack their owner or the owner's allies, disappear when the owner leaves or changes dimension, and
 * give the owner kill XP times {@code kill_xp_multiplier}. {@code equipment} maps slots to items.
 */
public record SummonSkill(EntityType<?> entity, int duration, int max, Recast recast, double killXpMultiplier,
                          Map<EquipmentSlot, ItemStackTemplate> equipment) implements ActiveSkill {
    public static final MapCodec<SummonSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("entity").forGetter(SummonSkill::entity),
            ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(SummonSkill::duration),
            ExtraCodecs.intRange(1, 16).optionalFieldOf("max", 1).forGetter(SummonSkill::max),
            Recast.CODEC.optionalFieldOf("recast", Recast.REPLACE).forGetter(SummonSkill::recast),
            SummonCredit.KILL_XP_MULTIPLIER.forGetter(SummonSkill::killXpMultiplier),
            Codec.unboundedMap(EquipmentSlot.CODEC, ItemStackTemplate.CODEC).optionalFieldOf("equipment", Map.of()).forGetter(SummonSkill::equipment)
    ).apply(instance, SummonSkill::new));

    @Override
    public MapCodec<SummonSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        return Summons.summon(context.player(), this);
    }

    public enum Recast implements StringRepresentable {
        REPLACE, STACK;

        public static final Codec<Recast> CODEC = StringRepresentable.fromEnum(Recast::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
