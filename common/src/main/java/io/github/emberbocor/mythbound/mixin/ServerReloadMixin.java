package io.github.emberbocor.mythbound.mixin;

import java.util.Collection;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.CompletableFuture;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import net.minecraft.server.MinecraftServer;
import io.github.emberbocor.mythbound.core.character.EvolutionConsent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftServer.class)
public abstract class ServerReloadMixin implements EvolutionConsent.Reload {
    @Unique private final AtomicLong mythbound$generation = new AtomicLong();
    @Unique private final AtomicInteger mythbound$reloads = new AtomicInteger();

    @Override
    public long mythbound$revision() {
        return mythbound$reloads.get() == 0 ? mythbound$generation.get() : -1;
    }

    @Inject(method = "reloadResources(Ljava/util/Collection;)Ljava/util/concurrent/CompletableFuture;", at = @At("HEAD"))
    private void mythbound$beforeReload(Collection<String> packs, CallbackInfoReturnable<CompletableFuture<Void>> cir) {
        mythbound$reloads.incrementAndGet();
        mythbound$generation.incrementAndGet();
    }

    @Inject(method = "reloadResources(Ljava/util/Collection;)Ljava/util/concurrent/CompletableFuture;", at = @At("RETURN"))
    private void mythbound$afterReload(Collection<String> packs, CallbackInfoReturnable<CompletableFuture<Void>> cir) {
        MinecraftServer server = (MinecraftServer) (Object) this;
        cir.getReturnValue().whenComplete((ignored, failure) -> {
            var installed = server.getResourceManager();
            server.execute(() -> {
                try {
                    if (failure == null && server.getResourceManager() == installed) {
                        MythboundEvents.definitionsReloaded(server);
                    }
                } finally {
                    mythbound$reloads.decrementAndGet();
                }
            });
        });
    }
}
