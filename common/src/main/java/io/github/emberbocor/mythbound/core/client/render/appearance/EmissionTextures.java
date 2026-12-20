package io.github.emberbocor.mythbound.core.client.render.appearance;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.systems.RenderSystem;

import io.github.emberbocor.mythbound.Mythbound;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Render-thread slots. Each outstanding submission owns its image until the next fenced callback. */
final class EmissionTextures {
    private static final Map<EmissionMask, ArrayDeque<Slot>> FREE = new IdentityHashMap<>();
    private static final ArrayDeque<Identifier> UNUSED = new ArrayDeque<>();
    private static final List<Slot> PENDING = new ArrayList<>();
    private static int next;

    private EmissionTextures() {
    }

    static Identifier prepare(EmissionMask mask, FlightAnimation.Sample sample) {
        var free = FREE.computeIfAbsent(mask, ignored -> new ArrayDeque<>());
        Slot slot = free.pollFirst();
        boolean changed = slot == null;
        if (slot == null) {
            Identifier id = UNUSED.isEmpty() ? Mythbound.id("dynamic/emission/" + next++) : UNUSED.removeFirst();
            var texture = new DynamicTexture("Mythbound emission", mask.width, mask.height, true);
            Minecraft.getInstance().getTextureManager().register(id, texture);
            slot = new Slot(id, texture, mask, free);
        }
        double accent = sample.membraneAccent();
        var image = slot.texture.getPixels();
        for (int i = 0; i < mask.size(); i++) {
            int offset = mask.offset(i);
            int x = offset % mask.width;
            int y = offset / mask.width;
            int color = mask.color(i, sample.light(), accent);
            if (changed || image.getPixel(x, y) != color) {
                image.setPixel(x, y, color);
                changed = true;
            }
        }
        if (changed) slot.texture.upload();
        if (PENDING.isEmpty()) {
            RenderSystem.queueFencedTask(EmissionTextures::recycle);
        }
        PENDING.add(slot);
        return slot.id;
    }

    // Vanilla drains fenced callbacks before rendering, not between model submission and draw.
    private static void recycle() {
        for (Slot slot : PENDING) {
            var free = FREE.get(slot.mask);
            if (free != slot.owner) {
                slot.release();
            } else {
                free.addLast(slot);
            }
        }
        PENDING.clear();
    }

    static void clear() {
        for (var free : FREE.values()) {
            free.forEach(Slot::release);
        }
        FREE.clear();
    }

    private record Slot(Identifier id, DynamicTexture texture, EmissionMask mask, ArrayDeque<Slot> owner) {
        void release() {
            Minecraft.getInstance().getTextureManager().release(id);
            UNUSED.addLast(id);
        }
    }
}
