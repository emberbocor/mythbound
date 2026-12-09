package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.MapCodec;

/** Something an ability does: run on the server with an {@link AbilityContext}. Register with {@link AbilityActions#register}. */
public interface AbilityAction {
    MapCodec<? extends AbilityAction> codec();

    void run(AbilityContext context);
}
