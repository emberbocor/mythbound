package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Breeding XP on Fabric (NeoForge and Forge use their baby spawn event). */
@Mixin(Animal.class)
public abstract class AnimalMixin {
    @Inject(method = "finalizeSpawnChildFromBreeding", at = @At("HEAD"))
    private void mythbound$bred(ServerLevel level, Animal partner, AgeableMob baby, CallbackInfo ci) {
        Animal self = (Animal) (Object) this;
        ServerPlayer player = self.getLoveCause() != null ? self.getLoveCause() : partner.getLoveCause();
        if (player != null) {
            MythboundEvents.bred(player, self);
        }
    }
}
