package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * {@code mythbound:dash}: pushes the player forward; enemies (monsters) in the path take {@code damage} and are knocked
 * back.
 */
public record DashSkill(double strength, double lift, float damage, double knockback, double reach) implements ActiveSkill {
    public static final MapCodec<DashSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0, 10).optionalFieldOf("strength", 1.5).forGetter(DashSkill::strength),
            Codec.doubleRange(0, 5).optionalFieldOf("lift", 0.2).forGetter(DashSkill::lift),
            Codec.floatRange(0, 1000).optionalFieldOf("damage", 0f).forGetter(DashSkill::damage),
            Codec.doubleRange(0, 10).optionalFieldOf("knockback", 0.5).forGetter(DashSkill::knockback),
            Codec.doubleRange(0, 16).optionalFieldOf("reach", 4.0).forGetter(DashSkill::reach)
    ).apply(instance, DashSkill::new));

    @Override
    public MapCodec<DashSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        ServerPlayer player = context.player();
        Vec3 look = player.getLookAngle();
        Vec3 forward = new Vec3(look.x, 0, look.z);
        forward = forward.lengthSqr() < 1.0E-4 ? Vec3.ZERO : forward.normalize();
        player.setDeltaMovement(forward.x * strength, lift, forward.z * strength);
        player.hurtMarked = true;
        if (damage > 0 || knockback > 0) {
            AABB area = player.getBoundingBox().expandTowards(forward.scale(reach)).inflate(0.5);
            for (LivingEntity target : context.level().getEntitiesOfClass(LivingEntity.class, area,
                    entity -> entity != player && entity.isAlive() && SkillTarget.ENEMIES.matches(player, entity))) {
                if (damage > 0) {
                    target.hurtServer(context.level(), player.damageSources().playerAttack(player), damage);
                }
                target.knockback(knockback, -forward.x, -forward.z);
            }
        }
        return true;
    }
}
