package io.github.emberbocor.mythbound.core;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.ability.AreaBurstSkill;
import io.github.emberbocor.mythbound.core.ability.AttributeModifierAbility;
import io.github.emberbocor.mythbound.core.ability.DamageModifierAbility;
import io.github.emberbocor.mythbound.core.ability.DamageRedirectSkill;
import io.github.emberbocor.mythbound.core.ability.EffectAbility;
import io.github.emberbocor.mythbound.core.ability.FallDamageModifierAbility;
import io.github.emberbocor.mythbound.core.ability.FoodModifierAbility;
import io.github.emberbocor.mythbound.core.ability.InfoAbility;
import io.github.emberbocor.mythbound.core.ability.MovementSkill;
import io.github.emberbocor.mythbound.core.ability.RangedModifierAbility;
import io.github.emberbocor.mythbound.core.ability.RevealSkill;
import io.github.emberbocor.mythbound.core.ability.SelfBuffSkill;
import io.github.emberbocor.mythbound.core.ability.SkillPointsAbility;
import io.github.emberbocor.mythbound.core.ability.SummonSkill;
import io.github.emberbocor.mythbound.core.ability.TauntSkill;
import io.github.emberbocor.mythbound.core.ability.TradeModifierAbility;
import io.github.emberbocor.mythbound.core.ability.TriggerAbility;
import io.github.emberbocor.mythbound.core.ability.WeaponImbueSkill;
import io.github.emberbocor.mythbound.core.ability.XpMultiplierAbility;
import io.github.emberbocor.mythbound.core.ability.ZoneSkill;
import io.github.emberbocor.mythbound.core.ability.action.CombatActions;
import io.github.emberbocor.mythbound.core.ability.action.EffectActions;
import io.github.emberbocor.mythbound.core.ability.action.FxActions;
import io.github.emberbocor.mythbound.core.ability.action.ResourceActions;
import io.github.emberbocor.mythbound.core.ability.condition.DamageConditions;
import io.github.emberbocor.mythbound.core.ability.condition.LogicConditions;
import io.github.emberbocor.mythbound.core.ability.condition.StateConditions;
import io.github.emberbocor.mythbound.core.ability.condition.TargetConditions;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityConditions;
import io.github.emberbocor.mythbound.core.api.AbilityTypes;
import io.github.emberbocor.mythbound.core.api.ResourceConditions;
import io.github.emberbocor.mythbound.core.api.ResourceTriggers;
import io.github.emberbocor.mythbound.core.api.XpSources;
import io.github.emberbocor.mythbound.core.resource.AlwaysCondition;
import io.github.emberbocor.mythbound.core.resource.CombatCondition;
import io.github.emberbocor.mythbound.core.resource.DamageTrigger;
import io.github.emberbocor.mythbound.core.resource.FoodFullCondition;
import io.github.emberbocor.mythbound.core.resource.KillTrigger;
import io.github.emberbocor.mythbound.core.xp.ActivitySources;
import io.github.emberbocor.mythbound.core.xp.InBiomeSource;
import io.github.emberbocor.mythbound.core.xp.KillSource;
import io.github.emberbocor.mythbound.core.xp.MineBlockSource;
import io.github.emberbocor.mythbound.core.xp.SkillUseSource;
import net.minecraft.resources.Identifier;

/** Registers the built-in types. Called once by each loader entrypoint. */
public final class MythboundCore {
    private static boolean initialized;

    private MythboundCore() {
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        AbilityTypes.registerPassive(id("attribute_modifier"), AttributeModifierAbility.CODEC);
        AbilityTypes.registerPassive(id("effect"), EffectAbility.CODEC);
        AbilityTypes.registerPassive(id("info"), InfoAbility.CODEC);
        AbilityTypes.registerPassive(id("xp_multiplier"), XpMultiplierAbility.CODEC);
        AbilityTypes.registerPassive(id("skill_points"), SkillPointsAbility.CODEC);
        AbilityTypes.registerPassive(id("damage_modifier"), DamageModifierAbility.CODEC);
        AbilityTypes.registerPassive(id("trigger"), TriggerAbility.CODEC);
        AbilityTypes.registerPassive(id("trade_modifier"), TradeModifierAbility.CODEC);
        AbilityTypes.registerPassive(id("food_modifier"), FoodModifierAbility.CODEC);
        AbilityTypes.registerPassive(id("fall_damage_modifier"), FallDamageModifierAbility.CODEC);
        AbilityTypes.registerPassive(id("ranged_modifier"), RangedModifierAbility.CODEC);
        AbilityTypes.PASSIVE.removed(id("attribute"), "renamed to mythbound:attribute_modifier");
        AbilityTypes.registerActive(id("movement"), MovementSkill.CODEC);
        AbilityTypes.registerActive(id("area_burst"), AreaBurstSkill.CODEC);
        AbilityTypes.registerActive(id("zone"), ZoneSkill.CODEC);
        AbilityTypes.registerActive(id("summon"), SummonSkill.CODEC);
        AbilityTypes.registerActive(id("self_buff"), SelfBuffSkill.CODEC);
        AbilityTypes.registerActive(id("reveal"), RevealSkill.CODEC);
        AbilityTypes.registerActive(id("taunt"), TauntSkill.CODEC);
        AbilityTypes.registerActive(id("weapon_imbue"), WeaponImbueSkill.CODEC);
        AbilityTypes.registerActive(id("damage_redirect"), DamageRedirectSkill.CODEC);
        AbilityTypes.ACTIVE.removed(id("dash"), "replaced by mythbound:movement with \"mode\": \"dash\"");
        AbilityTypes.ACTIVE.removed(id("area_effect"), "replaced by mythbound:area_burst");
        AbilityTypes.ACTIVE.removed(id("heal"), "replaced by mythbound:self_buff with a mythbound:heal action");
        AbilityConditions.register(id("all_of"), LogicConditions.AllOf.CODEC);
        AbilityConditions.register(id("any_of"), LogicConditions.AnyOf.CODEC);
        AbilityConditions.register(id("not"), LogicConditions.Not.CODEC);
        AbilityConditions.register(id("health_below"), StateConditions.Health.BELOW);
        AbilityConditions.register(id("health_above"), StateConditions.Health.ABOVE);
        AbilityConditions.register(id("resource_below"), StateConditions.Resource.BELOW);
        AbilityConditions.register(id("resource_above"), StateConditions.Resource.ABOVE);
        AbilityConditions.register(id("in_combat"), StateConditions.Combat.IN);
        AbilityConditions.register(id("out_of_combat"), StateConditions.Combat.OUT);
        AbilityConditions.register(id("blocking"), StateConditions.Flag.BLOCKING);
        AbilityConditions.register(id("in_water"), StateConditions.Flag.IN_WATER);
        AbilityConditions.register(id("sky_visible"), StateConditions.Flag.SKY_VISIBLE);
        AbilityConditions.register(id("time"), StateConditions.Time.CODEC);
        AbilityConditions.register(id("biome"), StateConditions.InBiome.CODEC);
        AbilityConditions.register(id("y"), StateConditions.Height.CODEC);
        AbilityConditions.register(id("holding"), StateConditions.Holding.CODEC);
        AbilityConditions.register(id("damage_type"), DamageConditions.OfType.CODEC);
        AbilityConditions.register(id("attack_direction"), DamageConditions.Direction.CODEC);
        AbilityConditions.register(id("repeat_damage_type"), DamageConditions.Repeat.CODEC);
        AbilityConditions.register(id("target_health_below"), TargetConditions.HealthBelow.CODEC);
        AbilityConditions.register(id("target_has_effect"), TargetConditions.HasEffect.CODEC);
        AbilityConditions.register(id("target_is_targeting_player"), TargetConditions.TargetingPlayer.CODEC);
        AbilityActions.register(id("apply_effect"), EffectActions.Apply.CODEC);
        AbilityActions.register(id("remove_effect"), EffectActions.Remove.CODEC);
        AbilityActions.register(id("heal"), EffectActions.Heal.CODEC);
        AbilityActions.register(id("damage"), CombatActions.Damage.CODEC);
        AbilityActions.register(id("knockback"), CombatActions.Knockback.CODEC);
        AbilityActions.register(id("stun"), CombatActions.Stun.CODEC);
        AbilityActions.register(id("timed_damage_modifier"), CombatActions.TimedModifier.CODEC);
        AbilityActions.register(id("resource"), ResourceActions.Resource.CODEC);
        AbilityActions.register(id("reduce_cooldown"), ResourceActions.ReduceCooldown.CODEC);
        AbilityActions.register(id("shield_cooldown"), ResourceActions.ShieldCooldown.CODEC);
        AbilityActions.register(id("particles"), FxActions.Particles.CODEC);
        AbilityActions.register(id("sound"), FxActions.Sound.CODEC);
        XpSources.register(id("kill"), KillSource.CODEC);
        XpSources.register(id("mine_block"), MineBlockSource.CODEC);
        XpSources.register(id("in_biome"), InBiomeSource.CODEC);
        XpSources.register(id("skill_use"), SkillUseSource.CODEC);
        XpSources.register(id("trade"), ActivitySources.Trade.CODEC);
        XpSources.register(id("harvest"), ActivitySources.Harvest.CODEC);
        XpSources.register(id("plant_tree"), ActivitySources.PlantTree.CODEC);
        XpSources.register(id("breed"), ActivitySources.EntityActivity.BREED);
        XpSources.register(id("tame"), ActivitySources.EntityActivity.TAME);
        XpSources.register(id("smelt"), ActivitySources.Smelt.CODEC);
        XpSources.register(id("use_station"), ActivitySources.UseStation.CODEC);
        XpSources.register(id("enchant"), ActivitySources.Simple.ENCHANT);
        XpSources.register(id("brew"), ActivitySources.Simple.BREW);
        XpSources.register(id("loot_chest"), ActivitySources.Simple.LOOT_CHEST);
        XpSources.register(id("shield_block"), ActivitySources.Simple.SHIELD_BLOCK);
        XpSources.REGISTRY.removed(id("kill_entity"), "renamed to mythbound:kill");
        XpSources.REGISTRY.removed(id("use_skill"), "renamed to mythbound:skill_use");
        ResourceTriggers.register(id("deal_damage"), DamageTrigger.DEAL);
        ResourceTriggers.register(id("take_damage"), DamageTrigger.TAKE);
        ResourceTriggers.register(id("kill"), KillTrigger.CODEC);
        ResourceConditions.register(id("always"), AlwaysCondition.CODEC);
        ResourceConditions.register(id("in_combat"), CombatCondition.IN_COMBAT_CODEC);
        ResourceConditions.register(id("out_of_combat"), CombatCondition.OUT_OF_COMBAT_CODEC);
        ResourceConditions.register(id("food_full"), FoodFullCondition.CODEC);
    }

    private static Identifier id(String path) {
        return Mythbound.id(path);
    }
}
