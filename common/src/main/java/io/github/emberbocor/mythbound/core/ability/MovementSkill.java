package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * {@code mythbound:movement}: {@code dash} (forward along the ground), {@code leap} (where the player looks),
 * {@code teleport} (up to {@code distance} blocks, stopping before walls) or {@code pull} (the first matching entity in
 * view comes to the player). Dash and pull hit entities within {@code distance} that match {@code targets}:
 * {@code hit} = {@code first}, {@code all} or {@code none}; {@code on_hit} actions run with the hit entity as target.
 */
public record MovementSkill(Mode mode, double strength, double lift, double distance, Hit hit, TargetFilter targets,
                            List<AbilityAction> onHit) implements ActiveSkill {
    public static final MapCodec<MovementSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Mode.CODEC.fieldOf("mode").forGetter(MovementSkill::mode),
            Codec.doubleRange(0, 10).optionalFieldOf("strength", 1.5).forGetter(MovementSkill::strength),
            Codec.doubleRange(0, 5).optionalFieldOf("lift", 0.2).forGetter(MovementSkill::lift),
            Codec.doubleRange(0, 64).optionalFieldOf("distance", 5.0).forGetter(MovementSkill::distance),
            Hit.CODEC.optionalFieldOf("hit", Hit.FIRST).forGetter(MovementSkill::hit),
            TargetFilter.CODEC.optionalFieldOf("targets", TargetFilter.ENEMIES).forGetter(MovementSkill::targets),
            AbilityActions.LIST.optionalFieldOf("on_hit", List.of()).forGetter(MovementSkill::onHit)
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
                Vec3 forward = new Vec3(look.x, 0, look.z);
                forward = forward.lengthSqr() < 1.0E-4 ? Vec3.ZERO : forward.normalize();
                List<LivingEntity> hits = hits(player, player.getBoundingBox().expandTowards(forward.scale(distance)).inflate(0.5));
                boolean stopped = hit == Hit.FIRST && !hits.isEmpty();
                player.setDeltaMovement(forward.x * strength * (stopped ? 0.4 : 1), lift, forward.z * strength * (stopped ? 0.4 : 1));
                player.hurtMarked = true;
                runOnHit(context, hits);
            }
            case LEAP -> {
                player.setDeltaMovement(look.scale(strength).add(0, lift, 0));
                player.hurtMarked = true;
            }
            case TELEPORT -> {
                Vec3 eye = player.getEyePosition();
                Vec3 end = context.level().clip(new ClipContext(eye, eye.add(look.scale(distance)), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, player)).getLocation().subtract(look.scale(0.5));
                Vec3 feet = new Vec3(end.x, end.y - player.getEyeHeight(), end.z);
                for (int step = 0; step < 8 && !context.level().noCollision(player, player.getBoundingBox().move(feet.subtract(player.position()))); step++) {
                    feet = feet.subtract(look.scale(0.5));
                }
                if (feet.distanceToSqr(player.position()) < 1) {
                    return false;
                }
                player.teleportTo(feet.x, feet.y, feet.z);
                player.resetFallDistance();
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
        return true;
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

    public enum Mode implements StringRepresentable {
        DASH, LEAP, TELEPORT, PULL;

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
