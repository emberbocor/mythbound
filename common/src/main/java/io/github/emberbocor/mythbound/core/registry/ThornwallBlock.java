package io.github.emberbocor.mythbound.core.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A thorny hedge that mobs can walk through, slowed and hurt while they move inside; players pass freely. */
public class ThornwallBlock extends TemporaryBlock {
    public ThornwallBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        if (!(entity instanceof Mob)) {
            return;
        }
        entity.makeStuckInBlock(state, new Vec3(0.5, 0.6, 0.5));
        if (level instanceof ServerLevel serverLevel && entity.oldPosition().subtract(entity.position()).horizontalDistanceSqr() > 1.0E-5) {
            entity.hurtServer(serverLevel, level.damageSources().sweetBerryBush(), 2.0F);
        }
    }
}
