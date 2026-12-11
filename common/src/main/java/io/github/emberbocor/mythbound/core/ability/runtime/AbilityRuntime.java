package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.core.ability.Allies;
import io.github.emberbocor.mythbound.core.ability.DeathPreventionAbility;
import io.github.emberbocor.mythbound.core.ability.ElementMasteryAbility;
import io.github.emberbocor.mythbound.core.ability.LavaSwimAbility;
import io.github.emberbocor.mythbound.core.ability.MovementSkill;
import io.github.emberbocor.mythbound.core.ability.SunlightAbility;
import io.github.emberbocor.mythbound.core.ability.WeaponImbueSkill;
import io.github.emberbocor.mythbound.core.ability.WingsAbility;
import io.github.emberbocor.mythbound.core.ability.condition.StateConditions;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.AbilityTriggers;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterData;
import io.github.emberbocor.mythbound.core.character.CharacterService;
import io.github.emberbocor.mythbound.core.registry.MythboundDamageTypes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Runs passive abilities at runtime: damage, triggers, conditional modifiers and timed effects. Server only. */
public final class AbilityRuntime {
    private static final int CONDITION_INTERVAL = 10;
    private static final int CONDITIONAL_EFFECT_DURATION = 100;
    private static final int LANDING_TIMEOUT = 100;
    private static final int GLIDE_START = 4;
    private static boolean redirecting;
    private static int skillDamageDepth;

    private AbilityRuntime() {
    }

    public static AbilityState state(ServerPlayer player) {
        return CharacterService.get(player).abilities;
    }

    public static boolean inCombat(ServerPlayer player) {
        return CharacterService.inCombat(player);
    }

    /** The fill of the resource bar of {@code path} (0-1), or -1 without a bar. */
    public static float resourceFraction(ServerPlayer player, PathType path) {
        return CharacterService.resourceFraction(player, path);
    }

    public static void addResource(ServerPlayer player, PathType path, float amount) {
        CharacterService.addResource(player, path, amount);
    }

    public static void reduceCooldown(ServerPlayer player, PathType path, String node, int ticks) {
        CharacterService.reduceCooldown(player, path, node, ticks);
    }

    public static boolean recentlyHurtBy(ServerPlayer player, DamageSource source, int within) {
        ResourceKey<DamageType> key = source.typeHolder().unwrapKey().orElse(null);
        Long last = key == null ? null : state(player).recentDamage.get(key);
        return last != null && player.level().getGameTime() - last <= within;
    }

    public static void addTimedModifier(ServerPlayer player, boolean incoming, float multiplier, int duration) {
        state(player).timedModifiers.add(new AbilityState.TimedModifier(incoming, multiplier, player.level().getGameTime() + duration));
    }

    public static void imbue(ServerPlayer player, PathType path, String node, WeaponImbueSkill skill) {
        state(player).imbue = new AbilityState.Imbue(path, node, skill.damageMultiplier(), skill.forceCritical(), skill.onHit(),
                player.level().getGameTime() + skill.duration(), new int[] {skill.hits() == 0 ? -1 : skill.hits()});
    }

    /** Whether a weapon imbue from skill tree node {@code node} is active. */
    public static boolean imbueActive(ServerPlayer player, String node) {
        AbilityState.Imbue imbue = state(player).imbue;
        return imbue != null && imbue.node().equals(node) && imbue.until() > player.level().getGameTime();
    }

    /** Runs {@code damage} as skill damage: weapon imbues ignore it and {@code skill_damage} conditions see it. */
    public static void skillDamage(Runnable damage) {
        skillDamageDepth++;
        try {
            damage.run();
        } finally {
            skillDamageDepth--;
        }
    }

    public static boolean isSkillDamage() {
        return skillDamageDepth > 0;
    }

    public static void expectLanding(ServerPlayer player, PathType path, MovementSkill.Landing landing) {
        state(player).landing = new AbilityState.Landing(path, landing, new double[] {player.getY()}, player.level().getGameTime());
    }

    public static void startGlide(ServerPlayer player, PathType path, String node) {
        state(player).glide = new AbilityState.Glide(path, node, new int[] {-1}, player.level().getGameTime());
    }

    public static boolean isGliding(ServerPlayer player) {
        return state(player).glide != null;
    }

    /** Whether {@code entity} glides with a glide skill (it needs no elytra then). */
    public static boolean canGlide(LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player) || entity.onGround() || entity.isInWater() || entity.isPassenger()) {
            return false;
        }
        AbilityState.Glide glide = state(player).glide;
        return glide != null && player.level().getGameTime() - glide.start() >= GLIDE_START
                || !player.hasEffect(MobEffects.LEVITATION) && wings(player) != null;
    }

    /** The wings passive of the player, if any. */
    @Nullable
    public static WingsAbility wings(ServerPlayer player) {
        for (AbilityState.Entry entry : state(player).entries) {
            if (entry.ability() instanceof WingsAbility wings) {
                return wings;
            }
        }
        return null;
    }

    /** A modifier on the player's {@code attribute} for {@code duration} ticks; the same id replaces the old one. */
    public static void addTimedAttribute(ServerPlayer player, Holder<Attribute> attribute, AttributeModifier modifier, int duration) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        instance.removeModifier(modifier.id());
        instance.addTransientModifier(modifier);
        AbilityState state = state(player);
        state.timedAttributes.removeIf(timed -> timed.id().equals(modifier.id()));
        state.timedAttributes.add(new AbilityState.TimedAttribute(attribute, modifier.id(), player.level().getGameTime() + duration));
    }

    /** Ends everything that only lasts while the player keeps playing: after respawn and dimension changes. */
    public static void clearRuntime(ServerPlayer player) {
        AbilityState state = state(player);
        for (AbilityState.TimedAttribute timed : state.timedAttributes) {
            AttributeInstance instance = player.getAttribute(timed.attribute());
            if (instance != null) {
                instance.removeModifier(timed.id());
            }
        }
        state.timedAttributes.clear();
        for (AbilityState.Temporary temporary : state.temporary) {
            state.entries.removeAll(temporary.entries());
        }
        state.temporary.clear();
        state.clearRuntime();
    }

    /** How far {@code looker} notices {@code player}, as a multiplier of its normal range: 0 while concealed. */
    public static double detectionMultiplier(ServerPlayer player, @Nullable Entity looker) {
        if (!CharacterService.get(player).created()) {
            return 1;
        }
        if (Concealment.isConcealed(player)) {
            return 0;
        }
        double multiplier = 1;
        for (AbilityState.Entry entry : state(player).entries) {
            multiplier *= entry.ability().detectionMultiplier(new AbilityContext(player, entry.path(), looker, null, 0));
        }
        return multiplier;
    }

    public static boolean any(ServerPlayer player, Predicate<PassiveAbility> test) {
        if (!CharacterService.get(player).created()) {
            return false;
        }
        for (AbilityState.Entry entry : state(player).entries) {
            if (test.test(entry.ability())) {
                return true;
            }
        }
        return false;
    }

    public static boolean accurateProjectiles(ServerPlayer player) {
        for (AbilityState.Entry entry : state(player).entries) {
            if (entry.ability().accurateProjectiles(AbilityContext.of(player, entry.path()))) {
                return true;
            }
        }
        return false;
    }

    public static float ammoSaveChance(ServerPlayer player) {
        float chance = 0;
        for (AbilityState.Entry entry : state(player).entries) {
            chance = Math.max(chance, entry.ability().ammoSaveChance());
        }
        return chance;
    }

    public static int lootingBonus(ServerPlayer player) {
        int bonus = 0;
        for (AbilityState.Entry entry : state(player).entries) {
            bonus += entry.ability().lootingBonus();
        }
        return bonus;
    }

    public static float forgedArmorToughness(ServerPlayer player) {
        float bonus = 0;
        for (AbilityState.Entry entry : state(player).entries) {
            bonus += entry.ability().forgedArmorToughness();
        }
        return bonus;
    }

    public static float forgedAttackDamage(ServerPlayer player) {
        float bonus = 0;
        for (AbilityState.Entry entry : state(player).entries) {
            bonus += entry.ability().forgedAttackDamage();
        }
        return bonus;
    }

    public static double anvilCostMultiplier(ServerPlayer player) {
        double multiplier = 1;
        for (AbilityState.Entry entry : state(player).entries) {
            multiplier *= entry.ability().anvilCostMultiplier();
        }
        return multiplier;
    }

    public static double anvilRepairBonus(ServerPlayer player) {
        double bonus = 0;
        for (AbilityState.Entry entry : state(player).entries) {
            bonus += entry.ability().anvilRepairBonus();
        }
        return bonus;
    }

    public static boolean blocksFoodEffect(ServerPlayer player, ItemStack food, Holder<MobEffect> effect) {
        return any(player, ability -> ability.blocksFoodEffect(food, effect));
    }

    /**
     * A melee hit of {@code player} on {@code target}: whether it is critical (an imbue may force it) and the factor its
     * damage is multiplied by when it is (vanilla 1.5, its bonus scaled by critical abilities).
     */
    public static Critical critical(ServerPlayer player, Entity target, boolean vanilla) {
        if (!CharacterService.get(player).created()) {
            return new Critical(vanilla, 1.5F);
        }
        AbilityState state = state(player);
        AbilityState.Imbue imbue = state.imbue;
        boolean critical = vanilla || imbue != null && imbue.forceCritical() && imbue.until() > player.level().getGameTime();
        float bonus = 1;
        for (AbilityState.Entry entry : state.entries) {
            bonus *= entry.ability().criticalMultiplier(new AbilityContext(player, entry.path(), target, null, 0));
        }
        return new Critical(critical, 1 + 0.5F * bonus);
    }

    public record Critical(boolean critical, float multiplier) {
    }

    public static void redirect(ServerPlayer player, double radius, float fraction, int duration) {
        state(player).redirect = new AbilityState.Redirect(radius, fraction, player.level().getGameTime() + duration);
    }

    /** Runs {@code trigger} for every trigger ability of the player. */
    public static void fire(ServerPlayer player, Identifier trigger, @Nullable Entity target, @Nullable DamageSource source, float amount) {
        if (!CharacterService.get(player).created()) {
            return;
        }
        for (AbilityState.Entry entry : List.copyOf(state(player).entries)) {
            entry.ability().onTrigger(entry.key(), trigger, new AbilityContext(player, entry.path(), target, source, amount));
        }
    }

    // Damage

    /** The damage {@code victim} takes after outgoing, incoming, timed, imbue and redirect modifiers. */
    public static float modifyDamage(LivingEntity victim, DamageSource source, float amount) {
        if (amount <= 0 || redirecting || !(victim.level() instanceof ServerLevel level)) {
            return amount;
        }
        long time = level.getGameTime();
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != victim && CharacterService.get(attacker).created()) {
            AbilityState state = state(attacker);
            AbilityState.Imbue imbue = state.imbue;
            Concealment.attacked(attacker);
            amount = Projectiles.onHit(victim, source, amount);
            if (imbue != null && imbue.until() > time && !isSkillDamage() && source.getDirectEntity() == attacker && source.is(DamageTypes.PLAYER_ATTACK)) {
                amount *= imbue.multiplier();
                AbilityActions.runAll(imbue.onHit(), new AbilityContext(attacker, imbue.path(), victim, source, amount));
                if (imbue.hitsLeft()[0] > 0 && --imbue.hitsLeft()[0] == 0) {
                    state.imbue = null;
                }
            }
            for (AbilityState.Entry entry : state.entries) {
                amount = entry.ability().modifyOutgoingDamage(new AbilityContext(attacker, entry.path(), victim, source, amount), amount);
            }
            amount *= timedMultiplier(state, false, time);
            amount = elementHit(attacker, state, victim, source, amount, time);
        }
        if (victim instanceof ServerPlayer player && CharacterService.get(player).created()) {
            AbilityState state = state(player);
            if (state.landing != null && state.landing.spec().noFallDamage() && source.is(DamageTypeTags.IS_FALL)) {
                return 0;
            }
            for (AbilityState.Entry entry : state.entries) {
                amount = entry.ability().modifyIncomingDamage(new AbilityContext(player, entry.path(), source.getEntity(), source, amount), amount);
            }
            amount *= timedMultiplier(state, true, time);
            source.typeHolder().unwrapKey().ifPresent(key -> state.recentDamage.put(key, time));
            for (AbilityState.Entry entry : List.copyOf(state.entries)) {
                amount = entry.ability().absorbDamage(new AbilityContext(player, entry.path(), source.getEntity(), source, amount), amount);
            }
            rememberArmor(player, state, time);
        }
        return redirect(level, victim, Marks.damage(victim, amount), time);
    }

    private static float timedMultiplier(AbilityState state, boolean incoming, long time) {
        float multiplier = 1;
        for (AbilityState.TimedModifier modifier : state.timedModifiers) {
            if (modifier.incoming() == incoming && modifier.until() > time) {
                multiplier *= modifier.multiplier();
            }
        }
        return multiplier;
    }

    private static float redirect(ServerLevel level, LivingEntity victim, float amount, long time) {
        for (ServerPlayer guard : level.players()) {
            AbilityState.Redirect redirect = state(guard).redirect;
            if (redirect == null || redirect.until() <= time || guard == victim || !guard.isAlive()
                    || guard.distanceTo(victim) > redirect.radius() || !Allies.isAlly(guard, victim)) {
                continue;
            }
            float moved = amount * redirect.fraction();
            redirecting = true;
            try {
                guard.hurtServer(level, guard.damageSources().generic(), moved);
            } finally {
                redirecting = false;
            }
            return amount - moved;
        }
        return amount;
    }

    // Shields

    public static void shieldBlocked(ServerPlayer player, DamageSource source) {
        AbilityState state = state(player);
        state.shieldBlockTick = player.level().getGameTime();
        state.shieldDisableSeconds = source.getDirectEntity() instanceof LivingEntity attacker ? attacker.getSecondsToDisableBlocking() : 0;
        fire(player, AbilityTriggers.ON_SHIELD_BLOCK, source.getEntity(), source, 0);
    }

    public static void scaleShieldCooldown(ServerPlayer player, float multiplier) {
        AbilityState state = state(player);
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            BlocksAttacks blocks = stack.get(DataComponents.BLOCKS_ATTACKS);
            if (blocks != null && player.getCooldowns().isOnCooldown(stack)) {
                int ticks = Math.round(state.shieldDisableSeconds * 20 * blocks.disableCooldownScale());
                player.getCooldowns().addCooldown(stack, Math.max(1, Math.round(ticks * multiplier)));
            }
        }
    }

    private static boolean shieldOnCooldown(ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.has(DataComponents.BLOCKS_ATTACKS) && player.getCooldowns().isOnCooldown(stack)) {
                return true;
            }
        }
        return false;
    }

    // Ticking

    public static void tick(ServerPlayer player) {
        CharacterData data = CharacterService.get(player);
        AbilityState state = data.abilities;
        long time = player.level().getGameTime();
        for (AbilityState.Entry entry : List.copyOf(state.entries)) {
            entry.ability().tick(entry.key(), AbilityContext.of(player, entry.path()));
        }
        if (time % CONDITION_INTERVAL == 0) {
            refreshConditionals(player);
        }
        boolean onCooldown = shieldOnCooldown(player);
        if (onCooldown && !state.shieldOnCooldown && time - state.shieldBlockTick <= 2) {
            fire(player, AbilityTriggers.ON_SHIELD_DISABLED, null, null, 0);
        }
        state.shieldOnCooldown = onCooldown;
        state.timedModifiers.removeIf(modifier -> modifier.until() <= time);
        if (state.imbue != null && state.imbue.until() <= time) {
            state.imbue = null;
        }
        if (state.redirect != null && state.redirect.until() <= time) {
            state.redirect = null;
        }
        state.recentDamage.values().removeIf(tick -> time - tick > 1200);
        Vec3 position = player.position();
        state.stillTicks = state.lastPosition != null && state.lastPosition.distanceToSqr(position) < 1.0E-4 ? state.stillTicks + 1 : 0;
        state.lastPosition = position;
        state.timedAttributes.removeIf(timed -> {
            if (timed.until() > time) {
                return false;
            }
            AttributeInstance instance = player.getAttribute(timed.attribute());
            if (instance != null) {
                instance.removeModifier(timed.id());
            }
            return true;
        });
        if (state.projectileImbue != null && state.projectileImbue.until() <= time) {
            state.projectileImbue = null;
        }
        tickLanding(player, state, time);
        tickGlide(player, state, time);
        state.temporary.removeIf(temporary -> {
            if (temporary.until() > time) {
                return false;
            }
            state.entries.removeAll(temporary.entries());
            return true;
        });
    }

    /** Ticks the player stood still in a row. */
    public static int stillTicks(ServerPlayer player) {
        return state(player).stillTicks;
    }

    private static void tickLanding(ServerPlayer player, AbilityState state, long time) {
        AbilityState.Landing landing = state.landing;
        if (landing == null) {
            return;
        }
        long age = time - landing.start();
        landing.peakY()[0] = Math.max(landing.peakY()[0], player.getY());
        if (age < 3 || !player.onGround() && !player.isInWater()) {
            if (age > LANDING_TIMEOUT) {
                state.landing = null;
            }
            return;
        }
        state.landing = null;
        MovementSkill.Landing spec = landing.spec();
        float bonus = Math.min(spec.maxBonus(), (float) Math.max(0, landing.peakY()[0] - player.getY()) * spec.damagePerBlock());
        AbilityContext base = AbilityContext.of(player, landing.path());
        for (LivingEntity target : spec.targets().around(player, spec.radius())) {
            AbilityActions.runAll(spec.actions(), base.withTarget(target));
            if (bonus > 0 && target != player && target.isAlive()) {
                skillDamage(() -> target.hurtServer(player.level(), new DamageSource(
                        MythboundDamageTypes.holder(player.level(), MythboundDamageTypes.SKILL), player), bonus));
            }
        }
    }

    private static void tickGlide(ServerPlayer player, AbilityState state, long time) {
        AbilityState.Glide glide = state.glide;
        if (glide == null) {
            return;
        }
        if (glide.cooldown()[0] < 0) {
            glide.cooldown()[0] = CharacterService.cooldown(player, glide.path(), glide.node());
        }
        long age = time - glide.start();
        if (age >= GLIDE_START && (player.onGround() || player.isInWater() || age > GLIDE_START + 2 && !player.isFallFlying())) {
            state.glide = null;
            player.stopFallFlying();
            CharacterService.setCooldown(player, glide.path(), glide.node(), glide.cooldown()[0]);
            return;
        }
        if (age == GLIDE_START && !player.isFallFlying()) {
            player.startFallFlying();
        }
        CharacterService.setCooldown(player, glide.path(), glide.node(), glide.cooldown()[0]);
    }

    /** Adds or removes modifiers and effects whose condition changed; a change sends the new stats to the player. */
    public static void refreshConditionals(ServerPlayer player) {
        AbilityState state = state(player);
        boolean changed = false;
        for (AbilityState.ConditionalModifier modifier : state.conditionalModifiers) {
            AttributeInstance instance = player.getAttribute(modifier.attribute());
            if (instance == null) {
                continue;
            }
            boolean active = modifier.condition().test(AbilityContext.of(player, modifier.path()));
            Identifier id = modifier.modifier().id();
            if (active && !instance.hasModifier(id)) {
                instance.addTransientModifier(modifier.modifier());
                state.activeConditionalModifiers.add(id);
                changed = true;
            } else if (!active && instance.hasModifier(id)) {
                instance.removeModifier(id);
                state.activeConditionalModifiers.remove(id);
                changed = true;
            }
        }
        for (AbilityState.ConditionalEffect effect : state.conditionalEffects) {
            boolean active = effect.condition().test(AbilityContext.of(player, effect.path()));
            if (active) {
                MobEffectInstance current = player.getEffect(effect.effect());
                if (current == null || current.getDuration() < CONDITIONAL_EFFECT_DURATION / 2) {
                    player.addEffect(new MobEffectInstance(effect.effect(), CONDITIONAL_EFFECT_DURATION, effect.amplifier(), true, effect.showIcon(), effect.showIcon()));
                }
                state.activeConditionalEffects.add(effect.effect());
            } else if (state.activeConditionalEffects.remove(effect.effect())) {
                player.removeEffect(effect.effect());
            }
        }
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
        if (changed) {
            CharacterService.sync(player);
        }
    }

    // Values summed or multiplied over all passives

    public static double tradeDiscount(ServerPlayer player) {
        double discount = 0;
        for (AbilityState.Entry entry : state(player).entries) {
            discount += entry.ability().tradeDiscount();
        }
        return Math.min(0.9, discount);
    }

    public static double exhaustionMultiplier(ServerPlayer player) {
        double multiplier = 1;
        for (AbilityState.Entry entry : state(player).entries) {
            multiplier *= entry.ability().exhaustionMultiplier();
        }
        return multiplier;
    }

    public static double nutritionMultiplier(ServerPlayer player, ItemStack food) {
        double multiplier = 1;
        for (AbilityState.Entry entry : state(player).entries) {
            multiplier *= entry.ability().nutritionMultiplier(food);
        }
        return multiplier;
    }

    public static double saturationMultiplier(ServerPlayer player, ItemStack food) {
        double multiplier = 1;
        for (AbilityState.Entry entry : state(player).entries) {
            multiplier *= entry.ability().saturationMultiplier(food);
        }
        return multiplier;
    }

    // M2c: casting, elements, death, sunlight, void, armor, temporary passives

    public static float resource(ServerPlayer player, PathType path) {
        return CharacterService.resource(player, path);
    }

    /** Whether a skill paid from {@code path}'s resource is free this time (free cast chances of that path add up). */
    public static boolean freeCast(ServerPlayer player, PathType path) {
        float chance = 0;
        for (AbilityState.Entry entry : state(player).entries) {
            if (entry.path() == path) {
                chance += entry.ability().freeCastChance();
            }
        }
        if (chance <= 0 || player.getRandom().nextFloat() >= chance) {
            return false;
        }
        player.level().sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.4, 0.6, 0.4, 0.5);
        return true;
    }

    /**
     * A skill with {@code element} is being used: skill damage from now on, for a moment, counts as that element.
     * Returns the element state before, for {@link #uncast} when the skill does nothing after all.
     */
    public static AbilityState.ElementMemory cast(ServerPlayer player, Optional<String> element) {
        AbilityState state = state(player);
        AbilityState.ElementMemory before = new AbilityState.ElementMemory(state.lastElement, state.elementCast);
        if (element.isEmpty()) {
            return before;
        }
        ElementMasteryAbility mastery = mastery(state);
        if (mastery != null) {
            boolean switched = state.lastElement != null && !state.lastElement.equals(element.get());
            state.elementCast = new AbilityState.ElementCast(element.get(), switched ? mastery.switchMultiplier() : 1,
                    player.level().getGameTime() + mastery.window());
        }
        state.lastElement = element.get();
        return before;
    }

    public static void uncast(ServerPlayer player, AbilityState.ElementMemory before) {
        AbilityState state = state(player);
        state.lastElement = before.lastElement();
        state.elementCast = before.cast();
    }

    @Nullable
    private static ElementMasteryAbility mastery(AbilityState state) {
        for (AbilityState.Entry entry : state.entries) {
            if (entry.ability() instanceof ElementMasteryAbility mastery) {
                return mastery;
            }
        }
        return null;
    }

    private static float elementHit(ServerPlayer attacker, AbilityState state, LivingEntity victim, DamageSource source, float amount, long time) {
        AbilityState.ElementCast cast = state.elementCast;
        if (cast == null || cast.until() <= time || !isSkillDamage()) {
            return amount;
        }
        for (AbilityState.Entry entry : state.entries) {
            if (entry.ability() instanceof ElementMasteryAbility mastery) {
                AbilityActions.runAll(mastery.effects().getOrDefault(cast.element(), List.of()),
                        new AbilityContext(attacker, entry.path(), victim, source, amount));
            }
        }
        return amount * cast.multiplier();
    }

    /**
     * Damage would kill {@code player}: a death prevention passive off cooldown keeps them alive. Damage that bypasses
     * invulnerability is never prevented, and a death protection item in hand (a Totem of Undying) goes first.
     */
    public static boolean preventDeath(ServerPlayer player, DamageSource source) {
        if (!CharacterService.get(player).created() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            if (player.getItemInHand(hand).has(DataComponents.DEATH_PROTECTION)) {
                return false;
            }
        }
        AbilityState state = state(player);
        long time = player.level().getGameTime();
        for (AbilityState.Entry entry : state.entries) {
            if (entry.ability() instanceof DeathPreventionAbility prevention) {
                String key = entry.path().getSerializedName() + ":" + entry.key();
                if (state.triggerCooldowns.getOrDefault(key, Long.MIN_VALUE) > time) {
                    continue;
                }
                state.triggerCooldowns.put(key, time + prevention.cooldown());
                player.setHealth(Math.min(player.getMaxHealth(), prevention.health()));
                AbilityActions.runAll(prevention.actions(), AbilityContext.of(player, entry.path()));
                return true;
            }
        }
        return false;
    }

    /** Daylight burning: counts the time in the sun; {@code true} on a tick where an undead mob would catch fire. */
    public static boolean sunBurnTick(ServerPlayer player, boolean inSun) {
        AbilityState state = state(player);
        state.sunExposure = inSun ? state.sunExposure + 1 : 0;
        if (!inSun || player.isCreative() || player.isSpectator()) {
            return false;
        }
        int delay = 0;
        for (AbilityState.Entry entry : state.entries) {
            if (entry.ability() instanceof SunlightAbility.Tolerance tolerance) {
                delay = Math.max(delay, tolerance.delay());
            }
        }
        float brightness = StateConditions.brightness(player);
        return state.sunExposure >= delay && player.getRandom().nextFloat() * 30.0F < (brightness - 0.4F) * 2.0F;
    }

    /** Stores where the player last stood on solid ground (every 10 ticks). */
    public static void rememberSafeGround(ServerPlayer player) {
        if (player.tickCount % 10 == 0 && player.onGround() && !player.isInLiquid() && !player.isPassenger()
                && player.getY() > player.level().getMinY()) {
            AbilityState state = state(player);
            state.safeGround = player.position();
            state.safeDimension = player.level().dimension();
        }
    }

    /** Takes the player out of the void to their last safe ground; {@code false} on cooldown or without one. */
    public static boolean rescueFromVoid(ServerPlayer player, String key, int cooldown) {
        AbilityState state = state(player);
        long time = player.level().getGameTime();
        if (state.safeGround == null || !player.level().dimension().equals(state.safeDimension)
                || state.triggerCooldowns.getOrDefault(key, Long.MIN_VALUE) > time) {
            return false;
        }
        state.triggerCooldowns.put(key, time + cooldown);
        Vec3 to = state.safeGround;
        player.teleportTo(to.x, to.y, to.z);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.hurtMarked = true;
        player.level().sendParticles(ParticleTypes.PORTAL, to.x, to.y + 1, to.z, 40, 0.5, 1.0, 0.5, 0.2);
        player.level().playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    /** Before armor takes durability: remembers the damage of worn armor pieces that may be spared. */
    private static void rememberArmor(ServerPlayer player, AbilityState state, long time) {
        state.armorDamage.clear();
        for (EquipmentSlot slot : EquipmentSlotGroup.ARMOR) {
            ItemStack armor = player.getItemBySlot(slot);
            if (armor.isDamageableItem() && armorSaveChance(state, armor) > 0) {
                state.armorDamage.put(slot, armor.getDamageValue());
            }
        }
        state.armorDamageTick = time;
    }

    private static float armorSaveChance(AbilityState state, ItemStack armor) {
        float chance = 0;
        for (AbilityState.Entry entry : state.entries) {
            chance = Math.max(chance, entry.ability().armorSaveChance(armor));
        }
        return chance;
    }

    /** After the hit: armor remembered before it keeps its old durability with its save chance. */
    public static void spareArmor(ServerPlayer player) {
        AbilityState state = state(player);
        if (state.armorDamageTick != player.level().getGameTime()) {
            return;
        }
        state.armorDamage.forEach((slot, damage) -> {
            ItemStack armor = player.getItemBySlot(slot);
            if (armor.isDamageableItem() && armor.getDamageValue() > damage && player.getRandom().nextFloat() < armorSaveChance(state, armor)) {
                armor.setDamageValue(damage);
            }
        });
        state.armorDamage.clear();
    }

    /** Gives the player {@code abilities} for {@code duration} ticks; the same node replaces its earlier ones. */
    public static void addTemporary(ServerPlayer player, PathType path, String node, List<PassiveAbility> abilities, int duration) {
        AbilityState state = state(player);
        state.temporary.removeIf(temporary -> {
            if (temporary.path() == path && temporary.node().equals(node)) {
                state.entries.removeAll(temporary.entries());
                return true;
            }
            return false;
        });
        List<AbilityState.Entry> entries = new ArrayList<>();
        for (int i = 0; i < abilities.size(); i++) {
            entries.add(new AbilityState.Entry(path, "temporary/" + node + "/" + i, abilities.get(i)));
        }
        state.entries.addAll(entries);
        state.temporary.add(new AbilityState.Temporary(path, node, entries, player.level().getGameTime() + duration));
    }

    /** After the passives are rebuilt: the temporary ones still running come back. */
    public static void restoreTemporary(ServerPlayer player) {
        AbilityState state = state(player);
        for (AbilityState.Temporary temporary : state.temporary) {
            state.entries.addAll(temporary.entries());
        }
    }

    /** A living entity died: players nearby hear of it ({@code on_nearby_death}). */
    public static void nearbyDeath(LivingEntity victim, DamageSource source) {
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (player != victim && player.distanceToSqr(victim) <= 32 * 32) {
                fire(player, AbilityTriggers.ON_NEARBY_DEATH, victim, source, 0);
            }
        }
    }

    /** The lava swim passive of the player, if any. */
    @Nullable
    public static LavaSwimAbility lavaSwim(ServerPlayer player) {
        for (AbilityState.Entry entry : state(player).entries) {
            if (entry.ability() instanceof LavaSwimAbility swim) {
                return swim;
            }
        }
        return null;
    }

    public static int enchantCostReduction(ServerPlayer player) {
        int reduction = 0;
        for (AbilityState.Entry entry : state(player).entries) {
            reduction += entry.ability().enchantCostReduction();
        }
        return reduction;
    }
}
