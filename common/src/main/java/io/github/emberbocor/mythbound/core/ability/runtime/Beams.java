package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.core.ability.BeamSkill;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PathType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Beams that follow where their owner looks. */
public final class Beams {
    private static final int DRAW_INTERVAL = 2;
    private static final List<Beam> BEAMS = new ArrayList<>();

    private Beams() {
    }

    public static synchronized void start(ServerPlayer owner, PathType path, BeamSkill skill) {
        BEAMS.add(new Beam(owner.getUUID(), owner.level(), path, skill, owner.level().getGameTime()));
    }

    public static synchronized void tick(MinecraftServer server) {
        Iterator<Beam> iterator = BEAMS.iterator();
        while (iterator.hasNext()) {
            Beam beam = iterator.next();
            ServerPlayer owner = server.getPlayerList().getPlayer(beam.owner());
            long age = beam.level().getGameTime() - beam.start();
            if (owner == null || !owner.isAlive() || owner.level() != beam.level() || age >= beam.skill().duration()) {
                iterator.remove();
                continue;
            }
            BeamSkill skill = beam.skill();
            Vec3 eye = owner.getEyePosition();
            Vec3 end = owner.level().clip(new ClipContext(eye, eye.add(owner.getLookAngle().scale(skill.range())), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, owner)).getLocation();
            Vec3 from = eye.add(owner.getLookAngle().scale(0.6)).subtract(0, 0.2, 0);
            if (age % DRAW_INTERVAL == 0) {
                Fx.line(beam.level(), skill.particles(), from, end, 0.5);
            }
            if (age % skill.interval() == 0) {
                AbilityContext base = AbilityContext.of(owner, beam.path());
                List<LivingEntity> targets = new ArrayList<>(owner.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(skill.width()),
                        entity -> entity != owner && skill.targets().matches(owner, entity)
                                && entity.getBoundingBox().inflate(skill.width()).clip(eye, end).isPresent()));
                targets.sort(Comparator.comparingDouble(entity -> entity.distanceToSqr(eye)));
                if (skill.maxTargets() > 0 && targets.size() > skill.maxTargets()) {
                    targets = targets.subList(0, skill.maxTargets());
                }
                for (LivingEntity target : targets) {
                    AbilityActions.runAll(skill.actions(), base.withTarget(target));
                }
            }
        }
    }

    private record Beam(UUID owner, ServerLevel level, PathType path, BeamSkill skill, long start) {
    }
}
