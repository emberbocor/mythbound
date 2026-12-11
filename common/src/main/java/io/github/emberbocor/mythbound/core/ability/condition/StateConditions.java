package io.github.emberbocor.mythbound.core.ability.condition;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;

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

    /**
     * Flag conditions without fields: {@code blocking}, {@code in_water}, {@code sky_visible}, {@code sprinting},
     * {@code sneaking}, {@code skill_damage} (the damage comes from a skill), {@code underwater} (eyes in water) and
     * {@code in_sunlight} (daylight would burn an undead mob here).
     */
    public record Flag(Kind kind) implements AbilityCondition {
        public static final MapCodec<Flag> BLOCKING = MapCodec.unit(new Flag(Kind.BLOCKING));
        public static final MapCodec<Flag> IN_WATER = MapCodec.unit(new Flag(Kind.IN_WATER));
        public static final MapCodec<Flag> SKY_VISIBLE = MapCodec.unit(new Flag(Kind.SKY_VISIBLE));
        public static final MapCodec<Flag> SPRINTING = MapCodec.unit(new Flag(Kind.SPRINTING));
        public static final MapCodec<Flag> SNEAKING = MapCodec.unit(new Flag(Kind.SNEAKING));
        public static final MapCodec<Flag> SKILL_DAMAGE = MapCodec.unit(new Flag(Kind.SKILL_DAMAGE));
        public static final MapCodec<Flag> UNDERWATER = MapCodec.unit(new Flag(Kind.UNDERWATER));
        public static final MapCodec<Flag> IN_SUNLIGHT = MapCodec.unit(new Flag(Kind.IN_SUNLIGHT));

        public enum Kind {
            BLOCKING, IN_WATER, SKY_VISIBLE, SPRINTING, SNEAKING, SKILL_DAMAGE, UNDERWATER, IN_SUNLIGHT
        }

        @Override
        public MapCodec<Flag> codec() {
            return switch (kind) {
                case BLOCKING -> BLOCKING;
                case IN_WATER -> IN_WATER;
                case SKY_VISIBLE -> SKY_VISIBLE;
                case SPRINTING -> SPRINTING;
                case SNEAKING -> SNEAKING;
                case SKILL_DAMAGE -> SKILL_DAMAGE;
                case UNDERWATER -> UNDERWATER;
                case IN_SUNLIGHT -> IN_SUNLIGHT;
            };
        }

        @Override
        public boolean test(AbilityContext context) {
            ServerPlayer player = context.player();
            return switch (kind) {
                case BLOCKING -> player.isBlocking();
                case IN_WATER -> player.isInWater();
                case SKY_VISIBLE -> player.level().canSeeSky(player.blockPosition().above());
                case SPRINTING -> player.isSprinting();
                case SNEAKING -> player.isShiftKeyDown();
                case SKILL_DAMAGE -> AbilityRuntime.isSkillDamage();
                case UNDERWATER -> player.isUnderWater();
                case IN_SUNLIGHT -> inSunlight(player);
            };
        }
    }

    /**
     * Whether daylight would set an undead mob on fire where the player stands (without the random chance): monsters
     * burn in this dimension now, the light is bright, the sky is visible from the eyes, and no water, rain or powder snow.
     */
    public static boolean inSunlight(ServerPlayer player) {
        if (!player.level().environmentAttributes().getValue(EnvironmentAttributes.MONSTERS_BURN, player.position())
                || brightness(player) <= 0.5F || player.isInWaterOrRain() || player.isInPowderSnow || player.wasInPowderSnow) {
            return false;
        }
        return player.level().canSeeSky(BlockPos.containing(player.getX(), player.getEyeY(), player.getZ()));
    }

    /** The light level at the player's eyes on the 0-1 curve vanilla uses for undead burning and mob spawning. */
    public static float brightness(ServerPlayer player) {
        float light = player.level().getMaxLocalRawBrightness(BlockPos.containing(player.getX(), player.getEyeY(), player.getZ())) / 15.0F;
        return Mth.lerp(player.level().dimensionType().ambientLight(), light / (4.0F - 3.0F * light), 1.0F);
    }

    /** {@code near_blocks}: a block of {@code blocks} within {@code radius} blocks (a cube) of the player. */
    public record NearBlocks(IdOrTagList<Block> blocks, int radius) implements AbilityCondition {
        public static final MapCodec<NearBlocks> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                IdOrTagList.codec(Registries.BLOCK).fieldOf("blocks").forGetter(NearBlocks::blocks),
                ExtraCodecs.intRange(1, 4).optionalFieldOf("radius", 2).forGetter(NearBlocks::radius)
        ).apply(instance, NearBlocks::new));

        @Override
        public MapCodec<NearBlocks> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            ServerPlayer player = context.player();
            BlockPos center = player.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
                if (blocks.matchesAny(player.level().getBlockState(pos).typeHolder())) {
                    return true;
                }
            }
            return false;
        }
    }

    /** {@code standing_still}: the player has not moved for at least {@code ticks} ticks. */
    public record StandingStill(int ticks) implements AbilityCondition {
        public static final MapCodec<StandingStill> CODEC = ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("ticks", 10)
                .xmap(StandingStill::new, StandingStill::ticks);

        @Override
        public MapCodec<StandingStill> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            return AbilityRuntime.stillTicks(context.player()) >= ticks;
        }
    }

    /** {@code using_item}: the player is using (drawing, eating, blocking with) an item, matching {@code items} if given. */
    public record UsingItem(Optional<IdOrTagList<Item>> items) implements AbilityCondition {
        public static final MapCodec<UsingItem> CODEC = IdOrTagList.codec(Registries.ITEM).optionalFieldOf("items")
                .xmap(UsingItem::new, UsingItem::items);

        @Override
        public MapCodec<UsingItem> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            ServerPlayer player = context.player();
            return player.isUsingItem() && items.map(filter -> filter.matchesAny(BuiltInRegistries.ITEM.wrapAsHolder(player.getUseItem().getItem()))).orElse(true);
        }
    }

    /** {@code on_block}: the block the player stands on matches {@code blocks}. */
    public record OnBlock(IdOrTagList<Block> blocks) implements AbilityCondition {
        public static final MapCodec<OnBlock> CODEC = IdOrTagList.codec(Registries.BLOCK).fieldOf("blocks").xmap(OnBlock::new, OnBlock::blocks);

        @Override
        public MapCodec<OnBlock> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            ServerPlayer player = context.player();
            return player.onGround() && blocks.matchesAny(BuiltInRegistries.BLOCK.wrapAsHolder(
                    player.level().getBlockState(player.getBlockPosBelowThatAffectsMyMovement()).getBlock()));
        }
    }

    /** {@code moon_phase}: the current moon phase is one of {@code phases} ({@code full_moon}, {@code new_moon}, ...). */
    public record MoonPhaseIs(List<MoonPhase> phases) implements AbilityCondition {
        public static final MapCodec<MoonPhaseIs> CODEC = Codec.either(MoonPhase.CODEC, MoonPhase.CODEC.listOf()).xmap(
                either -> new MoonPhaseIs(either.map(List::of, List::copyOf)), condition -> Either.right(condition.phases())).fieldOf("phases");

        @Override
        public MapCodec<MoonPhaseIs> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            return phases.contains(phase(context));
        }

        public static MoonPhase phase(AbilityContext context) {
            return context.level().environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, context.player().position());
        }

        /** 0 at full moon up to 4 at new moon. */
        public static int distanceFromFull(AbilityContext context) {
            int index = phase(context).index();
            return Math.min(index, MoonPhase.COUNT - index);
        }
    }

    /** {@code skill_active}: a weapon imbue from skill tree node {@code node} of the player is active. */
    public record SkillActive(String node) implements AbilityCondition {
        public static final MapCodec<SkillActive> CODEC = Codec.STRING.fieldOf("node").xmap(SkillActive::new, SkillActive::node);

        @Override
        public MapCodec<SkillActive> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            return AbilityRuntime.imbueActive(context.player(), node);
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
