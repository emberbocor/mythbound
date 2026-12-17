package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.NaturalWingsEquipment;
import io.github.emberbocor.mythbound.core.character.ArmorRevision;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerEquipment;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

@Mixin(PlayerEquipment.class)
public abstract class PlayerEquipmentMixin implements ArmorRevision.Owner {
    @Shadow @Final private Player player;

    @Override
    public Player mythbound$owner() {
        return player;
    }

    @Inject(method = "set", at = @At("HEAD"))
    private void mythbound$armorWrite(EquipmentSlot slot, ItemStack stack, CallbackInfoReturnable<ItemStack> cir) {
        if (NaturalWingsEquipment.isArmor(slot)) {
            ArmorRevision.written(player);
        }
    }
}
