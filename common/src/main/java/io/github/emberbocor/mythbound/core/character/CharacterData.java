package io.github.emberbocor.mythbound.core.character;

import io.github.emberbocor.mythbound.core.ability.runtime.AbilityState;
import io.github.emberbocor.mythbound.core.xp.ActivityTracker;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.CreativeArmorSession;
import io.github.emberbocor.mythbound.core.CreativeDelivery;
import io.github.emberbocor.mythbound.core.api.PathType;
import net.minecraft.core.Holder;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.ai.attributes.Attribute;

/** The character of one player: stored by each loader's player data storage with {@link #STORAGE_CODEC}. */
public final class CharacterData {
    private static final MapCodec<CharacterData> FIELDS = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("created", false).forGetter(c -> c.created),
            PathProgress.CODEC.optionalFieldOf("origin").forGetter(c -> java.util.Optional.of(c.origin)),
            PathProgress.CODEC.optionalFieldOf("class").forGetter(c -> java.util.Optional.of(c.clazz)),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("cooldowns", Map.of()).forGetter(CharacterData::savedCooldowns)
    ).apply(instance, (created, origin, clazz, cooldowns) -> new CharacterData(created,
            origin.orElseGet(PathProgress::new), clazz.orElseGet(PathProgress::new), cooldowns)));

    // The existing character payload must never carry an outstanding Creative delivery.
    public static final Codec<CharacterData> CODEC = FIELDS.codec();
    // NBT booleans are bytes. Other numeric tags must not turn the preference off.
    private static final Codec<Boolean> SHOW_APPEARANCE = Codec.of(Codec.BOOL, Codec.PASSTHROUGH.map(raw ->
            raw.getValue() instanceof Tag tag ? !ByteTag.ZERO.equals(tag) : raw.asBoolean(true)));

    public static final Codec<CharacterData> STORAGE_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            FIELDS.forGetter((CharacterData c) -> c),
            CreativeDelivery.CODEC.optionalFieldOf("creative_delivery", CreativeDelivery.EMPTY).forGetter(c -> c.creative.delivery()),
            SHOW_APPEARANCE.optionalFieldOf("show_appearance", true).forGetter(CharacterData::showAppearance)
    ).apply(instance, (character, delivery, showAppearance) -> {
        character.showAppearance = showAppearance;
        character.creative.restore(delivery);
        return character;
    }));

    public final CreativeArmorSession creative = new CreativeArmorSession();

    private boolean created;
    private boolean showAppearance = true;
    private final PathProgress origin;
    private final PathProgress clazz;
    private final Map<String, Integer> cooldowns;

    // Runtime state, not saved.
    public final AbilityState abilities = new AbilityState();
    public final ActivityTracker.State activity = new ActivityTracker.State();
    final List<AppliedModifier> appliedModifiers = new ArrayList<>();
    final List<AppliedEffect> appliedEffects = new ArrayList<>();
    long lastCombatTick = Long.MIN_VALUE / 2;
    boolean resourcesDirty = true;
    boolean flightResourceChanged;
    long lastResourceSync;

    public CharacterData() {
        this(false, new PathProgress(), new PathProgress(), Map.of());
    }

    private CharacterData(boolean created, PathProgress origin, PathProgress clazz, Map<String, Integer> cooldowns) {
        this.created = created;
        this.origin = origin;
        this.clazz = clazz;
        this.cooldowns = new HashMap<>(cooldowns);
    }

    public boolean created() {
        return created;
    }

    public void setCreated(boolean created) {
        this.created = created;
    }

    /** Server-owned preference, independent of character progression. */
    public boolean showAppearance() {
        return showAppearance;
    }

    public void setShowAppearance(boolean showAppearance) {
        this.showAppearance = showAppearance;
    }

    public void resetAppearance() {
        showAppearance = true;
    }

    public PathProgress path(PathType type) {
        return type == PathType.ORIGIN ? origin : clazz;
    }

    /** Remaining cooldown ticks by {@code "<path>:<node>"}. */
    public Map<String, Integer> cooldowns() {
        return cooldowns;
    }

    public static String cooldownKey(PathType path, String node) {
        return path.getSerializedName() + ":" + node;
    }

    private Map<String, Integer> savedCooldowns() {
        Map<String, Integer> saved = new HashMap<>(cooldowns);
        abilities.flight.includeCooldown(saved);
        return saved;
    }

    /** A copy of the saved state, for a payload that is encoded off the server thread. */
    public CharacterData snapshot() {
        CharacterData copy = CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE,
                CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, this).getOrThrow()).getOrThrow();
        // The owner sees the countdown only once the launch has ended.
        copy.cooldowns.clear();
        copy.cooldowns.putAll(cooldowns);
        return copy;
    }

    /** Copies the saved state of {@code other} into this one (player clone). */
    public void copyFrom(CharacterData other) {
        CharacterData copy = CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE,
                CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, other).getOrThrow()).getOrThrow();
        this.creative.restore(other.creative.delivery());
        this.showAppearance = other.showAppearance;
        this.created = copy.created;
        for (PathType type : PathType.values()) {
            PathProgress target = path(type);
            PathProgress source = copy.path(type);
            target.reset(source.id());
            target.setLevel(source.level());
            target.setXp(source.xp());
            target.nodes().addAll(source.nodes());
            for (int i = 0; i < PathProgress.MAX_SLOTS; i++) {
                target.setSlot(i, source.slot(i));
            }
            target.setBonusPoints(source.bonusPoints());
            target.setResource(source.resource());
            target.setResourceId(source.resourceId());
        }
        this.cooldowns.clear();
        this.cooldowns.putAll(copy.cooldowns);
    }

    record AppliedModifier(Holder<Attribute> attribute, Identifier id) {
    }

    record AppliedEffect(Holder<MobEffect> effect, int amplifier, boolean showIcon) {
    }
}
