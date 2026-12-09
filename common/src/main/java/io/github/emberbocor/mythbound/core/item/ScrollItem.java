package io.github.emberbocor.mythbound.core.item;

import io.github.emberbocor.mythbound.core.character.CharacterService;
import io.github.emberbocor.mythbound.core.config.ServerConfig;
import io.github.emberbocor.mythbound.core.network.OpenScreenPayload;
import io.github.emberbocor.mythbound.core.network.ScreenKind;
import io.github.emberbocor.mythbound.core.platform.Services;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * The items required to change origin, change class or respec. Using one opens the matching screen; the item is
 * consumed only when the change is confirmed.
 */
public class ScrollItem extends Item {
    private final ScreenKind kind;

    public ScrollItem(Properties properties, ScreenKind kind) {
        super(properties);
        this.kind = kind;
    }

    public ScreenKind kind() {
        return kind;
    }

    public static boolean enabled(ScreenKind kind) {
        ServerConfig.Values config = ServerConfig.get();
        return switch (kind) {
            case CHANGE_ORIGIN -> config.changeOriginItem;
            case CHANGE_CLASS -> config.changeClassItem;
            case RESPEC -> config.respecItem;
            case CREATE -> false;
        };
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            if (!enabled(kind)) {
                serverPlayer.sendSystemMessage(Component.translatable("mythbound.message.item_disabled"), true);
                return InteractionResult.FAIL;
            }
            if (!CharacterService.get(serverPlayer).created()) {
                return InteractionResult.FAIL;
            }
            Services.PLATFORM.sendToPlayer(serverPlayer, new OpenScreenPayload(kind));
        }
        return InteractionResult.SUCCESS;
    }
}
