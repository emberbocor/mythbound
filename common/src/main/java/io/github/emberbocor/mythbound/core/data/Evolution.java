package io.github.emberbocor.mythbound.core.data;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;

/**
 * Marks a skill tree node as an evolution or specialization: {@code display} {@code replace} (default) shows
 * {@code name} instead of the origin or class name, {@code label} adds it ({@code Warrior · Guardian}). Optionally
 * another resource bar. {@code accent_color} colours the branch in the evolution dialog, animation and world effect;
 * without it the colour of the branch (or path) resource bar is used.
 */
public record Evolution(Component name, Display display, Optional<Identifier> resource, Optional<Integer> accentColor) {
    public static final Codec<Evolution> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("name").forGetter(Evolution::name),
            Display.CODEC.optionalFieldOf("display", Display.REPLACE).forGetter(Evolution::display),
            Identifier.CODEC.optionalFieldOf("resource").forGetter(Evolution::resource),
            MythCodecs.HEX_COLOR.optionalFieldOf("accent_color").forGetter(Evolution::accentColor)
    ).apply(instance, Evolution::new));

    public enum Display implements net.minecraft.util.StringRepresentable {
        REPLACE, LABEL;

        public static final Codec<Display> CODEC = net.minecraft.util.StringRepresentable.fromEnum(Display::values);

        @Override
        public String getSerializedName() {
            return this == REPLACE ? "replace" : "label";
        }
    }
}
