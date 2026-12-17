package io.github.emberbocor.mythbound.core.client;

import io.github.emberbocor.mythbound.core.NaturalWingsEquipment;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Scoped to one vanilla interact or useItem call on the client thread. */
public final class ArmorUse {
    private static boolean checking;
    private static boolean deferred;

    private ArmorUse() {
    }

    public static void begin() {
        checking = true;
        deferred = false;
    }

    @Nullable
    static InteractionResult defer(Player actor, Player recipient, EquipmentSlot slot, ItemStack stack) {
        if (!checking || actor != Minecraft.getInstance().player) {
            return null;
        }
        deferred = true;
        // PASS would let ItemStack try another interaction on a remote target.
        if (actor != recipient || NaturalWingsEquipment.blocks(ClientState.flight().natural(), slot, stack)) {
            return InteractionResult.FAIL;
        }
        // Even an apparently allowed swap must wait for the server's current tags and passives.
        return InteractionResult.PASS;
    }

    public static boolean finish() {
        boolean stop = deferred;
        checking = false;
        deferred = false;
        return stop;
    }
}
