package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * Which entities an area ability affects, written as one kind or a list: {@code self}, {@code allies} (players, pets,
 * summons and golems as the ally mode says), {@code players}, {@code pets}, {@code summons}, {@code golems},
 * {@code enemies} (monsters and mobs attacking the player) or {@code others} (every living entity except self and allies).
 */
public record TargetFilter(Set<Kind> kinds) {
    public static final TargetFilter ENEMIES = new TargetFilter(EnumSet.of(Kind.ENEMIES));
    public static final TargetFilter SELF = new TargetFilter(EnumSet.of(Kind.SELF));
    public static final Codec<TargetFilter> CODEC = Codec.either(Kind.CODEC, Kind.CODEC.listOf()).xmap(
            either -> new TargetFilter(either.map(EnumSet::of, list -> list.isEmpty() ? EnumSet.noneOf(Kind.class) : EnumSet.copyOf(list))),
            filter -> com.mojang.datafixers.util.Either.right(List.copyOf(filter.kinds)));

    public boolean matches(ServerPlayer player, Entity entity) {
        if (!Allies.isLiving(entity)) {
            return false;
        }
        for (Kind kind : kinds) {
            boolean match = switch (kind) {
                case SELF -> entity == player;
                case ALLIES -> Allies.isAlly(player, entity);
                case PLAYERS -> entity instanceof Player other && Allies.isPlayerAlly(player, other);
                case PETS -> Allies.isPet(player, entity);
                case SUMMONS -> Allies.isSummon(player, entity);
                case GOLEMS -> entity instanceof IronGolem;
                case ENEMIES -> Allies.isEnemy(player, entity);
                case OTHERS -> entity != player && !Allies.isAlly(player, entity);
            };
            if (match) {
                return true;
            }
        }
        return false;
    }

    /** Matching living entities within {@code radius} of the player, nearest first. */
    public List<LivingEntity> around(ServerPlayer player, double radius) {
        List<LivingEntity> found = new ArrayList<>(player.level().getEntitiesOfClass(LivingEntity.class,
                new AABB(player.position(), player.position()).inflate(radius),
                entity -> entity.distanceTo(player) <= radius && matches(player, entity)));
        if (kinds.contains(Kind.SELF) && !found.contains(player)) {
            found.add(player);
        }
        found.sort(java.util.Comparator.comparingDouble(entity -> entity.distanceToSqr(player)));
        return found;
    }

    public enum Kind implements StringRepresentable {
        SELF, ALLIES, PLAYERS, PETS, SUMMONS, GOLEMS, ENEMIES, OTHERS;

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
