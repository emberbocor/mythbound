package io.github.emberbocor.mythbound.core.api;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Something a player did that can give XP, passed to {@link XpSource#onActivity}. {@code entity}, {@code item} and
 * {@code block} are set as far as the kind has them; {@code count} is how many times it happened.
 */
public record Activity(Kind kind, @Nullable Entity entity, ItemStack item, @Nullable BlockState block, int count) {
    public static Activity of(Kind kind) {
        return new Activity(kind, null, ItemStack.EMPTY, null, 1);
    }

    public enum Kind {
        /** A trade with a merchant (the entity). */
        TRADE,
        /** A sapling the player planted (the block) grew into a tree. */
        PLANT_TREE,
        /** Two animals bred (the entity is a parent). */
        BREED,
        /** An animal (the entity) was tamed. */
        TAME,
        /** Items taken out of a furnace, smoker or blast furnace (the item, count). */
        SMELT,
        /** An anvil or smithing table was used (the block). */
        USE_STATION,
        ENCHANT,
        /** A brewing cycle finished in a stand the player last put an ingredient in. */
        BREW,
        /** A loot chest (or chest minecart) was opened for the first time. */
        LOOT_CHEST,
        SHIELD_BLOCK
    }
}
