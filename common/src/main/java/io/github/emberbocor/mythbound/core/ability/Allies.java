package io.github.emberbocor.mythbound.core.ability;

import io.github.emberbocor.mythbound.core.api.SummonCredit;
import io.github.emberbocor.mythbound.core.config.ServerConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** Who counts as an ally or an enemy of a player, following the server config {@code allyMode}. */
public final class Allies {
    private Allies() {
    }

    public static boolean isPlayerAlly(ServerPlayer player, Player other) {
        if (other == player) {
            return false;
        }
        return !ServerConfig.get().teamOnlyAllies || player.getTeam() != null && player.getTeam() == other.getTeam();
    }

    public static boolean isPet(ServerPlayer player, Entity entity) {
        return entity instanceof OwnableEntity ownable && ownable.getOwner() == player;
    }

    public static boolean isSummon(ServerPlayer player, Entity entity) {
        SummonCredit.Binding binding = SummonCredit.binding(entity);
        return binding != null && binding.owner().equals(player.getUUID());
    }

    public static boolean isGolemAlly(Entity entity) {
        return entity instanceof IronGolem && !ServerConfig.get().teamOnlyAllies;
    }

    public static boolean isAlly(ServerPlayer player, Entity entity) {
        return entity instanceof Player other ? isPlayerAlly(player, other)
                : isPet(player, entity) || isSummon(player, entity) || isGolemAlly(entity);
    }

    /** Monsters, and mobs that are attacking the player. */
    public static boolean isEnemy(ServerPlayer player, Entity entity) {
        if (entity == player || isAlly(player, entity)) {
            return false;
        }
        return entity instanceof Enemy || entity instanceof Mob mob && mob.getTarget() == player
                || entity instanceof Player other && !isPlayerAlly(player, other);
    }

    public static boolean isLiving(Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive();
    }
}
