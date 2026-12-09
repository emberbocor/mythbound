package io.github.emberbocor.mythbound.core.item;

import java.util.List;
import java.util.function.BiConsumer;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.network.ScreenKind;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** The three scrolls; each loader registers them through {@link #register}. */
public final class MythboundItems {
    public static final Identifier REBIRTH_SCROLL = Mythbound.id("rebirth_scroll");
    public static final Identifier REFORGING_SCROLL = Mythbound.id("reforging_scroll");
    public static final Identifier UNLEARNING_SCROLL = Mythbound.id("unlearning_scroll");
    public static final List<Identifier> ALL = List.of(REBIRTH_SCROLL, REFORGING_SCROLL, UNLEARNING_SCROLL);

    private MythboundItems() {
    }

    public static void register(BiConsumer<Identifier, Item> registrar) {
        registrar.accept(REBIRTH_SCROLL, scroll(REBIRTH_SCROLL, ScreenKind.CHANGE_ORIGIN));
        registrar.accept(REFORGING_SCROLL, scroll(REFORGING_SCROLL, ScreenKind.CHANGE_CLASS));
        registrar.accept(UNLEARNING_SCROLL, scroll(UNLEARNING_SCROLL, ScreenKind.RESPEC));
    }

    private static Item scroll(Identifier id, ScreenKind kind) {
        return new ScrollItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(16).rarity(Rarity.UNCOMMON), kind);
    }
}
