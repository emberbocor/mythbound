package io.github.emberbocor.mythbound.mixin;

import java.util.Collection;
import java.util.concurrent.CompletableFuture;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftServer.class)
public abstract class ServerReloadMixin {
    @Inject(method = "reloadResources(Ljava/util/Collection;)Ljava/util/concurrent/CompletableFuture;", at = @At("RETURN"))
    private void mythbound$afterReload(Collection<String> packs, CallbackInfoReturnable<CompletableFuture<Void>> cir) {
        MinecraftServer server = (MinecraftServer) (Object) this;
        cir.getReturnValue().thenRun(() -> {
            var installed = server.getResourceManager();
            server.execute(() -> {
                if (server.getResourceManager() == installed) {
                    MythboundEvents.definitionsReloaded(server);
                }
            });
        });
    }
}
