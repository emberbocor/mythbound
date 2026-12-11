package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.github.emberbocor.mythbound.Mythbound;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.Identifier;

/**
 * Events a {@code mythbound:trigger} ability reacts to. Mods register their own id and fire it with
 * {@code AbilityRuntime.fire}.
 */
public final class AbilityTriggers {
    private static final Set<Identifier> IDS = ConcurrentHashMap.newKeySet();
    /** The player dealt damage; the target is the victim. */
    public static final Identifier ON_HIT = register(Mythbound.id("on_hit"));
    /** The player took damage; the target is the attacker. */
    public static final Identifier ON_HURT = register(Mythbound.id("on_hurt"));
    public static final Identifier ON_KILL = register(Mythbound.id("on_kill"));
    public static final Identifier ON_SKILL_USE = register(Mythbound.id("on_skill_use"));
    public static final Identifier ON_SHIELD_BLOCK = register(Mythbound.id("on_shield_block"));
    public static final Identifier ON_SHIELD_DISABLED = register(Mythbound.id("on_shield_disabled"));
    /** Health dropped below the trigger's {@code threshold}. */
    public static final Identifier ON_LOW_HEALTH = register(Mythbound.id("on_low_health"));
    /** A living entity died within the trigger's {@code radius} of the player, whoever killed it; the target is the dead entity. */
    public static final Identifier ON_NEARBY_DEATH = register(Mythbound.id("on_nearby_death"));
    public static final Codec<Identifier> CODEC = Identifier.CODEC.validate(id -> IDS.contains(id) ? DataResult.success(id)
            : DataResult.error(() -> "Unknown ability trigger '" + id + "', known: " + IDS));

    private AbilityTriggers() {
    }

    public static Identifier register(Identifier id) {
        IDS.add(id);
        return id;
    }
}
