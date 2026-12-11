package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.character.CharacterService;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.equipment.Equippable;

/**
 * Forging and anvil abilities. A forged item stores its bonus in custom data, carries a "Dwarf-forged" lore line and
 * an extra attribute modifier added to its own attributes. Whenever a forged item is crafted or upgraded its
 * modifiers are rebuilt from the result item's own attributes plus the larger of the stored and the crafter's bonus,
 * so an upgrade never keeps the old item's values and never stacks the bonus.
 */
public final class Crafting {
    private static final String KEY = "mythbound:forged";
    private static final String LORE = "mythbound.item.dwarf_forged";
    private static final Identifier MODIFIER = Mythbound.id("forged");

    private Crafting() {
    }

    /** Applies forging to a crafting or smithing result before {@code player} takes it. */
    public static void forge(Player player, ItemStack result) {
        if (result.isEmpty()) {
            return;
        }
        EquipmentSlot armorSlot = armorSlot(result);
        boolean weapon = hasDefault(result, Attributes.ATTACK_DAMAGE);
        if (armorSlot == null && !weapon) {
            return;
        }
        CompoundTag stored = result.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompoundOrEmpty(KEY);
        boolean forged = !stored.isEmpty();
        float armor = stored.getFloatOr("armor_toughness", 0);
        float damage = stored.getFloatOr("attack_damage", 0);
        if (player instanceof ServerPlayer crafter && CharacterService.get(crafter).created()) {
            armor = Math.max(armor, AbilityRuntime.forgedArmorToughness(crafter));
            damage = Math.max(damage, AbilityRuntime.forgedAttackDamage(crafter));
        }
        float bonus = armorSlot != null ? armor : damage;
        if (bonus <= 0) {
            return;
        }
        ItemAttributeModifiers base = forged ? defaults(result) : result.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        List<ItemAttributeModifiers.Entry> entries = new ArrayList<>(base.modifiers());
        entries.removeIf(entry -> entry.modifier().id().equals(MODIFIER));
        ItemAttributeModifiers modifiers = new ItemAttributeModifiers(entries).withModifierAdded(
                armorSlot != null ? Attributes.ARMOR_TOUGHNESS : Attributes.ATTACK_DAMAGE,
                new AttributeModifier(MODIFIER, bonus, AttributeModifier.Operation.ADD_VALUE),
                armorSlot != null ? EquipmentSlotGroup.bySlot(armorSlot) : EquipmentSlotGroup.MAINHAND);
        result.set(DataComponents.ATTRIBUTE_MODIFIERS, modifiers);
        float storedArmor = armor;
        float storedDamage = damage;
        CustomData.update(DataComponents.CUSTOM_DATA, result, tag -> {
            CompoundTag value = new CompoundTag();
            value.putFloat("armor_toughness", storedArmor);
            value.putFloat("attack_damage", storedDamage);
            tag.put(KEY, value);
        });
        List<Component> lines = new ArrayList<>(result.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
        lines.removeIf(line -> line.getContents() instanceof TranslatableContents contents && contents.getKey().equals(LORE));
        lines.add(Component.translatable(LORE).withStyle(style -> style.withColor(ChatFormatting.GOLD).withItalic(false)));
        result.set(DataComponents.LORE, new ItemLore(lines));
    }

    /** The level cost of an anvil result for {@code player}; repairs also restore more durability on {@code result}. */
    public static int anvil(Player player, ItemStack input, ItemStack result, int cost) {
        if (!(player instanceof ServerPlayer smith) || result.isEmpty() || !CharacterService.get(smith).created()) {
            return cost;
        }
        double repairBonus = AbilityRuntime.anvilRepairBonus(smith);
        int repaired = input.getDamageValue() - result.getDamageValue();
        if (repairBonus > 0 && result.isDamageableItem() && repaired > 0) {
            result.setDamageValue(Math.max(0, result.getDamageValue() - (int) Math.round(repaired * repairBonus)));
        }
        return cost <= 1 ? cost : Math.max(1, (int) Math.round(cost * AbilityRuntime.anvilCostMultiplier(smith)));
    }

    private static EquipmentSlot armorSlot(ItemStack stack) {
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR && hasDefault(stack, Attributes.ARMOR)
                ? equippable.slot() : null;
    }

    private static ItemAttributeModifiers defaults(ItemStack stack) {
        return stack.getItem().components().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
    }

    private static boolean hasDefault(ItemStack stack, Holder<Attribute> attribute) {
        return defaults(stack).modifiers().stream().anyMatch(entry -> entry.attribute().equals(attribute) && !entry.modifier().id().equals(MODIFIER));
    }
}
