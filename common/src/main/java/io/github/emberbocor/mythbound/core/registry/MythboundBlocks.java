package io.github.emberbocor.mythbound.core.registry;

import io.github.emberbocor.mythbound.Mythbound;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Temporary skill blocks (no items); each loader registers them through {@link #register}. */
public final class MythboundBlocks {
    public static final Identifier THORNWALL = Mythbound.id("thornwall");
    public static final Identifier EARTHEN_WALL = Mythbound.id("earthen_wall");

    private MythboundBlocks() {
    }

    public static void register(BiConsumer<Identifier, Block> registrar) {
        registrar.accept(THORNWALL, create(THORNWALL, ThornwallBlock::new, properties -> properties
                .mapColor(MapColor.PLANT).sound(SoundType.SWEET_BERRY_BUSH).strength(0.5F).noCollision()));
        registrar.accept(EARTHEN_WALL, create(EARTHEN_WALL, TemporaryBlock::new, properties -> properties
                .mapColor(MapColor.STONE).sound(SoundType.STONE).strength(1.5F, 6.0F)));
    }

    private static Block create(Identifier id, Function<BlockBehaviour.Properties, Block> factory,
                                Function<BlockBehaviour.Properties, BlockBehaviour.Properties> setup) {
        return factory.apply(setup.apply(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                .noLootTable().pushReaction(PushReaction.BLOCK)));
    }
}
