package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.core.ability.MovementSkill;
import io.github.emberbocor.mythbound.core.ability.ProjectileImbueSkill;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.api.PathType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Runtime ability state of one player; never saved. */
public final class AbilityState {
    /** Active passives with their key, rebuilt with the passives. */
    public final List<Entry> entries = new ArrayList<>();
    final List<ConditionalModifier> conditionalModifiers = new ArrayList<>();
    final Set<Identifier> activeConditionalModifiers = new HashSet<>();
    final List<ConditionalEffect> conditionalEffects = new ArrayList<>();
    final Set<Holder<MobEffect>> activeConditionalEffects = new HashSet<>();
    /** Game time until which a trigger ability (by key) is cooling down. */
    public final Map<String, Long> triggerCooldowns = new HashMap<>();
    /** Low health triggers that may fire again (health went back above their threshold). */
    public final Map<String, Boolean> lowHealthArmed = new HashMap<>();
    final List<TimedModifier> timedModifiers = new ArrayList<>();
    final Map<ResourceKey<DamageType>, Long> recentDamage = new HashMap<>();
    @Nullable
    Imbue imbue;
    @Nullable
    Redirect redirect;
    @Nullable
    Glide glide;
    public final FlightState flight = new FlightState();
    @Nullable
    Landing landing;
    @Nullable
    ProjectileImbue projectileImbue;
    final List<TimedAttribute> timedAttributes = new ArrayList<>();
    boolean concealBreaksOnAttack;
    int projectileStreak;
    long lastProjectileHit = Long.MIN_VALUE / 2;
    @Nullable
    Vec3 lastPosition;
    int stillTicks;
    float shieldDisableSeconds;
    long shieldBlockTick = Long.MIN_VALUE / 2;
    boolean shieldOnCooldown;
    /** Mobs the player hit, with the tick: neutral mobs may fight back for a while. */
    final Map<Entity, Long> provoked = new WeakHashMap<>();
    /** Passives given for a while by {@code temporary_ability} skills. */
    final List<Temporary> temporary = new ArrayList<>();
    int sunExposure;
    @Nullable
    Vec3 safeGround;
    @Nullable
    ResourceKey<Level> safeDimension;
    final Map<EquipmentSlot, Integer> armorDamage = new EnumMap<>(EquipmentSlot.class);
    long armorDamageTick = Long.MIN_VALUE;
    @Nullable
    String lastElement;
    @Nullable
    ElementCast elementCast;

    public void addConditionalModifier(PathType path, Holder<Attribute> attribute, AttributeModifier modifier, AbilityCondition condition) {
        conditionalModifiers.add(new ConditionalModifier(path, attribute, modifier, condition));
    }

    public void addConditionalEffect(PathType path, Holder<MobEffect> effect, int amplifier, boolean showIcon, AbilityCondition condition) {
        conditionalEffects.add(new ConditionalEffect(path, effect, amplifier, showIcon, condition));
    }

    /** Forgets the conditional modifiers and effects; returns the effects that were applied, to be removed. */
    public Set<Holder<MobEffect>> clearConditionals() {
        Set<Holder<MobEffect>> applied = new HashSet<>(activeConditionalEffects);
        conditionalModifiers.clear();
        activeConditionalModifiers.clear();
        conditionalEffects.clear();
        activeConditionalEffects.clear();
        return applied;
    }

    public void clearRuntime() {
        triggerCooldowns.clear();
        lowHealthArmed.clear();
        timedModifiers.clear();
        recentDamage.clear();
        imbue = null;
        redirect = null;
        glide = null;
        landing = null;
        projectileImbue = null;
        concealBreaksOnAttack = false;
        projectileStreak = 0;
        provoked.clear();
        sunExposure = 0;
        safeGround = null;
        safeDimension = null;
        armorDamage.clear();
        lastElement = null;
        elementCast = null;
    }

    public record Entry(PathType path, String key, PassiveAbility ability) {
    }

    record ConditionalModifier(PathType path, Holder<Attribute> attribute, AttributeModifier modifier, AbilityCondition condition) {
    }

    record ConditionalEffect(PathType path, Holder<MobEffect> effect, int amplifier, boolean showIcon, AbilityCondition condition) {
    }

    record TimedModifier(boolean incoming, float multiplier, long until) {
    }

    record Imbue(PathType path, String node, float multiplier, boolean forceCritical, List<AbilityAction> onHit, long until, int[] hitsLeft) {
    }

    record Glide(PathType path, String node, int[] cooldown, long start) {
    }

    record Landing(PathType path, MovementSkill.Landing spec, double[] peakY, long start) {
    }

    record ProjectileImbue(PathType path, ProjectileImbueSkill skill, long until, int[] shotsLeft) {
    }

    record TimedAttribute(Holder<Attribute> attribute, Identifier id, long until) {
    }

    record Redirect(double radius, float fraction, long until) {
    }

    record Temporary(PathType path, String node, List<Entry> entries, long until) {
    }

    record ElementCast(String element, float multiplier, long until) {
    }

    public record ElementMemory(@Nullable String lastElement, @Nullable ElementCast cast) {
    }
}
