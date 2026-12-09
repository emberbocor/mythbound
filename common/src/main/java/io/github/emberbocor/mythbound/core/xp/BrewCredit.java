package io.github.emberbocor.mythbound.core.xp;

import io.github.emberbocor.mythbound.core.api.Activity;
import io.github.emberbocor.mythbound.core.character.CharacterService;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.IntFunction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * The player who last put an ingredient into each brewing stand (in memory, per block entity); a finished brewing
 * cycle gives them {@code brew} XP.
 */
public final class BrewCredit {
    private static final Map<BlockEntity, UUID> CREDIT = new WeakHashMap<>();

    private BrewCredit() {
    }

    public static synchronized void set(BlockEntity stand, ServerPlayer player) {
        CREDIT.put(stand, player.getUUID());
    }

    public static synchronized void finished(@Nullable BlockEntity stand) {
        UUID uuid = stand == null ? null : CREDIT.get(stand);
        if (uuid == null || stand.getLevel() == null || stand.getLevel().getServer() == null) {
            return;
        }
        ServerPlayer player = stand.getLevel().getServer().getPlayerList().getPlayer(uuid);
        if (player != null) {
            CharacterService.onActivity(player, Activity.of(Activity.Kind.BREW));
        }
    }

    /**
     * A brew finished in the stand whose item list holds exactly these stacks (the loader events only give the list).
     * Stand slots return their stacks by identity, so a non-empty slot finds the stand.
     */
    public static synchronized void finished(IntFunction<ItemStack> slots, int size) {
        for (BlockEntity stand : CREDIT.keySet()) {
            if (stand instanceof Container container && !stand.isRemoved()) {
                for (int i = 0; i < size && i < container.getContainerSize(); i++) {
                    ItemStack stack = slots.apply(i);
                    if (!stack.isEmpty() && container.getItem(i) == stack) {
                        finished(stand);
                        return;
                    }
                }
            }
        }
    }
}
