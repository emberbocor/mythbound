package io.github.emberbocor.mythbound.core.registry;

import io.github.emberbocor.mythbound.Mythbound;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageType;

/** Damage types defined as data in {@code data/mythbound/damage_type}. */
public final class MythboundDamageTypes {
    public static final ResourceKey<DamageType> BLEEDING = ResourceKey.create(Registries.DAMAGE_TYPE, Mythbound.id("bleeding"));
    public static final ResourceKey<DamageType> SKILL = ResourceKey.create(Registries.DAMAGE_TYPE, Mythbound.id("skill"));

    private MythboundDamageTypes() {
    }

    public static Holder<DamageType> holder(ServerLevel level, ResourceKey<DamageType> key) {
        return level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(key);
    }
}
