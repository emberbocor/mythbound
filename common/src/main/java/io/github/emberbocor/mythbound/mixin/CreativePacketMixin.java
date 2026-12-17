package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.CreativeArmorSession;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class CreativePacketMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handleSetCreativeModeSlot", cancellable = true,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;setByPlayer(Lnet/minecraft/world/item/ItemStack;)V"))
    private void mythbound$checkArmor(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo ci) {
        if (CreativeArmorSession.rejectPacket(player, packet.slotNum(), packet.itemStack())) {
            ci.cancel();
        }
    }
}
