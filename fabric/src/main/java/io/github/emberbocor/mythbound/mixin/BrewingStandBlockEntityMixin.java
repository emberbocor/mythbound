package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Brewing XP when a cycle finishes, on Fabric (NeoForge and Forge use their brew event). */
@Mixin(BrewingStandBlockEntity.class)
public abstract class BrewingStandBlockEntityMixin {
    @Inject(method = "doBrew", at = @At("TAIL"))
    private static void mythbound$brewed(Level level, BlockPos pos, NonNullList<ItemStack> items, CallbackInfo ci) {
        if (!level.isClientSide()) {
            MythboundEvents.brewed(level.getBlockEntity(pos));
        }
    }
}
