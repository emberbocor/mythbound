package io.github.emberbocor.mythbound.core.ability.runtime;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * Attribute modifiers that passives keep on pets. Each refresh keeps them for a while; when no passive refreshes them
 * any more (owner offline, passive gone, pet too far away) they are removed.
 */
public final class Pets {
    private static final int KEEP = 100;
    private static final Map<LivingEntity, Kept> KEPT = new WeakHashMap<>();

    private Pets() {
    }

    public static synchronized void keep(LivingEntity pet, Holder<Attribute> attribute, AttributeModifier modifier) {
        AttributeInstance instance = pet.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        if (!instance.hasModifier(modifier.id())) {
            instance.addTransientModifier(modifier);
        }
        Kept kept = KEPT.computeIfAbsent(pet, key -> new Kept(new ArrayList<>(), new long[1]));
        if (kept.modifiers().stream().noneMatch(entry -> entry.id().equals(modifier.id()))) {
            kept.modifiers().add(new Entry(attribute, modifier.id()));
        }
        kept.until()[0] = pet.level().getGameTime() + KEEP;
    }

    public static synchronized void tick() {
        Iterator<Map.Entry<LivingEntity, Kept>> iterator = KEPT.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<LivingEntity, Kept> entry = iterator.next();
            LivingEntity pet = entry.getKey();
            if (!pet.isAlive() || pet.level().getGameTime() >= entry.getValue().until()[0]) {
                for (Entry modifier : entry.getValue().modifiers()) {
                    AttributeInstance instance = pet.getAttribute(modifier.attribute());
                    if (instance != null) {
                        instance.removeModifier(modifier.id());
                    }
                }
                if (pet.getHealth() > pet.getMaxHealth()) {
                    pet.setHealth(pet.getMaxHealth());
                }
                iterator.remove();
            }
        }
    }

    private record Entry(Holder<Attribute> attribute, Identifier id) {
    }

    private record Kept(List<Entry> modifiers, long[] until) {
    }
}
