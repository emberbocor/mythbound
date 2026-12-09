package io.github.emberbocor.mythbound.core.xp;

import io.github.emberbocor.mythbound.core.api.Activity;
import io.github.emberbocor.mythbound.core.character.CharacterService;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Saplings planted by players, checked every 5 seconds in loaded chunks: one that turned into a log gives its planter
 * {@code plant_tree} XP (when online). Kept in memory, at most 64 per player.
 */
public final class PlantedTrees {
    private static final int CHECK_INTERVAL = 100;
    private static final int MAX_PER_PLAYER = 64;
    private static final Map<ServerLevel, Map<BlockPos, Planted>> PLANTED = new WeakHashMap<>();

    private PlantedTrees() {
    }

    public static synchronized void add(ServerPlayer player, BlockPos pos, BlockState sapling) {
        Map<BlockPos, Planted> planted = PLANTED.computeIfAbsent(player.level(), level -> new LinkedHashMap<>());
        long owned = planted.values().stream().filter(entry -> entry.planter().equals(player.getUUID())).count();
        if (owned >= MAX_PER_PLAYER) {
            planted.values().stream().filter(entry -> entry.planter().equals(player.getUUID())).findFirst()
                    .ifPresent(oldest -> planted.values().remove(oldest));
        }
        planted.put(pos, new Planted(player.getUUID(), sapling));
    }

    public static synchronized void tick(MinecraftServer server) {
        if (server.getTickCount() % CHECK_INTERVAL != 0) {
            return;
        }
        for (Map.Entry<ServerLevel, Map<BlockPos, Planted>> levelEntry : new HashMap<>(PLANTED).entrySet()) {
            ServerLevel level = levelEntry.getKey();
            Iterator<Map.Entry<BlockPos, Planted>> iterator = levelEntry.getValue().entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<BlockPos, Planted> entry = iterator.next();
                if (!level.isLoaded(entry.getKey())) {
                    continue;
                }
                BlockState state = level.getBlockState(entry.getKey());
                if (state.is(BlockTags.LOGS)) {
                    ServerPlayer planter = server.getPlayerList().getPlayer(entry.getValue().planter());
                    if (planter != null) {
                        CharacterService.onActivity(planter, new Activity(Activity.Kind.PLANT_TREE, null, ItemStack.EMPTY, entry.getValue().sapling(), 1));
                    }
                    iterator.remove();
                } else if (!state.is(BlockTags.SAPLINGS)) {
                    iterator.remove();
                }
            }
        }
    }

    private record Planted(UUID planter, BlockState sapling) {
    }
}
