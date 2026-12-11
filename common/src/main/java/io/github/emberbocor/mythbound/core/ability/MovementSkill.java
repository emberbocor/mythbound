package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * {@code mythbound:movement}: {@code dash} (forward along the ground), {@code leap} (where the player looks),
 * {@code teleport} (up to {@code distance} blocks, stopping before walls), {@code pull} (the first matching entity in
 * view comes to the player), {@code behind_target} (to the back of the entity in view, facing it), {@code back}
 * (a jump away from where the player looks) or {@code dive} (straight down, only in the air). Dash and pull hit
 * entities within {@code distance} that match {@code targets}, {@code back} hits them around the starting point and
 * {@code behind_target} hits its target: {@code hit} = {@code first}, {@code all} or {@code none}; {@code on_hit}
 * actions run with the hit entity as target. {@code actions} run on the player. {@code on_land} runs once the player
 * lands again.
 */
public record MovementSkill(Mode mode, double strength, double lift, double distance, Hit hit, TargetFilter targets,
                            List<AbilityAction> onHit, List<AbilityAction> actions, Optional<Landing> onLand) implements ActiveSkill {
    public static final MapCodec<MovementSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Mode.CODEC.fieldOf("mode").forGetter(MovementSkill::mode),
            Codec.doubleRange(0, 10).optionalFieldOf("strength", 1.5).forGetter(MovementSkill::strength),
            Codec.doubleRange(0, 5).optionalFieldOf("lift", 0.2).forGetter(MovementSkill::lift),
            Codec.doubleRange(0, 64).optionalFieldOf("distance", 5.0).forGetter(MovementSkill::distance),
            Hit.CODEC.optionalFieldOf("hit", Hit.FIRST).forGetter(MovementSkill::hit),
            TargetFilter.CODEC.optionalFieldOf("targets", TargetFilter.ENEMIES).forGetter(MovementSkill::targets),
            AbilityActions.LIST.optionalFieldOf("on_hit", List.of()).forGetter(MovementSkill::onHit),
            AbilityActions.LIST.optionalFieldOf("actions", List.of()).forGetter(MovementSkill::actions),
            Landing.CODEC.optionalFieldOf("on_land").forGetter(MovementSkill::onLand)
    ).apply(instance, MovementSkill::new));

    @Override
    public MapCodec<MovementSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        ServerPlayer player = context.player();
        Vec3 look = player.getLookAngle();
        switch (mode) {
            case DASH -> {
                Vec3 forward = Aim.forward(player);
                List<LivingEntity> hits = hits(player, player.getBoundingBox().expandTowards(forward.scale(distance)).inflate(0.5));
                boolean stopped = hit == Hit.FIRST && !hits.isEmpty();
                push(player, new Vec3(forward.x * strength * (stopped ? 0.4 : 1), lift, forward.z * strength * (stopped ? 0.4 : 1)));
                runOnHit(context, hits);
            }
            case LEAP -> push(player, look.scale(strength).add(0, lift, 0));
            case BACK -> {
                Vec3 back = Aim.forward(player).scale(-strength);
                List<LivingEntity> hits = hits(player, player.getBoundingBox().inflate(distance));
                push(player, new Vec3(back.x, lift, back.z));
                runOnHit(context, hits);
            }
            case DIVE -> {
                if (player.onGround() || player.isInWater()) {
                    return false;
                }
                Vec3 forward = Aim.forward(player).scale(0.3);
                push(player, new Vec3(forward.x, -strength, forward.z));
            }
            case TELEPORT -> {
                Vec3 eye = player.getEyePosition();
                Vec3 end = context.level().clip(new ClipContext(eye, eye.add(look.scale(distance)), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, player)).getLocation().subtract(look.scale(0.5));
                Vec3 feet = new Vec3(end.x, end.y - player.getEyeHeight(), end.z);
                for (int step = 0; step < 8 && !free(player, feet); step++) {
                    feet = feet.subtract(look.scale(0.5));
                }
                if (feet.distanceToSqr(player.position()) < 1) {
                    return false;
                }
                player.teleportTo(feet.x, feet.y, feet.z);
                player.resetFallDistance();
            }
            case BEHIND_TARGET -> {
                LivingEntity target = Aim.entity(player, distance, targets);
                if (target == null || !behind(player, target)) {
                    return false;
                }
                runOnHit(context, List.of(target));
            }
            case PULL -> {
                Vec3 eye = player.getEyePosition();
                Vec3 end = eye.add(look.scale(distance));
                List<LivingEntity> hits = hits(player, player.getBoundingBox().expandTowards(look.scale(distance)).inflate(1))
                        .stream().filter(entity -> entity.getBoundingBox().inflate(0.3).clip(eye, end).isPresent()).toList();
                if (hits.isEmpty()) {
                    return false;
                }
                for (LivingEntity target : hit == Hit.ALL ? hits : hits.subList(0, 1)) {
                    Vec3 toward = player.position().subtract(target.position()).normalize().scale(strength);
                    target.setDeltaMovement(toward.x, lift, toward.z);
                    target.hurtMarked = true;
                }
                runOnHit(context, hits);
            }
        }
        AbilityActions.runAll(actions, context.ability().withTarget(player));
        onLand.ifPresent(landing -> AbilityRuntime.expectLanding(player, context.path(), landing));
        return true;
    }

    private static void push(ServerPlayer player, Vec3 movement) {
        player.setDeltaMovement(movement);
        player.hurtMarked = true;
    }

    private static boolean free(ServerPlayer player, Vec3 feet) {
        return player.level().noCollision(player, player.getBoundingBox().move(feet.subtract(player.position())));
    }

    /** Teleports behind {@code target} (its back, else its far side seen from the player), facing it. */
    private static boolean behind(ServerPlayer player, LivingEntity target) {
        double gap = target.getBbWidth() / 2 + player.getBbWidth() / 2 + 0.4;
        Vec3 facing = Vec3.directionFromRotation(0, target.getYRot()).multiply(1, 0, 1);
        Vec3 away = target.position().subtract(player.position()).multiply(1, 0, 1);
        for (Vec3 direction : List.of(facing.scale(-1), away)) {
            if (direction.lengthSqr() < 1.0E-4) {
                continue;
            }
            Vec3 feet = target.position().add(direction.normalize().scale(gap));
            if (free(player, feet)) {
                Vec3 toTarget = target.position().subtract(feet);
                float yaw = (float) Math.toDegrees(Math.atan2(-toTarget.x, toTarget.z));
                player.teleportTo(player.level(), feet.x, feet.y, feet.z, Set.of(), yaw, player.getXRot(), false);
                player.resetFallDistance();
                return true;
            }
        }
        return false;
    }

    private List<LivingEntity> hits(ServerPlayer player, AABB area) {
        if (hit == Hit.NONE) {
            return List.of();
        }
        return player.level().getEntitiesOfClass(LivingEntity.class, area, entity -> entity != player && targets.matches(player, entity))
                .stream().sorted(Comparator.comparingDouble(entity -> entity.distanceToSqr(player))).toList();
    }

    private void runOnHit(Context context, List<LivingEntity> hits) {
        AbilityContext base = context.ability();
        for (LivingEntity target : hit == Hit.ALL ? hits : hits.stream().limit(1).toList()) {
            AbilityActions.runAll(onHit, base.withTarget(target));
        }
    }

    /**
     * Runs when the player lands: {@code actions} on every entity within {@code radius} matching {@code targets}, plus
     * {@code damage_per_block} skill damage per block fallen (up to {@code max_bonus}). With {@code no_fall_damage}
     * the landing deals no fall damage to the player.
     */
    public record Landing(double radius, TargetFilter targets, List<AbilityAction> actions, float damagePerBlock, float maxBonus,
                          boolean noFallDamage) {
        public static final Codec<Landing> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.doubleRange(0, 32).optionalFieldOf("radius", 3.0).forGetter(Landing::radius),
                TargetFilter.CODEC.optionalFieldOf("targets", TargetFilter.ENEMIES).forGetter(Landing::targets),
                AbilityActions.LIST.optionalFieldOf("actions", List.of()).forGetter(Landing::actions),
                Codec.floatRange(0, 100).optionalFieldOf("damage_per_block", 0f).forGetter(Landing::damagePerBlock),
                Codec.floatRange(0, 1000).optionalFieldOf("max_bonus", 0f).forGetter(Landing::maxBonus),
                Codec.BOOL.optionalFieldOf("no_fall_damage", true).forGetter(Landing::noFallDamage)
        ).apply(instance, Landing::new));
    }

    public enum Mode implements StringRepresentable {
        DASH, LEAP, TELEPORT, PULL, BEHIND_TARGET, BACK, DIVE;

        public static final Codec<Mode> CODEC = StringRepresentable.fromEnum(Mode::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Hit implements StringRepresentable {
        FIRST, ALL, NONE;

        public static final Codec<Hit> CODEC = StringRepresentable.fromEnum(Hit::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
