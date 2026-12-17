package io.github.emberbocor.mythbound.core;

import io.github.emberbocor.mythbound.Mythbound;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Only the Natural Wings restriction. Vanilla and loader checks still apply. */
public final class NaturalWingsEquipment {
    private static final TagKey<Item> EXEMPT = TagKey.create(Registries.ITEM, Mythbound.id("natural_wings_exempt"));
    private static final TagKey<Item> INCOMPATIBLE = TagKey.create(Registries.ITEM, Mythbound.id("natural_wings_incompatible"));

    private NaturalWingsEquipment() {
    }

    public static boolean isArmor(EquipmentSlot slot) {
        return slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR;
    }

    public static boolean blocks(boolean natural, EquipmentSlot slot, ItemStack stack) {
        return natural && isArmor(slot) && !stack.isEmpty() && !stack.is(EXEMPT)
                && (stack.is(INCOMPATIBLE) || stack.has(DataComponents.GLIDER));
    }
}
