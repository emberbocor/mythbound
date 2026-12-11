package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.condition.StateConditions;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Sunlight for undead players. {@code mythbound:sunlight_burn}: in direct sunlight the player catches fire for
 * {@code fire_seconds} as zombies do (same chance per tick); a helmet protects and slowly wears instead
 * ({@code helmet_wear}). {@code mythbound:sunlight_tolerance}: burning starts only after {@code delay} ticks in the sun,
 * and fire damage taken in the sun is multiplied by {@code damage_multiplier}.
 */
public interface SunlightAbility extends PassiveAbility {
    record Burn(float fireSeconds, boolean helmetWear) implements SunlightAbility {
        public static final MapCodec<Burn> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.floatRange(0, 60).optionalFieldOf("fire_seconds", 8f).forGetter(Burn::fireSeconds),
                Codec.BOOL.optionalFieldOf("helmet_wear", true).forGetter(Burn::helmetWear)
        ).apply(instance, Burn::new));

        @Override
        public MapCodec<Burn> codec() {
            return CODEC;
        }

        @Override
        public void tick(String key, AbilityContext context) {
            ServerPlayer player = context.player();
            if (!AbilityRuntime.sunBurnTick(player, StateConditions.inSunlight(player))) {
                return;
            }
            ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
            if (helmet.isEmpty()) {
                player.igniteForSeconds(fireSeconds);
            } else if (helmetWear && helmet.isDamageableItem()) {
                helmet.hurtAndBreak(player.getRandom().nextInt(2), player, EquipmentSlot.HEAD);
            }
        }
    }

    record Tolerance(int delay, float damageMultiplier) implements SunlightAbility {
        public static final MapCodec<Tolerance> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("delay", 0).forGetter(Tolerance::delay),
                Codec.floatRange(0, 10).optionalFieldOf("damage_multiplier", 1f).forGetter(Tolerance::damageMultiplier)
        ).apply(instance, Tolerance::new));

        @Override
        public MapCodec<Tolerance> codec() {
            return CODEC;
        }

        @Override
        public float modifyIncomingDamage(AbilityContext context, float amount) {
            return context.source() != null && context.source().is(DamageTypeTags.IS_FIRE) && StateConditions.inSunlight(context.player())
                    ? amount * damageMultiplier : amount;
        }
    }
}
