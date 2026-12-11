package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.character.CharacterService;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** How mobs treat players with mob relation passives: neutral undead, hostile golems, mobs that keep away. */
public final class MobRelations {
    /** How long a mob the player hit may fight back although it is neutral. */
    public static final int PROVOKE_TICKS = 600;
    private static final double CALM_RANGE = 24;

    private MobRelations() {
    }

    /** {@code attacker} hurt {@code victim}: a neutral mob may now fight back for a while. */
    public static void hurt(ServerPlayer attacker, LivingEntity victim) {
        if (victim instanceof Mob) {
            AbilityRuntime.state(attacker).provoked.put(victim, attacker.level().getGameTime());
        }
    }

    /** {@code false} when {@code mob} must not take {@code target} as its target (target change events and polling). */
    public static boolean allowTarget(LivingEntity mob, @Nullable LivingEntity target) {
        if (!(mob instanceof Mob attacker) || !(target instanceof ServerPlayer player) || !CharacterService.get(player).created()) {
            return true;
        }
        return !neutral(player, attacker) || provoked(player, attacker);
    }

    private static boolean neutral(ServerPlayer player, Mob mob) {
        for (var entry : AbilityRuntime.state(player).entries) {
            PassiveAbility ability = entry.ability();
            if (ability.ignoredBy(mob) || mob instanceof EnderMan && ability.stareImmune()) {
                return true;
            }
        }
        return false;
    }

    private static boolean provoked(ServerPlayer player, Entity mob) {
        Long tick = AbilityRuntime.state(player).provoked.get(mob);
        return tick != null && player.level().getGameTime() - tick < PROVOKE_TICKS;
    }

    /** Neutral mobs around {@code player} that target it without being provoked lose it as target. */
    public static void calm(ServerPlayer player) {
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, new AABB(player.position(), player.position()).inflate(CALM_RANGE),
                mob -> mob.isAlive() && targets(mob, player))) {
            if (!allowTarget(mob, player)) {
                mob.setTarget(null);
                if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) {
                    mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
                }
                if (mob instanceof NeutralMob angry && angry.getPersistentAngerTarget() != null && angry.getPersistentAngerTarget().matches(player)) {
                    angry.stopBeingAngry();
                }
            }
        }
    }

    private static boolean targets(Mob mob, ServerPlayer player) {
        return mob.getTarget() == player || mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                && mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == player;
    }

    /** Mobs of {@code entities} within {@code radius} that see the player and can attack it make it their target. */
    public static void provoke(ServerPlayer player, IdOrTagList<EntityType<?>> entities, double radius) {
        if (player.isCreative() || player.isSpectator()) {
            return;
        }
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, new AABB(player.position(), player.position()).inflate(radius),
                mob -> mob.isAlive() && mob.getTarget() == null && matches(entities, mob) && mob.canAttack(player) && mob.hasLineOfSight(player))) {
            mob.setTarget(player);
        }
    }

    /** Mobs of {@code entities} within {@code radius} drop the player as target and keep away; creepers stop swelling. */
    public static void scare(ServerPlayer player, IdOrTagList<EntityType<?>> entities, double radius) {
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, new AABB(player.position(), player.position()).inflate(radius),
                mob -> mob.isAlive() && matches(entities, mob))) {
            if (mob.getTarget() == player) {
                mob.setTarget(null);
            }
            if (mob instanceof Creeper creeper) {
                creeper.setSwellDir(-1);
            }
            if (mob instanceof PathfinderMob walker && walker.getNavigation().isDone()) {
                Vec3 away = DefaultRandomPos.getPosAway(walker, 16, 7, player.position());
                if (away != null) {
                    walker.getNavigation().moveTo(away.x, away.y, away.z, 1.2);
                }
            }
        }
    }

    private static boolean matches(IdOrTagList<EntityType<?>> entities, Mob mob) {
        return entities.matches(BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(mob.getType()));
    }
}
