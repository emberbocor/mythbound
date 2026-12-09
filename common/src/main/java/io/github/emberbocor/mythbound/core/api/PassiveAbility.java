package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.MapCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * A passive ability, active while its origin, class or skill tree node is active. Register new types with
 * {@link AbilityTypes#registerPassive}. {@code key} identifies one ability of one player (for cooldowns and state).
 */
public interface PassiveAbility {
    MapCodec<? extends PassiveAbility> codec();

    /** Called whenever the passives of a player are rebuilt. */
    default void collect(PassiveContext context) {
    }

    /** Multiplier for XP gained on {@code path}. */
    default double xpMultiplier(PathType path) {
        return 1.0;
    }

    /** Extra skill points on {@code path} at {@code level}. */
    default int bonusSkillPoints(PathType path, int level) {
        return 0;
    }

    /** Damage the player deals; the context target is the victim. */
    default float modifyOutgoingDamage(AbilityContext context, float amount) {
        return amount;
    }

    /** Damage the player takes; the context target is the attacker, if any. */
    default float modifyIncomingDamage(AbilityContext context, float amount) {
        return amount;
    }

    default void onTrigger(String key, Identifier trigger, AbilityContext context) {
    }

    /** Called every tick on the server. */
    default void tick(String key, AbilityContext context) {
    }

    /** Fraction taken off villager prices (summed over all abilities). */
    default double tradeDiscount() {
        return 0;
    }

    default double nutritionMultiplier(ItemStack food) {
        return 1.0;
    }

    default double saturationMultiplier(ItemStack food) {
        return 1.0;
    }

    default double exhaustionMultiplier() {
        return 1.0;
    }

    /** How much longer bows and crossbows take to draw (1.3 = 30% longer). */
    default double drawTimeMultiplier() {
        return 1.0;
    }
}
