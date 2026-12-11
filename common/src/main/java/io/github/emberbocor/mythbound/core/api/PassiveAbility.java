package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Mob;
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

    /** Mob effects of {@code food} that do not apply when eaten. */
    default boolean blocksFoodEffect(ItemStack food, Holder<MobEffect> effect) {
        return false;
    }

    /** How far mobs notice the player (0.5 = half the distance); the context target is the mob. */
    default double detectionMultiplier(AbilityContext context) {
        return 1.0;
    }

    /** Footsteps do not trigger sculk sensors and other vibration listeners. */
    default boolean silentSteps() {
        return false;
    }

    /** Falling on farmland does not trample it. */
    default boolean noTrample() {
        return false;
    }

    /** Night sight strength, 0-1 (1 = Night Vision); the strongest one counts. Read on the client. */
    default float nightSight() {
        return 0;
    }

    /** Swimming speed multiplier. Read on both sides. */
    default double swimSpeedMultiplier() {
        return 1.0;
    }

    /** Chance (0-1) that a shot arrow is given back. */
    default float ammoSaveChance() {
        return 0;
    }

    /** Arrows fly straight where the player looks (no spread). */
    default boolean accurateProjectiles(AbilityContext context) {
        return false;
    }

    /** Multiplier for the damage bonus of a critical hit; the context target is the victim. */
    default float criticalMultiplier(AbilityContext context) {
        return 1.0F;
    }

    /** Extra Looting levels, added to the Looting enchantment. */
    default int lootingBonus() {
        return 0;
    }

    /** Armor toughness per armor piece added to items the player crafts or upgrades. */
    default float forgedArmorToughness() {
        return 0;
    }

    /** Attack damage added to weapons and tools the player crafts or upgrades. */
    default float forgedAttackDamage() {
        return 0;
    }

    /** Multiplier for anvil level costs. */
    default double anvilCostMultiplier() {
        return 1.0;
    }

    /** Extra durability restored by anvil repairs, as a fraction of the vanilla repair. */
    default double anvilRepairBonus() {
        return 0;
    }

    /** Mob effects that never apply to the player. */
    default boolean blocksEffect(Holder<MobEffect> effect) {
        return false;
    }

    /** Instant Health hurts and Instant Damage heals, as for undead mobs. */
    default boolean invertedHealing() {
        return false;
    }

    /** Piglins treat the player as if they wore gold armor. */
    default boolean piglinNeutral() {
        return false;
    }

    /** Endermen do not get angry when the player looks at them. */
    default boolean stareImmune() {
        return false;
    }

    /** {@code mob} does not attack the player unless the player hit it first. */
    default boolean ignoredBy(Mob mob) {
        return false;
    }

    /** Chance (0-1) that a hit leaves {@code armor} without durability loss. */
    default float armorSaveChance(ItemStack armor) {
        return 0;
    }

    /** Levels taken off enchanting table costs (never below 1). */
    default int enchantCostReduction() {
        return 0;
    }

    /** Damage taken after every other modifier, before armor; may move part of it onto the path's resource. */
    default float absorbDamage(AbilityContext context, float amount) {
        return amount;
    }

    /** Chance (0-1) that an active skill paid from this ability's path costs nothing. */
    default float freeCastChance() {
        return 0;
    }
}
