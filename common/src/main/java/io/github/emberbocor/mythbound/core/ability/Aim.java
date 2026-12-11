package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import java.util.Comparator;
import java.util.Locale;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Where the player aims: a point on blocks, an entity in view, or the angle to an entity. */
public final class Aim {
    private Aim() {
    }

    /** The block the player looks at within {@code range}, or the point at the end of the range. */
    public static Vec3 point(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        HitResult hit = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
    }

    /** The nearest living entity matching {@code targets} that the player looks at within {@code range}, not behind blocks. */
    @Nullable
    public static LivingEntity entity(ServerPlayer player, double range, TargetFilter targets) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = point(player, range);
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1),
                        entity -> entity != player && targets.matches(player, entity) && entity.getBoundingBox().inflate(0.3).clip(eye, end).isPresent())
                .stream().min(Comparator.comparingDouble(entity -> entity.distanceToSqr(player))).orElse(null);
    }

    /** Whether {@code entity} is within {@code degrees} (full cone angle) of where the player looks, ignoring height. */
    public static boolean inCone(ServerPlayer player, Entity entity, double degrees) {
        if (degrees >= 360) {
            return true;
        }
        Vec3 look = player.getLookAngle().multiply(1, 0, 1);
        Vec3 to = entity.position().subtract(player.position()).multiply(1, 0, 1);
        if (look.lengthSqr() < 1.0E-4 || to.lengthSqr() < 1.0E-4) {
            return true;
        }
        return look.normalize().dot(to.normalize()) >= Math.cos(Math.toRadians(degrees / 2));
    }

    /** Horizontal look direction, or zero when looking straight up or down. */
    public static Vec3 forward(ServerPlayer player) {
        Vec3 look = player.getLookAngle().multiply(1, 0, 1);
        return look.lengthSqr() < 1.0E-4 ? Vec3.ZERO : look.normalize();
    }

    /** Where an area skill is centred: at the player ({@code self}) or at the aimed point ({@code aim}). */
    public enum Center implements StringRepresentable {
        SELF, AIM;

        public static final Codec<Center> CODEC = StringRepresentable.fromEnum(Center::values);

        public Vec3 resolve(ServerPlayer player, double range) {
            return this == SELF ? player.position() : point(player, range);
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
