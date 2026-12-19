package io.github.emberbocor.mythbound.core.client.appearance;

import java.util.Map;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.data.MythCodecs;
import net.minecraft.resources.Identifier;

/** A resource selects a known Java model and the parts present in each origin form. */
public record OriginAppearance(Model model, Form base, Map<String, Form> evolutions) {
    public enum Model {
        DRACONIAN;

        public static final Identifier ID = Mythbound.id("draconian");
        private static final Codec<Model> CODEC = Identifier.CODEC.comapFlatMap(
                id -> ID.equals(id) ? DataResult.success(DRACONIAN) : DataResult.error(() -> "Unknown appearance model " + id),
                model -> ID);
    }

    public record Part(Identifier texture, Optional<Identifier> emissive) {
        private static final Codec<Identifier> TEXTURE = Identifier.CODEC.validate(id -> {
            String path = id.getPath();
            return path.startsWith("textures/") && path.endsWith(".png") && !path.contains("..") && !path.contains("//")
                    ? DataResult.success(id) : DataResult.error(() -> "Expected a textures/...png identifier, got " + id);
        });

        private static final Codec<Part> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                TEXTURE.fieldOf("texture").forGetter(Part::texture),
                TEXTURE.optionalFieldOf("emissive").forGetter(Part::emissive)
        ).apply(instance, Part::new));
    }

    public record Form(Part horns, Optional<Part> wings) {
        private static final Codec<Form> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Part.CODEC.fieldOf("horns").forGetter(Form::horns),
                Part.CODEC.optionalFieldOf("wings").forGetter(Form::wings)
        ).apply(instance, Form::new));
    }

    static final Codec<OriginAppearance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Model.CODEC.fieldOf("model").forGetter(OriginAppearance::model),
            Form.CODEC.fieldOf("base").forGetter(OriginAppearance::base),
            Codec.unboundedMap(MythCodecs.KEY, Form.CODEC).fieldOf("evolutions").forGetter(OriginAppearance::evolutions)
    ).apply(instance, OriginAppearance::new));

    public OriginAppearance {
        evolutions = Map.copyOf(evolutions);
    }
}
