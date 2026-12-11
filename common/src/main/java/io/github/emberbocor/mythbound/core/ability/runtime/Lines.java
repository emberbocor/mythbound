package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.core.ability.Aim;
import io.github.emberbocor.mythbound.core.ability.LineSkill;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PathType;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** Lines (Stone Spikes) running along the ground, one step at a time. */
public final class Lines {
    private static final List<Line> LINES = new ArrayList<>();

    private Lines() {
    }

    public static synchronized void start(ServerPlayer owner, PathType path, LineSkill skill) {
        LINES.add(new Line(owner.getUUID(), owner.level(), path, skill, owner.position(), Aim.forward(owner), owner.level().getGameTime(),
                new int[1], new HashSet<>()));
    }

    public static synchronized void tick(MinecraftServer server) {
        Iterator<Line> iterator = LINES.iterator();
        while (iterator.hasNext()) {
            Line line = iterator.next();
            ServerPlayer owner = server.getPlayerList().getPlayer(line.owner());
            if (owner == null || owner.level() != line.level()) {
                iterator.remove();
                continue;
            }
            long age = line.level().getGameTime() - line.start();
            while (line.step()[0] < line.skill().length() && age >= (long) line.step()[0] * line.skill().interval()) {
                step(owner, line, ++line.step()[0]);
            }
            if (line.step()[0] >= line.skill().length()) {
                iterator.remove();
            }
        }
    }

    private static void step(ServerPlayer owner, Line line, int step) {
        LineSkill skill = line.skill();
        ServerLevel level = line.level();
        Vec3 at = line.origin().add(line.direction().scale(step + 0.5));
        BlockPos ground = ground(level, BlockPos.containing(at));
        if (ground == null) {
            return;
        }
        Vec3 point = new Vec3(at.x, ground.getY(), at.z);
        skill.block().map(BuiltInRegistries.BLOCK::getValue).map(Block::defaultBlockState).ifPresent(state ->
                Displays.risingBlock(level, state, new Vec3(ground.getX(), ground.getY(), ground.getZ()), skill.displayTime()));
        Fx.particles(level, skill.particles(), point.x, point.y + 0.3, point.z);
        AbilityContext base = AbilityContext.of(owner, line.path());
        for (LivingEntity target : skill.targets().around(owner, point, skill.width() + 0.5)) {
            if (line.hit().add(target.getUUID())) {
                AbilityActions.runAll(skill.actions(), base.withTarget(target));
            }
        }
    }

    /** The air block above solid ground near {@code pos} (two blocks up or down), or null. */
    private static BlockPos ground(ServerLevel level, BlockPos pos) {
        for (int dy = 2; dy >= -2; dy--) {
            BlockPos above = pos.above(dy);
            if (level.getBlockState(above).isAir() && level.getBlockState(above.below()).isFaceSturdy(level, above.below(), net.minecraft.core.Direction.UP)) {
                return above;
            }
        }
        return null;
    }

    private record Line(UUID owner, ServerLevel level, PathType path, LineSkill skill, Vec3 origin, Vec3 direction, long start, int[] step,
                        Set<UUID> hit) {
    }
}
