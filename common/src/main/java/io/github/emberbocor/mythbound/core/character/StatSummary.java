package io.github.emberbocor.mythbound.core.character;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.ability.AttributeModifierAbility;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

/**
 * The player stats shown in previews, with only what Mythbound adds (no armor, items or other mods). The server sends
 * them with the character, because vanilla does not sync every attribute (attack damage) to the client.
 */
public final class StatSummary {
    public static final List<Holder<Attribute>> STATS = List.of(Attributes.MAX_HEALTH, Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS,
            Attributes.ATTACK_DAMAGE, Attributes.ATTACK_SPEED, Attributes.MOVEMENT_SPEED, Attributes.KNOCKBACK_RESISTANCE);

    public record StatValue(Identifier attribute, double value) {
        public static final StreamCodec<ByteBuf, StatValue> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC, StatValue::attribute,
                ByteBufCodecs.DOUBLE, StatValue::value,
                StatValue::new);
    }

    private StatSummary() {
    }

    public static double base(Holder<Attribute> attribute) {
        return DefaultAttributes.getSupplier(EntityType.PLAYER).getBaseValue(attribute);
    }

    /** The current values with the modifiers Mythbound applied (conditional ones only while active). */
    public static List<StatValue> of(ServerPlayer player) {
        List<StatValue> values = new ArrayList<>();
        for (Holder<Attribute> attribute : STATS) {
            AttributeInstance instance = player.getAttribute(attribute);
            List<AttributeModifier> modifiers = instance == null ? List.of() : instance.getModifiers().stream()
                    .filter(modifier -> modifier.id().getNamespace().equals(Mythbound.MODID)).toList();
            values.add(new StatValue(id(attribute), value(attribute, modifiers)));
        }
        return values;
    }

    /** The values the unconditional attribute modifiers of {@code passives} give. */
    public static List<StatValue> of(List<PassiveAbility> passives) {
        List<StatValue> values = new ArrayList<>();
        for (Holder<Attribute> attribute : STATS) {
            List<AttributeModifier> modifiers = new ArrayList<>();
            for (PassiveAbility passive : passives) {
                if (passive instanceof AttributeModifierAbility ability && ability.condition().isEmpty() && ability.attribute().equals(attribute)) {
                    modifiers.add(new AttributeModifier(Mythbound.id("preview"), ability.amount(), ability.operation()));
                }
            }
            values.add(new StatValue(id(attribute), value(attribute, modifiers)));
        }
        return values;
    }

    /** The vanilla attribute formula on the player base value. */
    public static double value(Holder<Attribute> attribute, Collection<AttributeModifier> modifiers) {
        double added = base(attribute);
        double multipliedBase = 0;
        double multiplier = 1;
        for (AttributeModifier modifier : modifiers) {
            switch (modifier.operation()) {
                case ADD_VALUE -> added += modifier.amount();
                case ADD_MULTIPLIED_BASE -> multipliedBase += modifier.amount();
                case ADD_MULTIPLIED_TOTAL -> multiplier *= 1 + modifier.amount();
            }
        }
        return attribute.value().sanitizeValue((added + added * multipliedBase) * multiplier);
    }

    private static Identifier id(Holder<Attribute> attribute) {
        return attribute.unwrapKey().map(key -> key.identifier()).orElseGet(() -> BuiltInRegistries.ATTRIBUTE.getKey(attribute.value()));
    }
}
