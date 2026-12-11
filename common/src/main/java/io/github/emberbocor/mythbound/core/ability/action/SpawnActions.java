package io.github.emberbocor.mythbound.core.ability.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.Aim;
import io.github.emberbocor.mythbound.core.ability.SummonSkill;
import io.github.emberbocor.mythbound.core.ability.ZoneSkill;
import io.github.emberbocor.mythbound.core.ability.runtime.Displays;
import io.github.emberbocor.mythbound.core.ability.runtime.Projectiles;
import io.github.emberbocor.mythbound.core.ability.runtime.Summons;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import java.util.Locale;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** {@code summon}, {@code rain_projectiles} and {@code item_spray}. */
public final class SpawnActions {
    private SpawnActions() {
    }

    /** A summon, with the same fields and rules as the {@code mythbound:summon} skill. */
    public record Summon(SummonSkill summon) implements AbilityAction {
        public static final MapCodec<Summon> CODEC = SummonSkill.CODEC.xmap(Summon::new, Summon::summon);

        @Override
        public MapCodec<Summon> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            Summons.summon(context.player(), context.path(), summon);
        }
    }

    /**
     * Arrows fall within {@code radius} of the target, the player or the aimed block ({@code at}) for {@code duration}
     * ticks: {@code count} every {@code interval} ticks, each dealing {@code damage}. They use no ammo, cannot be
     * picked up and vanish when they land.
     */
    public record RainProjectiles(double radius, int duration, int interval, int count, double damage, Where at, double range) implements AbilityAction {
        public static final MapCodec<RainProjectiles> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.doubleRange(0.5, 16).optionalFieldOf("radius", 4.0).forGetter(RainProjectiles::radius),
                ExtraCodecs.intRange(1, 400).optionalFieldOf("duration", 60).forGetter(RainProjectiles::duration),
                ExtraCodecs.intRange(1, 100).optionalFieldOf("interval", 4).forGetter(RainProjectiles::interval),
                ExtraCodecs.intRange(1, 16).optionalFieldOf("count", 3).forGetter(RainProjectiles::count),
                Codec.doubleRange(0, 100).optionalFieldOf("damage", 2.0).forGetter(RainProjectiles::damage),
                Where.CODEC.optionalFieldOf("at", Where.AIM).forGetter(RainProjectiles::at),
                Codec.doubleRange(1, 64).optionalFieldOf("range", 24.0).forGetter(RainProjectiles::range)
        ).apply(instance, RainProjectiles::new));

        @Override
        public MapCodec<RainProjectiles> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            Vec3 center = switch (at) {
                case SELF -> context.player().position();
                case TARGET -> context.target() == null ? context.player().position() : context.target().position();
                case AIM -> Aim.point(context.player(), range);
            };
            Projectiles.rain(context.player(), center, radius, duration, interval, count, damage);
        }
    }

    /** {@code count} item displays fly out in a ring from the target (or the player) for {@code ticks} ticks (a visual only). */
    public record ItemSpray(Identifier item, int count, double speed, int ticks, ActionTarget at) implements AbilityAction {
        public static final MapCodec<ItemSpray> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Identifier.CODEC.fieldOf("item").forGetter(ItemSpray::item),
                ExtraCodecs.intRange(1, 32).optionalFieldOf("count", 8).forGetter(ItemSpray::count),
                Codec.doubleRange(0.05, 2).optionalFieldOf("speed", 0.6).forGetter(ItemSpray::speed),
                ExtraCodecs.intRange(1, 40).optionalFieldOf("ticks", 8).forGetter(ItemSpray::ticks),
                ActionTarget.CODEC.optionalFieldOf("at", ActionTarget.SELF).forGetter(ItemSpray::at)
        ).apply(instance, ItemSpray::new));

        @Override
        public MapCodec<ItemSpray> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            Entity entity = at.entity(context);
            if (entity == null) {
                return;
            }
            Vec3 start = entity.position().add(0, entity.getBbHeight() * 0.6, 0);
            for (int i = 0; i < count; i++) {
                double angle = Math.PI * 2 * i / count;
                Displays.flyingItem(context.level(), item, start, new Vec3(Math.cos(angle) * speed, 0, Math.sin(angle) * speed), ticks);
            }
        }
    }

    public enum Where implements StringRepresentable {
        SELF, TARGET, AIM;

        public static final Codec<Where> CODEC = StringRepresentable.fromEnum(Where::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Places a zone as the {@code mythbound:zone} skill does (same fields), for example from another skill's actions. */
    public record Zone(ZoneSkill zone) implements AbilityAction {
        public static final MapCodec<Zone> CODEC = ZoneSkill.CODEC.xmap(Zone::new, Zone::zone);

        @Override
        public MapCodec<Zone> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            zone.activate(new ActiveSkill.Context(context.player(), context.level(), context.path(), ""));
        }
    }
}
