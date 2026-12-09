package io.github.emberbocor.mythbound.core.xp;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.Activity;
import io.github.emberbocor.mythbound.core.api.XpSource;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

/** XP sources for activities: {@code xp} each time (each item for {@code smelt}), with the filter of the type. */
public final class ActivitySources {
    private ActivitySources() {
    }

    /** {@code mythbound:trade}: a finished trade; {@code professions} filters villagers (wandering traders only match without it). */
    public record Trade(IdOrTagList<VillagerProfession> professions, int xp) implements XpSource {
        public static final MapCodec<Trade> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                IdOrTagList.codec(Registries.VILLAGER_PROFESSION).optionalFieldOf("professions", IdOrTagList.any(Registries.VILLAGER_PROFESSION)).forGetter(Trade::professions),
                ExtraCodecs.NON_NEGATIVE_INT.fieldOf("xp").forGetter(Trade::xp)
        ).apply(instance, Trade::new));

        @Override
        public MapCodec<Trade> codec() {
            return CODEC;
        }

        @Override
        public int onActivity(ServerPlayer player, Activity activity) {
            if (activity.kind() != Activity.Kind.TRADE) {
                return 0;
            }
            boolean matches = professions.entries().isEmpty()
                    || activity.entity() instanceof Villager villager && professions.matchesAny(villager.getVillagerData().profession());
            return matches ? xp * activity.count() : 0;
        }
    }

    /** {@code mythbound:harvest}: breaking a fully grown crop (a block with an {@code age} at its maximum) matching {@code blocks}. */
    public record Harvest(IdOrTagList<Block> blocks, int xp) implements XpSource {
        public static final MapCodec<Harvest> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                IdOrTagList.codec(Registries.BLOCK).optionalFieldOf("blocks", IdOrTagList.any(Registries.BLOCK)).forGetter(Harvest::blocks),
                ExtraCodecs.NON_NEGATIVE_INT.fieldOf("xp").forGetter(Harvest::xp)
        ).apply(instance, Harvest::new));

        @Override
        public MapCodec<Harvest> codec() {
            return CODEC;
        }

        @Override
        public int onBlockBroken(ServerPlayer player, BlockState state) {
            return blocks.matches(BuiltInRegistries.BLOCK.wrapAsHolder(state.getBlock())) && fullyGrown(state) ? xp : 0;
        }

        private static boolean fullyGrown(BlockState state) {
            for (Property<?> property : state.getProperties()) {
                if (property instanceof IntegerProperty age && age.getName().equals("age")) {
                    return state.getValue(age) >= age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
                }
            }
            return false;
        }
    }

    /** {@code mythbound:plant_tree}: a sapling matching {@code saplings} that the player planted grew into a tree. */
    public record PlantTree(IdOrTagList<Block> saplings, int xp) implements XpSource {
        public static final MapCodec<PlantTree> CODEC = blockCodec("saplings", PlantTree::new, PlantTree::saplings, PlantTree::xp);

        @Override
        public MapCodec<PlantTree> codec() {
            return CODEC;
        }

        @Override
        public int onActivity(ServerPlayer player, Activity activity) {
            return activity.kind() == Activity.Kind.PLANT_TREE && activity.block() != null && saplings.matches(BuiltInRegistries.BLOCK.wrapAsHolder(activity.block().getBlock())) ? xp : 0;
        }
    }

    /** {@code mythbound:use_station}: using an anvil or a smithing table matching {@code stations}. */
    public record UseStation(IdOrTagList<Block> stations, int xp) implements XpSource {
        public static final MapCodec<UseStation> CODEC = blockCodec("stations", UseStation::new, UseStation::stations, UseStation::xp);

        @Override
        public MapCodec<UseStation> codec() {
            return CODEC;
        }

        @Override
        public int onActivity(ServerPlayer player, Activity activity) {
            return activity.kind() == Activity.Kind.USE_STATION && activity.block() != null && stations.matches(BuiltInRegistries.BLOCK.wrapAsHolder(activity.block().getBlock())) ? xp : 0;
        }
    }

    /** {@code mythbound:breed} and {@code mythbound:tame}: breeding or taming animals matching {@code entities}. */
    public record EntityActivity(Activity.Kind kind, IdOrTagList<EntityType<?>> entities, int xp) implements XpSource {
        public static final MapCodec<EntityActivity> BREED = codec(Activity.Kind.BREED);
        public static final MapCodec<EntityActivity> TAME = codec(Activity.Kind.TAME);

        private static MapCodec<EntityActivity> codec(Activity.Kind kind) {
            return RecordCodecBuilder.mapCodec(instance -> instance.group(
                    IdOrTagList.codec(Registries.ENTITY_TYPE).optionalFieldOf("entities", IdOrTagList.any(Registries.ENTITY_TYPE)).forGetter(EntityActivity::entities),
                    ExtraCodecs.NON_NEGATIVE_INT.fieldOf("xp").forGetter(EntityActivity::xp)
            ).apply(instance, (entities, xp) -> new EntityActivity(kind, entities, xp)));
        }

        @Override
        public MapCodec<EntityActivity> codec() {
            return kind == Activity.Kind.BREED ? BREED : TAME;
        }

        @Override
        public int onActivity(ServerPlayer player, Activity activity) {
            return activity.kind() == kind && activity.entity() != null
                    && entities.matches(BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(activity.entity().getType())) ? xp : 0;
        }
    }

    /** {@code mythbound:smelt}: each item matching {@code items} taken out of a furnace, smoker or blast furnace. */
    public record Smelt(IdOrTagList<Item> items, int xp) implements XpSource {
        public static final MapCodec<Smelt> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                IdOrTagList.codec(Registries.ITEM).optionalFieldOf("items", IdOrTagList.any(Registries.ITEM)).forGetter(Smelt::items),
                ExtraCodecs.NON_NEGATIVE_INT.fieldOf("xp").forGetter(Smelt::xp)
        ).apply(instance, Smelt::new));

        @Override
        public MapCodec<Smelt> codec() {
            return CODEC;
        }

        @Override
        public int onActivity(ServerPlayer player, Activity activity) {
            return activity.kind() == Activity.Kind.SMELT && items.matches(BuiltInRegistries.ITEM.wrapAsHolder(activity.item().getItem()))
                    ? xp * activity.count() : 0;
        }
    }

    /** {@code mythbound:enchant}, {@code brew}, {@code loot_chest} and {@code shield_block}: {@code xp} each time. */
    public record Simple(Activity.Kind kind, int xp) implements XpSource {
        public static final MapCodec<Simple> ENCHANT = codec(Activity.Kind.ENCHANT);
        public static final MapCodec<Simple> BREW = codec(Activity.Kind.BREW);
        public static final MapCodec<Simple> LOOT_CHEST = codec(Activity.Kind.LOOT_CHEST);
        public static final MapCodec<Simple> SHIELD_BLOCK = codec(Activity.Kind.SHIELD_BLOCK);

        private static MapCodec<Simple> codec(Activity.Kind kind) {
            return ExtraCodecs.NON_NEGATIVE_INT.fieldOf("xp").xmap(xp -> new Simple(kind, xp), Simple::xp);
        }

        @Override
        public MapCodec<Simple> codec() {
            return switch (kind) {
                case ENCHANT -> ENCHANT;
                case BREW -> BREW;
                case LOOT_CHEST -> LOOT_CHEST;
                default -> SHIELD_BLOCK;
            };
        }

        @Override
        public int onActivity(ServerPlayer player, Activity activity) {
            return activity.kind() == kind ? xp * activity.count() : 0;
        }
    }

    private static <S> MapCodec<S> blockCodec(String field, java.util.function.BiFunction<IdOrTagList<Block>, Integer, S> factory,
                                              java.util.function.Function<S, IdOrTagList<Block>> filter, java.util.function.Function<S, Integer> xp) {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                IdOrTagList.codec(Registries.BLOCK).optionalFieldOf(field, IdOrTagList.any(Registries.BLOCK)).forGetter(filter),
                ExtraCodecs.NON_NEGATIVE_INT.fieldOf("xp").forGetter(xp)
        ).apply(instance, factory));
    }
}
