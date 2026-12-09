package io.github.emberbocor.mythbound.core;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.ability.AreaEffectSkill;
import io.github.emberbocor.mythbound.core.ability.AttributeAbility;
import io.github.emberbocor.mythbound.core.ability.DashSkill;
import io.github.emberbocor.mythbound.core.ability.EffectAbility;
import io.github.emberbocor.mythbound.core.ability.HealSkill;
import io.github.emberbocor.mythbound.core.ability.SkillPointsAbility;
import io.github.emberbocor.mythbound.core.ability.XpMultiplierAbility;
import io.github.emberbocor.mythbound.core.api.AbilityTypes;
import io.github.emberbocor.mythbound.core.api.ResourceConditions;
import io.github.emberbocor.mythbound.core.api.ResourceTriggers;
import io.github.emberbocor.mythbound.core.api.SkillTypes;
import io.github.emberbocor.mythbound.core.api.XpSources;
import io.github.emberbocor.mythbound.core.resource.AlwaysCondition;
import io.github.emberbocor.mythbound.core.resource.CombatCondition;
import io.github.emberbocor.mythbound.core.resource.DamageTrigger;
import io.github.emberbocor.mythbound.core.resource.KillTrigger;
import io.github.emberbocor.mythbound.core.xp.InBiomeSource;
import io.github.emberbocor.mythbound.core.xp.KillSource;
import io.github.emberbocor.mythbound.core.xp.MineBlockSource;
import io.github.emberbocor.mythbound.core.xp.UseSkillSource;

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
        AbilityTypes.register(Mythbound.id("attribute"), AttributeAbility.CODEC);
        AbilityTypes.register(Mythbound.id("effect"), EffectAbility.CODEC);
        AbilityTypes.register(Mythbound.id("xp_multiplier"), XpMultiplierAbility.CODEC);
        AbilityTypes.register(Mythbound.id("skill_points"), SkillPointsAbility.CODEC);
        SkillTypes.register(Mythbound.id("dash"), DashSkill.CODEC);
        SkillTypes.register(Mythbound.id("area_effect"), AreaEffectSkill.CODEC);
        SkillTypes.register(Mythbound.id("heal"), HealSkill.CODEC);
        XpSources.register(Mythbound.id("kill"), KillSource.CODEC);
        XpSources.register(Mythbound.id("mine_block"), MineBlockSource.CODEC);
        XpSources.register(Mythbound.id("in_biome"), InBiomeSource.CODEC);
        XpSources.register(Mythbound.id("use_skill"), UseSkillSource.CODEC);
        XpSources.REGISTRY.removed(Mythbound.id("kill_entity"), "renamed to mythbound:kill");
        ResourceTriggers.register(Mythbound.id("deal_damage"), DamageTrigger.DEAL);
        ResourceTriggers.register(Mythbound.id("take_damage"), DamageTrigger.TAKE);
        ResourceTriggers.register(Mythbound.id("kill"), KillTrigger.CODEC);
        ResourceConditions.register(Mythbound.id("always"), AlwaysCondition.CODEC);
        ResourceConditions.register(Mythbound.id("in_combat"), CombatCondition.IN_COMBAT_CODEC);
        ResourceConditions.register(Mythbound.id("out_of_combat"), CombatCondition.OUT_OF_COMBAT_CODEC);
    }
}
