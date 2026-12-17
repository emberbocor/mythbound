package io.github.emberbocor.mythbound.mixin;

import java.util.EnumMap;

import io.github.emberbocor.mythbound.core.NaturalWingsEquipment;
import io.github.emberbocor.mythbound.core.character.ArmorRevision;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityEquipment.class)
public abstract class EntityEquipmentMixin {
    @Shadow @Final private EnumMap<EquipmentSlot, ItemStack> items;

    @Inject(method = "setAll", at = @At("HEAD"))
    private void mythbound$bulkWrite(EntityEquipment source, CallbackInfo ci) {
        if (this instanceof ArmorRevision.Owner owner) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (NaturalWingsEquipment.isArmor(slot) && (items.containsKey(slot) || !source.get(slot).isEmpty())) {
                    ArmorRevision.written(owner.mythbound$owner());
                    return;
                }
            }
        }
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void mythbound$bulkClear(CallbackInfo ci) {
        if (this instanceof ArmorRevision.Owner owner && items.keySet().stream().anyMatch(NaturalWingsEquipment::isArmor)) {
            ArmorRevision.written(owner.mythbound$owner());
        }
    }
}
