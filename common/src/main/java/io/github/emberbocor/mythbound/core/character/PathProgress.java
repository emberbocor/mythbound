package io.github.emberbocor.mythbound.core.character;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.Identifier;

/**
 * Progress on one path (origin or class). Ids are stored as they are, even when the definition no longer exists, so
 * broken or removed data never deletes progress.
 */
public final class PathProgress {
    public static final int MAX_SLOTS = 6;
    public static final Codec<PathProgress> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.optionalFieldOf("id").forGetter(p -> p.id),
            Codec.INT.optionalFieldOf("level", 1).forGetter(p -> p.level),
            Codec.LONG.optionalFieldOf("xp", 0L).forGetter(p -> p.xp),
            Codec.STRING.listOf().optionalFieldOf("nodes", List.of()).forGetter(p -> List.copyOf(p.nodes)),
            Codec.STRING.listOf().optionalFieldOf("slots", List.of()).forGetter(p -> List.copyOf(p.slots)),
            Codec.INT.optionalFieldOf("bonus_points", 0).forGetter(p -> p.bonusPoints),
            Codec.FLOAT.optionalFieldOf("resource", 0f).forGetter(p -> p.resource),
            Identifier.CODEC.optionalFieldOf("resource_id").forGetter(p -> p.resourceId)
    ).apply(instance, PathProgress::new));

    private Optional<Identifier> id;
    private int level;
    private long xp;
    private final Set<String> nodes;
    private final List<String> slots;
    private int bonusPoints;
    private float resource;
    private Optional<Identifier> resourceId;

    public PathProgress() {
        this(Optional.empty(), 1, 0, List.of(), List.of(), 0, 0, Optional.empty());
    }

    private PathProgress(Optional<Identifier> id, int level, long xp, List<String> nodes, List<String> slots, int bonusPoints,
                         float resource, Optional<Identifier> resourceId) {
        this.id = id;
        this.level = Math.max(1, level);
        this.xp = Math.max(0, xp);
        this.nodes = new LinkedHashSet<>(nodes);
        this.slots = new ArrayList<>(slots);
        while (this.slots.size() < MAX_SLOTS) {
            this.slots.add("");
        }
        this.bonusPoints = bonusPoints;
        this.resource = resource;
        this.resourceId = resourceId;
    }

    /** Starts over on {@code newId} at level 1 (used when choosing or changing). */
    public void reset(Optional<Identifier> newId) {
        id = newId;
        level = 1;
        xp = 0;
        nodes.clear();
        clearSlots();
        bonusPoints = 0;
        resource = 0;
        resourceId = Optional.empty();
    }

    public Optional<Identifier> id() {
        return id;
    }

    public int level() {
        return level;
    }

    public void setLevel(int level) {
        this.level = Math.max(1, level);
    }

    public long xp() {
        return xp;
    }

    public void setXp(long xp) {
        this.xp = Math.max(0, xp);
    }

    public Set<String> nodes() {
        return nodes;
    }

    public String slot(int index) {
        return slots.get(index);
    }

    public void setSlot(int index, String node) {
        slots.set(index, node);
    }

    public void clearSlots() {
        for (int i = 0; i < MAX_SLOTS; i++) {
            slots.set(i, "");
        }
    }

    public int bonusPoints() {
        return bonusPoints;
    }

    public void setBonusPoints(int bonusPoints) {
        this.bonusPoints = bonusPoints;
    }

    public float resource() {
        return resource;
    }

    public void setResource(float resource) {
        this.resource = resource;
    }

    public Optional<Identifier> resourceId() {
        return resourceId;
    }

    public void setResourceId(Optional<Identifier> resourceId) {
        this.resourceId = resourceId;
    }
}
