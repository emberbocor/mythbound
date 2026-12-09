package io.github.emberbocor.mythbound.core.ability.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;

/** Conditions on the player and the world around them. */
public final class StateConditions {
    private StateConditions() {
    }

    /** {@code health_below} / {@code health_above}: current health as a fraction of max health. */
    public record Health(float fraction, boolean below) implements AbilityCondition {
        public static final MapCodec<Health> BELOW = codec(true);
        public static final MapCodec<Health> ABOVE = codec(false);

        private static MapCodec<Health> codec(boolean below) {
            return Codec.floatRange(0, 1).fieldOf("fraction").xmap(f -> new Health(f, below), Health::fraction);
        }

        @Override
        public MapCodec<Health> codec() {
            return below ? BELOW : ABOVE;
        }

        @Override
        public boolean test(AbilityContext context) {
            float current = context.player().getHealth() / context.player().getMaxHealth();
            return below ? current < fraction : current > fraction;
        }
    }

    /** {@code resource_above} / {@code resource_below}: the resource bar of {@code path} (the ability's own by default). */
    public record Resource(float fraction, Optional<PathType> path, boolean below) implements AbilityCondition {
        public static final MapCodec<Resource> BELOW = codec(true);
        public static final MapCodec<Resource> ABOVE = codec(false);

        private static MapCodec<Resource> codec(boolean below) {
            return RecordCodecBuilder.mapCodec(instance -> instance.group(
                    Codec.floatRange(0, 1).fieldOf("fraction").forGetter(Resource::fraction),
                    PathType.CODEC.optionalFieldOf("path").forGetter(Resource::path)
            ).apply(instance, (f, p) -> new Resource(f, p, below)));
        }

        @Override
        public MapCodec<Resource> codec() {
            return below ? BELOW : ABOVE;
        }

        @Override
        public boolean test(AbilityContext context) {
            float current = AbilityRuntime.resourceFraction(context.player(), path.orElse(context.path()));
            return current >= 0 && (below ? current < fraction : current > fraction);
        }
    }

    /** {@code in_combat} / {@code out_of_combat}. */
    public record Combat(boolean inCombat) implements AbilityCondition {
        public static final MapCodec<Combat> IN = MapCodec.unit(new Combat(true));
        public static final MapCodec<Combat> OUT = MapCodec.unit(new Combat(false));

        @Override
        public MapCodec<Combat> codec() {
            return inCombat ? IN : OUT;
        }

        @Override
        public boolean test(AbilityContext context) {
            return AbilityRuntime.inCombat(context.player()) == inCombat;
        }
    }

    /** Flag conditions without fields: {@code blocking}, {@code in_water}, {@code sky_visible}. */
    public record Flag(Kind kind) implements AbilityCondition {
        public static final MapCodec<Flag> BLOCKING = MapCodec.unit(new Flag(Kind.BLOCKING));
        public static final MapCodec<Flag> IN_WATER = MapCodec.unit(new Flag(Kind.IN_WATER));
        public static final MapCodec<Flag> SKY_VISIBLE = MapCodec.unit(new Flag(Kind.SKY_VISIBLE));

        public enum Kind {
            BLOCKING, IN_WATER, SKY_VISIBLE
        }

        @Override
        public MapCodec<Flag> codec() {
            return switch (kind) {
                case BLOCKING -> BLOCKING;
                case IN_WATER -> IN_WATER;
                case SKY_VISIBLE -> SKY_VISIBLE;
            };
        }

        @Override
        public boolean test(AbilityContext context) {
            ServerPlayer player = context.player();
            return switch (kind) {
                case BLOCKING -> player.isBlocking();
                case IN_WATER -> player.isInWater();
                case SKY_VISIBLE -> player.level().canSeeSky(player.blockPosition().above());
            };
        }
    }

    /** {@code time}: {@code "day"} or {@code "night"}. */
    public record Time(Period period) implements AbilityCondition {
        public static final MapCodec<Time> CODEC = Period.CODEC.fieldOf("period").xmap(Time::new, Time::period);

        public enum Period implements StringRepresentable {
            DAY, NIGHT;

            public static final Codec<Period> CODEC = StringRepresentable.fromEnum(Period::values);

            @Override
            public String getSerializedName() {
                return this == DAY ? "day" : "night";
            }
        }

        @Override
        public MapCodec<Time> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            return context.level().isBrightOutside() == (period == Period.DAY);
        }
    }

    /** {@code biome}: the biome at the player's feet matches. */
    public record InBiome(IdOrTagList<Biome> biomes) implements AbilityCondition {
        public static final MapCodec<InBiome> CODEC = IdOrTagList.codec(Registries.BIOME).fieldOf("biomes").xmap(InBiome::new, InBiome::biomes);

        @Override
        public MapCodec<InBiome> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            return biomes.matchesAny(context.level().getBiome(context.player().blockPosition()));
        }
    }

    /** {@code y}: the player's feet are {@code above} and / or {@code below} a height. */
    public record Height(Optional<Integer> above, Optional<Integer> below) implements AbilityCondition {
        public static final MapCodec<Height> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.INT.optionalFieldOf("above").forGetter(Height::above),
                Codec.INT.optionalFieldOf("below").forGetter(Height::below)
        ).apply(instance, Height::new));

        @Override
        public MapCodec<Height> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            double y = context.player().getY();
            return above.map(a -> y > a).orElse(true) && below.map(b -> y < b).orElse(true);
        }
    }

    /** {@code holding}: the item in {@code slot} (default {@code mainhand}) matches {@code items}. */
    public record Holding(EquipmentSlot slot, IdOrTagList<Item> items) implements AbilityCondition {
        public static final MapCodec<Holding> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                EquipmentSlot.CODEC.optionalFieldOf("slot", EquipmentSlot.MAINHAND).forGetter(Holding::slot),
                IdOrTagList.codec(Registries.ITEM).fieldOf("items").forGetter(Holding::items)
        ).apply(instance, Holding::new));

        @Override
        public MapCodec<Holding> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            var stack = context.player().getItemBySlot(slot);
            return !stack.isEmpty() && items.matchesAny(BuiltInRegistries.ITEM.wrapAsHolder(stack.getItem()));
        }
    }
}
