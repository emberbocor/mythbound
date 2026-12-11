package io.github.emberbocor.mythbound.core.registry;

import io.github.emberbocor.mythbound.Mythbound;
import java.util.function.BiConsumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** The mob effects of the ability framework; each loader registers them through {@link #register}. */
public final class MythboundEffects {
    public static final Identifier BLEEDING = Mythbound.id("bleeding");
    public static final Identifier MARKED = Mythbound.id("marked");
    public static final Identifier CONCEALED = Mythbound.id("concealed");

    private MythboundEffects() {
    }

    public static void register(BiConsumer<Identifier, MobEffect> registrar) {
        registrar.accept(BLEEDING, new BleedingEffect());
        registrar.accept(MARKED, new MythboundEffect(MobEffectCategory.HARMFUL, 0xD4AF37));
        registrar.accept(CONCEALED, new MythboundEffect(MobEffectCategory.BENEFICIAL, 0x4B4B6B));
    }

    public static Holder<MobEffect> holder(Identifier id) {
        return BuiltInRegistries.MOB_EFFECT.get(id).orElseThrow();
    }
}
