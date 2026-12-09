package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.resources.Identifier;

public final class AbilityActions {
    public static final TypeRegistry<AbilityAction> REGISTRY = new TypeRegistry<>("ability action", "type", AbilityAction::codec);
    public static final Codec<AbilityAction> CODEC = Codec.lazyInitialized(REGISTRY::codec);
    public static final Codec<List<AbilityAction>> LIST = CODEC.listOf();

    private AbilityActions() {
    }

    public static void register(Identifier id, MapCodec<? extends AbilityAction> codec) {
        REGISTRY.register(id, codec);
    }

    public static void runAll(List<AbilityAction> actions, AbilityContext context) {
        for (AbilityAction action : actions) {
            action.run(context);
        }
    }
}
