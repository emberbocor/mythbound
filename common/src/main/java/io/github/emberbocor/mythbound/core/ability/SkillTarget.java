package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** Who an area skill affects: the user only, allies (players and own pets) or enemies (monsters). */
public enum SkillTarget implements StringRepresentable {
    SELF("self"), ALLIES("allies"), ENEMIES("enemies");

    public static final Codec<SkillTarget> CODEC = StringRepresentable.fromEnum(SkillTarget::values);

    private final String name;

    SkillTarget(String name) {
        this.name = name;
    }

    public boolean matches(ServerPlayer user, LivingEntity entity) {
        return switch (this) {
            case SELF -> entity == user;
            case ALLIES -> entity instanceof Player || entity instanceof OwnableEntity ownable && ownable.getOwner() == user;
            case ENEMIES -> entity instanceof Enemy;
        };
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
