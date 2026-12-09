package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.MapCodec;

/** Fills (or drains) a resource bar on events. Register new types with {@link ResourceTriggers#register}. */
public interface ResourceTrigger {
    MapCodec<? extends ResourceTrigger> codec();

    /** Change of the bar value for {@code event}, 0 when the trigger does not react to it. */
    float gain(ResourceEvent event);
}
