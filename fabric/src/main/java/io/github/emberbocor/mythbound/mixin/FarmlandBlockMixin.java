package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Fabric has no farmland trample event; NeoForge and Forge use theirs. */
@Mixin(FarmlandBlock.class)
public abstract class FarmlandBlockMixin {
    @Redirect(method = "fallOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/FarmlandBlock;turnToDirt(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"))
    private void mythbound$trample(Entity entity, BlockState state, Level level, BlockPos pos) {
        if (MythboundEvents.allowTrample(entity)) {
            FarmlandBlock.turnToDirt(entity, state, level, pos);
        }
    }
}
